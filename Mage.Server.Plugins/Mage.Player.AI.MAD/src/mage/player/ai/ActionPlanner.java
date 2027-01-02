package mage.player.ai;

import mage.MageObject;
import mage.Mana;
import mage.abilities.Ability;
import mage.abilities.ActivatedAbility;
import mage.abilities.SpellAbility;
import mage.abilities.StaticAbility;
import mage.abilities.common.PassAbility;
import mage.constants.PhaseStep;
import mage.game.Game;
import mage.game.permanent.Permanent;
import mage.game.stack.StackAbility;
import mage.game.stack.StackObject;
import mage.player.ai.score.GameStateEvaluator2;
import mage.player.ai.util.CombatUtil;
import mage.players.Player;
import mage.target.Target;
import org.apache.log4j.Logger;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * AI: finds the best actions for one player until the end of the current step.
 * <p>
 * Opponents do not answer in the simulation, so it is a planning problem and not a two player game tree: all orders of
 * the same actions end on the same board. It keeps only the best boards after each action (beam search), forgets boards
 * it already saw and looks again with more of them while there is time. There is a best plan from the first moment, so
 * it can be stopped at any time.
 */
final class ActionPlanner {

    private static final Logger logger = Logger.getLogger(ActionPlanner.class);

    private static final int[] BEAM_WIDTHS = {1, 3, 8, 20};
    private static final int MAX_RESOLVES = 200; // for one action, against endless triggers
    private static final int MAX_FOLLOW_LOSS = 500; // small changes are ok to continue the old plan
    private static final int MAX_USELESS_STEPS = 3; // stop when more actions don't make it better
    private static final int MAX_GAMES_PER_BOARD = 10;
    private static final int SEARCH_TIME_PERCENT = 80; // other time is for checkLuck
    private static final int LUCK_GAMES = 12;
    private static final int MAX_LUCK_CHECKS = 6;
    private static final int LETHAL_ATTACK_SCORE = 30000; // more than any normal board change
    private static final int MAX_ATTACK_PAIRS = 200; // attackers x blockers, bigger is too slow for each board
    private static final int CAST_SCORE = 60; // unused mana is lost, so a card for a card is worth to play
    private static final int FLOATING_MANA_SCORE = 120; // only to choose what to look at next

    /**
     * Board after some actions
     */
    static final class Plan {
        final Plan parent;
        final Ability action; // null for the starting board
        final int length;
        Game game; // null: forgotten to save memory, see getGame
        int score;
        int promise; // score to continue from here
        int spells;
        int gameValue;
        String seen; // for first actions only, see Rest
        boolean libraryChanged; // for first actions only, see checkLuck
        List<Plan> next; // null: not calculated yet

        Plan(Plan parent, Ability action, Game game) {
            this.parent = parent;
            this.action = action;
            this.game = game;
            this.length = parent == null ? 0 : parent.length + 1;
            this.spells = parent == null ? 0 : parent.spells;
        }
    }

    private final UUID playerId;
    private final BiConsumer<Game, List<Ability>> optimizer;
    private final int maxActions;
    private final int maxBeam;
    private final int maxBoards;
    private final boolean failOnError;
    private final ComboBook comboBook;

    private final Plan root;
    private volatile Plan best;
    private final Map<Plan, Plan> bestByFirst = new LinkedHashMap<>(); // first action -> best plan with it
    private final Consumer<Game> shuffler;
    private final long searchEnd;
    private int boards = 0;

    ActionPlanner(UUID playerId, Game game, BiConsumer<Game, List<Ability>> optimizer, int maxActions, int maxBeam, int maxBoards, int maxSeconds, boolean failOnError,
                  Consumer<Game> shuffler) {
        this.playerId = playerId;
        this.optimizer = optimizer;
        this.maxActions = maxActions;
        this.maxBeam = maxBeam;
        this.maxBoards = maxBoards;
        this.failOnError = failOnError;
        this.shuffler = shuffler;
        this.searchEnd = System.nanoTime() + maxSeconds * 1_000_000_000L * SEARCH_TIME_PERCENT / 100;
        this.comboBook = ((ComputerPlayer) game.getPlayer(playerId)).getComboBook();
        this.root = new Plan(null, null, game);
        this.best = root;
    }

    /**
     * Best plan so far, can be asked from another thread at any time
     */
    Plan getBest() {
        return best;
    }

    int getBoards() {
        return boards;
    }

    /**
     * Rest of the plan after its first action, to continue it at the next priority
     */
    static final class Rest {
        private final List<String> actions = new ArrayList<>();
        private final String expected; // what the player must see after the first action
        private final int score;

        private Rest(String expected, int score) {
            this.expected = expected;
            this.score = score;
        }
    }

    /**
     * @return null when the plan is finished after one action
     */
    static Rest getRest(Plan plan) {
        int score = plan.score;
        if (plan.length < 2) {
            return null;
        }
        LinkedList<String> actions = new LinkedList<>();
        while (plan.length > 1) {
            actions.addFirst(getKey(plan.action));
            plan = plan.parent;
        }
        Rest rest = new Rest(plan.seen, score);
        rest.actions.addAll(actions);
        return rest;
    }

    /**
     * Play the old plan again on the real board
     *
     * @return false when something unexpected happened (new cards, other results), so it must be searched again
     */
    private boolean follow(Rest rest) {
        if (!rest.expected.equals(getSeen(root.game))) {
            return false;
        }
        Plan plan = root;
        for (String key : rest.actions) {
            Game game = getGame(plan);
            if (game == null || game.checkIfGameIsOver()) {
                return false;
            }
            List<Ability> actions = ((SimulatedPlayer2) game.getPlayer(playerId)).simulatePriority(game);
            optimizer.accept(game, actions);
            Ability action = actions.stream().filter(a -> key.equals(getKey(a))).findFirst().orElse(null);
            Plan next = action == null ? null : tryAction(plan, action);
            if (next == null) {
                return false;
            }
            plan = next;
        }
        if (plan.score < rest.score - MAX_FOLLOW_LOSS || plan.score <= root.score) {
            return false;
        }
        best = plan;
        return true;
    }

    private static String getKey(Ability action) {
        return getKey(action, null);
    }

    /**
     * @param game when set then identical permanents have same key: 14 goblin tokens are one choice, not 14
     */
    private static String getKey(Ability action, Game game) {
        List<UUID> used = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        addToKey(sb, action.getSourceId(), used, game);
        sb.append(action).append(action.getManaCostsToPay().getText()).append(action.getModes().getSelectedModes());
        List<Target> targets = new ArrayList<>(action.getAllSelectedTargets());
        action.getCosts().forEach(cost -> targets.addAll(cost.getTargets()));
        for (Target target : targets) {
            sb.append('|');
            for (UUID id : target.getTargets()) {
                addToKey(sb, id, used, game);
                sb.append(target.getTargetAmount(id));
            }
        }
        return sb.toString();
    }

    private static void addToKey(StringBuilder sb, UUID id, List<UUID> used, Game game) {
        Permanent permanent = game == null ? null : game.getPermanent(id);
        if (permanent == null || !permanent.getAttachments().isEmpty() || permanent.isAttacking() || permanent.getBlocking() > 0) {
            sb.append(id);
            return;
        }
        if (!used.contains(id)) {
            used.add(id);
        }
        // the number: same creature as cost and as target is not the same as two creatures
        sb.append(permanent.getValue(game.getState())).append(permanent.hasSummoningSickness()).append(permanent.getAttachedTo()).append('#').append(used.indexOf(id));
    }

    /**
     * Own hand and sizes of all boards
     */
    private String getSeen(Game game) {
        List<String> names = new ArrayList<>();
        game.getPlayer(playerId).getHand().getCards(game).forEach(card -> names.add(card.getName()));
        Collections.sort(names);
        for (Player player : game.getPlayers().values()) {
            names.add(String.valueOf(game.getBattlefield().getAllActivePermanents(player.getId()).size()));
        }
        return names.toString();
    }

    /**
     * Endless combo: look only at the next use of the same ability, big boards are too slow for a full search each time
     *
     * @return false when it doesn't help anymore
     */
    private boolean repeat(Predicate<Ability> repeated) {
        Game game = root.game;
        List<Ability> actions = ((SimulatedPlayer2) game.getPlayer(playerId)).simulatePriority(game);
        optimizer.accept(game, actions);
        Set<String> tried = new HashSet<>();
        for (Ability action : actions) {
            if (isStopped()) {
                break;
            }
            if (repeated.test(action) && tried.add(getKey(action, game.getStack().isEmpty() ? game : null))) {
                Plan next = tryAction(root, action);
                if (next != null && next.score > best.score) {
                    best = next;
                }
            }
        }
        return best != root;
    }

    /**
     * @param rest     plan to continue, can be null
     * @param repeated ability of an endless combo to use again, can be null
     */
    void search(Rest rest, Predicate<Ability> repeated) {
        // do nothing: everything on the stack resolves
        Game passed = root.game.createSimulationForAI();
        resolveAll(passed);
        root.score = evaluate(passed);
        root.gameValue = gameValue(root.game);

        if (rest != null && follow(rest) && checkLuck()) {
            return;
        }
        if (repeated != null && repeat(repeated) && checkLuck()) {
            return;
        }
        best = root;
        searchBest();
        checkLuck();
    }

    private void searchBest() {

        Plan before = null;
        for (int width : BEAM_WIDTHS) {
            if (width > maxBeam && width > 1) {
                break;
            }
            boolean cut = searchWidth(width);
            // an easy choice: a wider look found nothing better, or there was nothing more to see
            if (!cut || isStopped() || best.score >= GameStateEvaluator2.WIN_GAME_SCORE || (width > 1 && best == before)) {
                break;
            }
            before = best;
        }
    }

    /**
     * Random results (draw, reveal, shuffle) are known in simulation, so the search takes the luckiest one of many.
     * Look at the first action again with other libraries and use the average.
     *
     * @return true when the best plan stays the best
     */
    private boolean checkLuck() {
        if (best == root || best.score >= GameStateEvaluator2.WIN_GAME_SCORE && !isRandom(getFirst(best))) {
            return true;
        }
        Plan lucky = best;
        List<Map.Entry<Plan, Plan>> plans = new ArrayList<>(bestByFirst.entrySet());
        plans.sort(Comparator.comparingInt(entry -> -entry.getValue().score));
        Plan res = root;
        int resScore = root.score;
        int checks = 0;
        for (Map.Entry<Plan, Plan> entry : plans) {
            Plan plan = entry.getValue();
            if (plan.score <= resScore) {
                break; // all others are worse
            }
            int score = plan.score;
            if (isRandom(entry.getKey())) {
                if (++checks > MAX_LUCK_CHECKS || Thread.currentThread().isInterrupted()) {
                    continue;
                }
                score -= getLuck(entry.getKey());
            }
            if (score > resScore) {
                resScore = score;
                res = plan;
            }
        }
        best = res;
        return res == lucky;
    }

    private static Plan getFirst(Plan plan) {
        while (plan.length > 1) {
            plan = plan.parent;
        }
        return plan;
    }

    private static boolean isRandom(Plan first) {
        return first.length > 0 && first.libraryChanged;
    }

    /**
     * @return how much better than the careful average was the result
     */
    private int getLuck(Plan first) {
        List<Integer> scores = new ArrayList<>();
        for (int i = 0; i < LUCK_GAMES; i++) {
            Game game = root.game.createSimulationForAI();
            shuffler.accept(game);
            Game after = play(game, first.action);
            if (after != null) {
                scores.add(Math.min(evaluate(after), 2 * LETHAL_ATTACK_SCORE) + first.spells * CAST_SCORE);
            }
        }
        if (scores.isEmpty()) {
            return 0;
        }
        double average = scores.stream().mapToInt(Integer::intValue).average().orElse(0);
        double variance = scores.stream().mapToDouble(score -> (score - average) * (score - average)).average().orElse(0);
        // one big hit in a few games can be luck too
        return first.score - (int) (average - Math.sqrt(variance / scores.size()));
    }

    private static boolean isLibraryChanged(Game before, Game after) {
        for (Player player : before.getPlayers().values()) {
            if (!player.getLibrary().getCardList().equals(after.getPlayer(player.getId()).getLibrary().getCardList())) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return true when some boards were skipped, so a wider search can find more
     */
    private boolean searchWidth(int width) {
        boolean cut = false;
        Set<String> seen = new HashSet<>();
        List<Plan> level = Collections.singletonList(root);
        Plan lastBest = best;
        int lastBestStep = 0;
        for (int step = 0; step < maxActions && !level.isEmpty(); step++) {
            List<Plan> nextLevel = new ArrayList<>();
            for (Plan plan : level) {
                expand(plan);
                if (isStopped() || best.score >= GameStateEvaluator2.WIN_GAME_SCORE) {
                    return true;
                }
                for (Plan next : plan.next) {
                    if (seen.add(next.gameValue + "_" + next.score)) {
                        nextLevel.add(next);
                    } else {
                        next.game = null;
                    }
                }
                if (plan != root) {
                    plan.game = null;
                }
                forgetWorst(nextLevel, width);
            }
            if (best != lastBest) {
                lastBest = best;
                lastBestStep = step;
            } else if (step - lastBestStep >= MAX_USELESS_STEPS) {
                return true;
            }
            cut |= nextLevel.size() > width;
            level = nextLevel.size() > width ? nextLevel.subList(0, width) : nextLevel;
        }
        return cut;
    }

    /**
     * Sort and keep only a few games in memory: one big board can take some MB
     */
    private static void forgetWorst(List<Plan> plans, int count) {
        plans.sort(Comparator.comparingInt((Plan p) -> -p.promise));
        for (int i = count; i < plans.size(); i++) {
            plans.get(i).game = null;
        }
    }

    private boolean isStopped() {
        return boards >= maxBoards
                || !ComputerPlayer.COMPUTER_DISABLE_TIMEOUT_IN_GAME_SIMULATIONS
                && (Thread.currentThread().isInterrupted() || System.nanoTime() > searchEnd);
    }

    /**
     * Try all actions from the board
     */
    private void expand(Plan plan) {
        if (plan.next != null) {
            return;
        }
        List<Plan> next = new ArrayList<>();
        Game game = getGame(plan);
        if (game != null && !game.checkIfGameIsOver()) {
            List<Ability> actions = ((SimulatedPlayer2) game.getPlayer(playerId)).simulatePriority(game);
            optimizer.accept(game, actions);
            Set<String> tried = new HashSet<>();
            // one of the same creatures can be already a target of a spell on the stack
            Game sameLook = game.getStack().isEmpty() ? game : null;
            for (Ability action : actions) {
                if (isStopped()) {
                    return; // half done, do not save as finished
                }
                if (action instanceof PassAbility || action instanceof StaticAbility // StaticAbility: morph, etc
                        || !tried.add(getKey(action, sameLook))) {
                    continue;
                }
                Plan child = tryAction(plan, action);
                if (child == null) {
                    continue;
                }
                if (Thread.currentThread().isInterrupted()) {
                    return; // some effects stop early when interrupted: do not trust that board
                }
                next.add(child);
                if (next.size() % MAX_GAMES_PER_BOARD == 0) {
                    forgetWorst(next, MAX_GAMES_PER_BOARD / 2);
                }
                if (child.score > best.score || child.score == best.score && child.parent == best.parent) {
                    best = child;
                    if (child.score >= GameStateEvaluator2.WIN_GAME_SCORE) {
                        break;
                    }
                }
            }
        }
        plan.next = next;
    }

    private Plan tryAction(Plan plan, Ability action) {
        Game game = getGame(plan);
        Plan child = new Plan(plan, action, game == null ? null : play(game, action));
        if (child.game == null) {
            return null;
        }
        if (action instanceof SpellAbility) {
            child.spells++;
        }
        child.score = evaluate(child.game) + child.spells * CAST_SCORE;
        child.promise = child.score + child.game.getPlayer(playerId).getManaPool().getMana().count() * FLOATING_MANA_SCORE;
        child.gameValue = gameValue(child.game);
        if (child.length == 1) {
            child.seen = getSeen(child.game);
            child.libraryChanged = isLibraryChanged(game, child.game);
        }
        bestByFirst.merge(getFirst(child), child, (a, b) -> b.score > a.score ? b : a);
        return child;
    }

    private Game getGame(Plan plan) {
        if (plan.game == null && plan.parent != null) {
            Game before = getGame(plan.parent);
            plan.game = before == null ? null : play(before, plan.action);
        }
        return plan.game;
    }

    /**
     * Board after the action and everything it triggers; null when it can't be played
     */
    private Game play(Game game, Ability action) {
        try {
            Game sim = game.createSimulationForAI();
            boards++;
            if (!sim.getPlayer(playerId).activateAbility((ActivatedAbility) action.copy(), sim)) {
                return null;
            }
            sim.applyEffects();
            resolveAll(sim);
            return sim;
        } catch (RuntimeException e) {
            // one broken card must not stop the bot from playing all others
            logger.error("AI: can't simulate " + action + " in " + game + ": " + e, e);
            if (failOnError) {
                throw e;
            }
            return null;
        }
    }

    private void resolveAll(Game sim) {
        sim.setCustomData(null); // triggers choose targets as in the real game
        sim.checkStateAndTriggered();
        for (int i = 0; i < MAX_RESOLVES && !sim.getStack().isEmpty() && !sim.checkIfGameIsOver(); i++) {
            StackObject object = sim.getStack().getFirst();
            object.resolve(sim);
            if (object instanceof StackAbility) {
                sim.getStack().remove(object, sim);
            }
            sim.applyEffects();
            sim.checkStateAndTriggered();
        }
        sim.getPlayers().resetPassed();
        sim.getPlayerList().setCurrent(playerId);
        sim.getState().setPriorityPlayerId(playerId);
    }

    /**
     * Same boards after different order of actions must have same value
     */
    private int gameValue(Game game) {
        StringBuilder sb = new StringBuilder(game.getState().getValue(true, game));
        for (Player player : game.getPlayers().values()) {
            Mana mana = player.getManaPool().getMana();
            sb.append(mana.count()).append(mana);
        }
        return sb.toString().hashCode();
    }

    private int evaluate(Game game) {
        int score = GameStateEvaluator2.evaluate(playerId, game).getTotalScore();
        if (comboBook != null && Math.abs(score) < GameStateEvaluator2.WIN_GAME_SCORE) {
            score += comboBook.getScore(game.getPlayer(playerId), game);
        }
        if (Math.abs(score) < GameStateEvaluator2.WIN_GAME_SCORE
                && game.isActivePlayer(playerId)
                && game.getTurnStepType() == PhaseStep.PRECOMBAT_MAIN) {
            score += getNextAttackScore(game);
        }
        return score;
    }

    /**
     * Main phase before combat: actions can make the attack better (haste, no blockers, etc)
     */
    private int getNextAttackScore(Game game) {
        Player player = game.getPlayer(playerId);
        int result = 0;
        for (UUID opponentId : game.getOpponents(playerId, true)) {
            Player opponent = game.getPlayer(opponentId);
            if (opponent == null || !opponent.isInGame()) {
                continue;
            }
            List<Permanent> attackers = player.getAvailableAttackers(opponentId, game);
            if (attackers.isEmpty()) {
                continue;
            }
            List<Permanent> blockers = opponent.getAvailableBlockers(game);
            if (attackers.stream().mapToInt(p -> p.getPower().getValue()).sum() * 2 >= opponent.getLife() // even with double strike
                    && !CombatUtil.canKillOpponent(game, attackers, blockers, opponent).isEmpty()) {
                return LETHAL_ATTACK_SCORE;
            }
            if (attackers.size() * blockers.size() <= MAX_ATTACK_PAIRS) {
                result = Math.max(result, new AttackPlanner(game, player, opponent).getValue());
            }
        }
        return result;
    }

    @Override
    public String toString() {
        List<String> names = new ArrayList<>();
        for (Plan plan = best; plan != null && plan.action != null; plan = plan.parent) {
            MageObject source = root.game.getObject(plan.action.getSourceId());
            names.add(0, plan.score + " " + (source == null ? "" : source.getName() + ": ") + plan.action);
        }
        return boards + " boards, score " + root.score + " -> " + best.score + " " + names;
    }
}
