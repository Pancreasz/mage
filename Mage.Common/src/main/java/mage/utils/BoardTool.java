package mage.utils;

import mage.MageObject;
import mage.abilities.Ability;
import mage.abilities.common.SimpleStaticAbility;
import mage.abilities.effects.common.InfoEffect;
import mage.abilities.keyword.*;
import mage.cards.Card;
import mage.cards.decks.importer.CardLookup;
import mage.cards.repository.CardInfo;
import mage.cards.repository.TokenInfo;
import mage.constants.Outcome;
import mage.constants.SubType;
import mage.constants.Zone;
import mage.counters.CounterType;
import mage.game.Game;
import mage.game.permanent.Permanent;
import mage.game.permanent.PermanentToken;
import mage.game.permanent.token.Token;
import mage.game.permanent.token.TokenImpl;
import mage.game.permanent.token.custom.CreatureToken;
import mage.players.Player;
import mage.util.CardUtil;
import mage.util.functions.CopyTokenFunction;
import org.apache.log4j.Logger;

import java.lang.reflect.Modifier;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Shortcut for loops: puts many tokens or counters on the battlefield at once, instead of repeating the loop by hand.
 * In a normal game every other human player must allow it. In test mode nobody is asked, and it can also put any card
 * from the card database on the battlefield.
 * <p>
 * Request fields (all strings):
 * kind: token, copy, counter or card; amount;
 * react: "true" - by the rules, other cards see it (triggers, doublers); else exactly that many and nothing triggers;
 * player: id of the player who gets it (token, copy, card);
 * token: class name of a token, or empty for an own one with name, power, toughness, colors ("WR") and subtypes ("Goblin,Warrior");
 * power, toughness, abilities ("flying,haste"): also change a known token;
 * permanent: id of the permanent (copy, counter); counter: its name;
 * card: name of the card
 */
public final class BoardTool {

    private static final Logger logger = Logger.getLogger(BoardTool.class);

    public static final int MAX_TOKENS = 500; // the limit per player, see TokenImpl
    public static final int MAX_CARDS = 100;
    public static final int MAX_COUNTERS = 100_000_000; // a sum of many must still fit in an int
    public static final int MAX_COUNTERS_WITH_EVENTS = 1000; // the game makes one event per counter
    private static final int MAX_PT = 1_000_000;

    private static final Map<String, Supplier<Ability>> ABILITIES = new LinkedHashMap<>();

    static {
        ABILITIES.put("flying", FlyingAbility::getInstance);
        ABILITIES.put("first strike", FirstStrikeAbility::getInstance);
        ABILITIES.put("double strike", DoubleStrikeAbility::getInstance);
        ABILITIES.put("deathtouch", DeathtouchAbility::getInstance);
        ABILITIES.put("defender", DefenderAbility::getInstance);
        ABILITIES.put("haste", HasteAbility::getInstance);
        ABILITIES.put("hexproof", HexproofAbility::getInstance);
        ABILITIES.put("indestructible", IndestructibleAbility::getInstance);
        ABILITIES.put("lifelink", LifelinkAbility::getInstance);
        ABILITIES.put("menace", () -> new MenaceAbility());
        ABILITIES.put("reach", ReachAbility::getInstance);
        ABILITIES.put("trample", TrampleAbility::getInstance);
        ABILITIES.put("vigilance", VigilanceAbility::getInstance);
    }

    private interface Work {
        void run();
    }

    private static final class RequestException extends Exception {
        RequestException(String message) {
            super(message);
        }
    }

    private BoardTool() {
    }

    public static boolean isTestMode() {
        return Boolean.getBoolean("xmage.testMode");
    }

    /**
     * Must be called in the game thread, while the player has priority
     */
    public static void execute(Game game, Player player, Map<?, ?> request, boolean testMode) {
        try {
            StringBuilder what = new StringBuilder();
            Work work = prepare(game, player, request, testMode, what);
            if (!testMode && !isAllowedByOthers(game, player, what.toString())) {
                return;
            }
            game.informPlayers(player.getLogName() + (testMode ? " (cheat): " : " (loop shortcut): ") + what);
            work.run();
            game.applyEffects();
        } catch (RequestException e) {
            game.informPlayer(player, e.getMessage());
        } finally {
            // the questions to other players moved it
            game.getState().setPriorityPlayerId(player.getId());
            game.fireUpdatePlayersEvent();
        }
    }

    private static boolean isAllowedByOthers(Game game, Player player, String what) {
        for (UUID id : game.getState().getPlayersInRange(player.getId(), game)) {
            Player other = game.getPlayer(id);
            if (other == null || other == player || !other.isHuman() || !other.canRespond()) {
                continue;
            }
            if (!other.chooseUse(Outcome.Neutral, player.getLogName() + " wants to use a loop shortcut: " + what + ". Allow it?",
                    null, "Allow", "Refuse", null, game)) {
                game.informPlayers(other.getLogName() + " did not allow the loop shortcut of " + player.getLogName() + ": " + what);
                return false;
            }
        }
        return true;
    }

    /**
     * Checks the whole request before anybody is asked
     */
    private static Work prepare(Game game, Player player, Map<?, ?> request, boolean testMode, StringBuilder what) throws RequestException {
        boolean react = "true".equals(text(request, "react"));
        String kind = text(request, "kind");
        switch (kind) {
            case "token":
            case "copy": {
                Player owner = owner(game, request);
                int amount = number(request, "amount", 1, MAX_TOKENS);
                int free = MAX_TOKENS - game.getBattlefield().countTokens(owner.getId());
                if (amount > free) {
                    throw new RequestException("XMage allows " + MAX_TOKENS + " tokens per player: "
                            + owner.getName() + " can get " + Math.max(0, free) + " more.");
                }
                Token token = kind.equals("copy")
                        ? CopyTokenFunction.createTokenCopy(permanent(game, request), game)
                        : token(request);
                change(token, request);
                what.append(amount).append(" x ").append(describe(token)).append(" for ").append(owner.getLogName());
                return () -> putTokens(game, player, owner, token, amount, react);
            }
            case "counter": {
                Permanent permanent = permanent(game, request);
                CounterType type = CounterType.findByName(text(request, "counter"));
                if (type == null) {
                    throw new RequestException("Unknown counter.");
                }
                int amount = number(request, "amount", 1, react ? MAX_COUNTERS_WITH_EVENTS : MAX_COUNTERS);
                if ((long) amount + permanent.getCounters(game).getCount(type) > MAX_COUNTERS) {
                    throw new RequestException("That are too many counters on one card.");
                }
                Player controller = game.getPlayer(permanent.getControllerId());
                what.append(amount).append(" x ").append(type.getName()).append(" counter on ").append(permanent.getLogName());
                if (controller != null && controller != player) {
                    what.append(" of ").append(controller.getLogName());
                }
                return () -> {
                    if (react) {
                        permanent.addCounters(type.createInstance(amount), player.getId(), source(player, permanent), game);
                    } else {
                        permanent.getCounters(game).addCounter(type.createInstance(amount));
                    }
                };
            }
            case "card": {
                if (!testMode) {
                    throw new RequestException("Cards can only be put on the battlefield in test mode.");
                }
                Player owner = owner(game, request);
                int amount = number(request, "amount", 1, MAX_CARDS);
                CardInfo info = CardLookup.instance.lookupCardInfo(text(request, "card"), null, null);
                Card sample = info == null ? null : info.createCard();
                if (sample == null) {
                    throw new RequestException("Unknown card.");
                }
                if (!sample.isPermanent(game)) {
                    throw new RequestException(sample.getName() + " can't be on the battlefield.");
                }
                what.append(amount).append(" x ").append(sample.getName()).append(" for ").append(owner.getLogName());
                return () -> putCards(game, player, owner, info, amount, react);
            }
            default:
                throw new RequestException("Unknown board tool request.");
        }
    }

    private static void putTokens(Game game, Player player, Player owner, Token token, int amount, boolean react) {
        Ability source = source(player, token);
        if (react) {
            token.putOntoBattlefield(amount, game, source, owner.getId(), false, false);
            return;
        }
        // same logic as in TokenImpl, but without events
        setImage((TokenImpl) token, game);
        if (token.getBackFace() != null) {
            setImage((TokenImpl) token.getBackFace(), game);
        }
        int order = game.getState().getNextPermanentOrderNumber();
        for (int i = 0; i < amount; i++) {
            PermanentToken permanent = new PermanentToken(token, owner.getId(), game);
            game.getState().addCard(permanent);
            game.getPermanentsEntering().put(permanent.getId(), permanent);
            permanent.entersBattlefield(source, game, Zone.OUTSIDE, false); // always false without events
            game.addPermanent(permanent, order);
            permanent.setZone(Zone.BATTLEFIELD, game);
            game.getPermanentsEntering().remove(permanent.getId());
        }
    }

    private static void setImage(TokenImpl token, Game game) {
        TokenInfo image = TokenImpl.generateTokenInfo(token, game, null);
        token.setExpansionSetCode(image.getSetCode());
        token.setImageNumber(image.getImageNumber());
    }

    private static void putCards(Game game, Player player, Player owner, CardInfo info, int amount, boolean react) {
        Set<Card> cards = new LinkedHashSet<>();
        for (int i = 0; i < amount; i++) {
            cards.add(info.createCard());
        }
        game.loadCards(cards, owner.getId());
        if (react) {
            owner.moveCards(cards, Zone.BATTLEFIELD, source(owner, cards.iterator().next()), game);
        } else {
            for (Card card : cards) {
                CardUtil.putCardOntoBattlefieldWithEffects(source(owner, card), game, card, owner, false);
            }
        }
    }

    /**
     * Fake ability: the game needs a source for its events
     */
    private static Ability source(Player player, MageObject object) {
        Ability source = new SimpleStaticAbility(Zone.OUTSIDE, new InfoEffect("board tool"));
        source.setControllerId(player.getId());
        source.setSourceId(object.getId());
        return source;
    }

    private static Token token(Map<?, ?> request) throws RequestException {
        String className = text(request, "token");
        if (!className.isEmpty()) {
            // a name only, so nothing outside of the tokens package can be loaded
            if (className.matches("[A-Za-z0-9_]{1,100}")) {
                try {
                    Class<?> c = Class.forName("mage.game.permanent.token." + className);
                    if (TokenImpl.class.isAssignableFrom(c) && !Modifier.isAbstract(c.getModifiers())) {
                        return (Token) c.getConstructor().newInstance();
                    }
                } catch (ReflectiveOperationException | LinkageError e) {
                    logger.warn("Board tool: can't create token " + className, e);
                }
            }
            throw new RequestException("Unknown token.");
        }
        CreatureToken token = new CreatureToken(number(request, "power", 0, MAX_PT), number(request, "toughness", 0, MAX_PT));
        for (String s : list(request, "subtypes")) {
            SubType subType = Arrays.stream(SubType.values())
                    .filter(t -> t.getDescription().equalsIgnoreCase(s))
                    .findFirst()
                    .orElseThrow(() -> new RequestException("Unknown creature type: " + clean(s)));
            token.withSubType(subType);
        }
        String colors = text(request, "colors");
        if (!colors.matches("[WUBRG]{0,5}")) {
            throw new RequestException("Unknown color.");
        }
        token.withColor(colors);
        String name = clean(text(request, "name"));
        if (!name.isEmpty()) {
            token.withName(name);
        } else if (token.getSubtype().isEmpty()) {
            throw new RequestException("The token needs a name or a creature type.");
        }
        return token;
    }

    private static void change(Token token, Map<?, ?> request) throws RequestException {
        if (token.isCreature()) {
            if (!text(request, "power").isEmpty()) {
                token.setPower(number(request, "power", 0, MAX_PT));
            }
            if (!text(request, "toughness").isEmpty()) {
                token.setToughness(number(request, "toughness", 0, MAX_PT));
            }
        }
        for (String name : list(request, "abilities")) {
            Supplier<Ability> ability = ABILITIES.get(name);
            if (ability == null) {
                throw new RequestException("Unknown ability: " + clean(name));
            }
            Ability added = ability.get();
            if (token.getAbilities().stream().noneMatch(a -> a.getClass() == added.getClass())) {
                token.addAbility(added);
            }
        }
    }

    private static String describe(Token token) {
        String res = token.getName();
        if (token.isCreature()) {
            res += " " + token.getPower().getValue() + "/" + token.getToughness().getValue();
        }
        String abilities = ABILITIES.entrySet().stream()
                .filter(e -> token.getAbilities().stream().anyMatch(a -> a.getClass() == e.getValue().get().getClass()))
                .map(Map.Entry::getKey)
                .collect(Collectors.joining(", "));
        return abilities.isEmpty() ? res : res + " with " + abilities;
    }

    private static Player owner(Game game, Map<?, ?> request) throws RequestException {
        Player owner = game.getPlayer(id(request, "player"));
        if (owner == null || !owner.isInGame()) {
            throw new RequestException("That player is not in the game.");
        }
        return owner;
    }

    private static Permanent permanent(Game game, Map<?, ?> request) throws RequestException {
        Permanent permanent = game.getPermanent(id(request, "permanent"));
        if (permanent == null || !permanent.isPhasedIn()) {
            throw new RequestException("That card is no longer on the battlefield.");
        }
        return permanent;
    }

    private static UUID id(Map<?, ?> request, String field) throws RequestException {
        try {
            return UUID.fromString(text(request, field));
        } catch (IllegalArgumentException e) {
            throw new RequestException("Wrong " + field + ".");
        }
    }

    private static int number(Map<?, ?> request, String field, int min, int max) throws RequestException {
        String s = text(request, field);
        // 9 digits always fit in an int
        int n = s.matches("[0-9]{1,9}") ? Integer.parseInt(s) : -1;
        if (n < min || n > max) {
            throw new RequestException("The " + field + " must be a number from " + min + " to " + max + ".");
        }
        return n;
    }

    private static List<String> list(Map<?, ?> request, String field) {
        return Arrays.stream(text(request, field).split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .limit(20)
                .collect(Collectors.toList());
    }

    private static String text(Map<?, ?> request, String field) {
        Object value = request.get(field);
        return value instanceof String ? ((String) value).trim() : "";
    }

    /**
     * Names are shown to other players as html
     */
    private static String clean(String s) {
        String res = s.replaceAll("[^\\p{L}\\p{N} ',-]", "").trim();
        return res.length() > 40 ? res.substring(0, 40) : res;
    }
}
