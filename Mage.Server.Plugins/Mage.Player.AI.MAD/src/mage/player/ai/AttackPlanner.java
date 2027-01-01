package mage.player.ai;

import mage.abilities.Ability;
import mage.abilities.ActivatedAbility;
import mage.abilities.costs.common.TapSourceCost;
import mage.abilities.keyword.DeathtouchAbility;
import mage.abilities.keyword.IndestructibleAbility;
import mage.abilities.keyword.VigilanceAbility;
import mage.game.Game;
import mage.game.permanent.Permanent;
import mage.player.ai.score.ArtificialScoringSystem;
import mage.player.ai.score.GameStateEvaluator2;
import mage.players.Player;

import java.util.*;

/**
 * AI: which creatures must attack one opponent. Compares the damage with creatures lost to good blocks and with the
 * damage of the next attack from opponents, when attackers are tapped.
 */
final class AttackPlanner {

    private final Game game;
    private final Player me;
    private final Player defender;
    private final List<Permanent> blockers;

    private final Map<UUID, Integer> scores = new HashMap<>();
    private final Map<UUID, Set<UUID>> canBlock = new HashMap<>(); // blocker -> attackers

    private List<Permanent> attackers = new ArrayList<>();
    private int value = 0;

    AttackPlanner(Game game, Player me, Player defender) {
        this.game = game;
        this.me = me;
        this.defender = defender;
        this.blockers = defender.getAvailableBlockers(game);

        List<Permanent> candidates = new ArrayList<>();
        for (Permanent permanent : me.getAvailableAttackers(defender.getId(), game)) {
            if (permanent.getPower().getValue() > 0
                    && !hasTapAbility(permanent, true)
                    && (!hasTapAbility(permanent, false) || blockers.stream().noneMatch(b -> b.canBlock(permanent.getId(), game)))) {
                candidates.add(permanent);
            }
        }
        for (Permanent blocker : blockers) {
            Set<UUID> can = new HashSet<>();
            for (Permanent attacker : candidates) {
                if (blocker.canBlock(attacker.getId(), game)) {
                    can.add(attacker.getId());
                }
            }
            canBlock.put(blocker.getId(), can);
        }
        // creatures that nobody can kill first, then the cheapest
        Map<UUID, Integer> order = new HashMap<>();
        for (Permanent permanent : candidates) {
            boolean safe = blockers.stream().noneMatch(b -> canBlock.get(b.getId()).contains(permanent.getId()) && kills(b, permanent));
            order.put(permanent.getId(), safe ? -1 : score(permanent));
        }
        candidates.sort(Comparator.comparingInt(p -> order.get(p.getId())));
        for (int count = 1; count <= candidates.size(); count++) {
            int countValue = evaluate(candidates.subList(0, count));
            if (countValue > value) {
                value = countValue;
                attackers = new ArrayList<>(candidates.subList(0, count));
            }
        }
    }

    /**
     * @return 0 when it's better to stay home
     */
    int getValue() {
        return value;
    }

    List<Permanent> getAttackers() {
        return attackers;
    }

    /**
     * Creatures with tap abilities are for work, not for attack: Krenko, Mob Boss stays home while he can make goblins,
     * mana creatures attack only without blockers
     */
    private boolean hasTapAbility(Permanent permanent, boolean usableNow) {
        if (permanent.getAbilities(game).contains(VigilanceAbility.getInstance())) {
            return false;
        }
        for (Ability ability : permanent.getAbilities(game)) {
            if (ability instanceof ActivatedAbility && ability.getCosts().stream().anyMatch(TapSourceCost.class::isInstance)
                    && (!usableNow || !ability.isManaAbility() && ((ActivatedAbility) ability).canActivate(me.getId(), game).canActivate())) {
                return true;
            }
        }
        return false;
    }

    private int score(Permanent permanent) {
        return scores.computeIfAbsent(permanent.getId(), id -> GameStateEvaluator2.evaluatePermanent(permanent, game, false));
    }

    private boolean kills(Permanent source, Permanent target) {
        if (source.getPower().getValue() <= 0 || target.getAbilities(game).contains(IndestructibleAbility.getInstance())) {
            return false;
        }
        return source.getAbilities(game).contains(DeathtouchAbility.getInstance())
                || source.getPower().getValue() >= target.getToughness().getValue() - target.getDamage();
    }

    private int evaluate(List<Permanent> attack) {
        // blocks: each blocker takes the best trade for its owner
        Set<UUID> blocked = new HashSet<>();
        int result = 0;
        for (Permanent blocker : blockers) {
            Permanent bestAttacker = null;
            int bestTrade = 0;
            for (Permanent attacker : attack) {
                if (blocked.contains(attacker.getId()) || !canBlock.get(blocker.getId()).contains(attacker.getId())) {
                    continue;
                }
                int trade = (kills(blocker, attacker) ? score(attacker) : 0) - (kills(attacker, blocker) ? score(blocker) : 0)
                        + attacker.getPower().getValue(); // no kills: stop the biggest
                if (trade > bestTrade) {
                    bestTrade = trade;
                    bestAttacker = attacker;
                }
            }
            if (bestAttacker != null) {
                blocked.add(bestAttacker.getId());
                result -= bestTrade;
            }
        }

        int damage = 0;
        for (Permanent attacker : attack) {
            if (!blocked.contains(attacker.getId())) {
                damage += attacker.getPower().getValue();
            }
        }
        result += lifeScore(defender.getLife()) - lifeScore(defender.getLife() - damage);

        // next attack from the strongest opponent
        Set<UUID> tapped = new HashSet<>();
        for (Permanent attacker : attack) {
            if (blocked.contains(attacker.getId()) || !attacker.getAbilities(game).contains(VigilanceAbility.getInstance())) {
                tapped.add(attacker.getId());
            }
        }
        int home = me.getLife() - getNextDamage(Collections.emptySet());
        int away = me.getLife() - getNextDamage(tapped);
        if (away <= 0 && home > 0) {
            return Integer.MIN_VALUE; // can lose the game
        }
        return result - (lifeScore(home) - lifeScore(away)) / 2;
    }

    private int getNextDamage(Set<UUID> tapped) {
        int home = 0;
        for (Permanent permanent : me.getAvailableBlockers(game)) {
            if (!tapped.contains(permanent.getId())) {
                home++;
            }
        }
        int worst = 0;
        for (UUID opponentId : game.getOpponents(me.getId(), true)) {
            List<Integer> powers = new ArrayList<>();
            for (Permanent permanent : game.getBattlefield().getAllActivePermanents(opponentId)) {
                if (permanent.isCreature(game)) {
                    powers.add(permanent.getPower().getValue());
                }
            }
            powers.sort(Comparator.reverseOrder());
            worst = Math.max(worst, powers.stream().skip(home).mapToInt(Integer::intValue).filter(p -> p > 0).sum());
        }
        return worst;
    }

    private static int lifeScore(int life) {
        return ArtificialScoringSystem.getLifeScore(Math.max(0, life));
    }
}
