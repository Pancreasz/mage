package mage.player.ai;

import mage.MageObject;
import mage.cards.Card;
import mage.constants.CommanderCardType;
import mage.game.Game;
import mage.game.permanent.Permanent;
import mage.players.Player;
import org.apache.log4j.Logger;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * AI: known combos of one deck, data from commanderspellbook.com in combos.txt
 */
public final class ComboBook {

    private static final Logger logger = Logger.getLogger(ComboBook.class);

    private static final int MAX_COMBOS = 60; // the file has the most popular first
    private static final int WIN_SCORE = 3000;
    private static final int ENDLESS_SCORE = 1000; // endless mana or cards, it needs something more to win

    private static final class Piece {
        final String name;
        final String zones; // letters, see combos.txt

        Piece(String text) {
            int pos = text.indexOf(':');
            this.zones = text.substring(0, pos);
            this.name = getKey(text.substring(pos + 1));
        }
    }

    private final Map<List<Piece>, Integer> combos = new LinkedHashMap<>(); // pieces, score

    /**
     * Combos with own cards only
     */
    public ComboBook(UUID playerId, Game game) { // public: the server loads the mad bot with another class loader
        Set<String> deck = new HashSet<>();
        for (Card card : game.getCards()) {
            if (card.isOwnedBy(playerId)) {
                deck.add(getKey(card.getName()));
            }
        }
        try (InputStream stream = ComboBook.class.getResourceAsStream("combos.txt");
             BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null && combos.size() < MAX_COMBOS) {
                if (line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split("\t");
                List<Piece> pieces = new ArrayList<>();
                for (int i = 1; i < parts.length; i++) {
                    Piece piece = new Piece(parts[i]);
                    if (!deck.contains(piece.name)) {
                        break;
                    }
                    pieces.add(piece);
                }
                if (pieces.size() == parts.length - 1) {
                    combos.put(pieces, "2".equals(parts[0]) ? WIN_SCORE : ENDLESS_SCORE);
                }
            }
        } catch (IOException | RuntimeException e) {
            logger.error("AI: can't read combos, play without it: " + e, e);
        }
    }

    boolean isEmpty() {
        return combos.isEmpty();
    }

    /**
     * Names as in combos.txt: first half of cards with two names
     */
    private static String getKey(String name) {
        int pos = name.indexOf(" // ");
        return (pos < 0 ? name : name.substring(0, pos)).toLowerCase(Locale.ENGLISH);
    }

    /**
     * How close is the best combo
     */
    public int getScore(Player player, Game game) {
        return combos.isEmpty() ? 0 : getScore(getPlaces(player, game));
    }

    private int getScore(Map<String, String> places) {
        int best = 0;
        for (Map.Entry<List<Piece>, Integer> combo : combos.entrySet()) {
            double ready = 0;
            for (Piece piece : combo.getKey()) {
                ready += getReady(piece, places.getOrDefault(piece.name, ""));
            }
            ready /= combo.getKey().size();
            best = Math.max(best, (int) (combo.getValue() * ready * ready * ready));
        }
        return best;
    }

    private static double getReady(Piece piece, String places) {
        for (int i = 0; i < places.length(); i++) {
            char place = places.charAt(i);
            if (place != 'H' && piece.zones.indexOf(place) >= 0) {
                return 1;
            }
        }
        return places.contains("H") ? 0.7 : places.contains("C") ? 0.5 : 0;
    }

    private boolean isSameCombo(MageObject first, MageObject second) {
        return combos.keySet().stream().anyMatch(pieces -> hasPiece(pieces, first.getName()) && hasPiece(pieces, second.getName()));
    }

    private static boolean hasPiece(List<Piece> pieces, String name) {
        return pieces.stream().anyMatch(piece -> piece.name.equals(getKey(name)));
    }

    /**
     * Card name -> letters of own zones
     */
    private Map<String, String> getPlaces(Player player, Game game) {
        Map<String, String> res = new HashMap<>();
        for (Permanent permanent : game.getBattlefield().getAllActivePermanents(player.getId())) {
            Permanent attachedTo = permanent.getAttachedTo() == null ? null : game.getPermanent(permanent.getAttachedTo());
            // aura on a wrong creature is lost for the combo
            if (attachedTo == null || !attachedTo.isCreature(game) || isSameCombo(permanent, attachedTo)) {
                res.merge(getKey(permanent.getName()), "B", String::concat);
            }
        }
        player.getHand().getCards(game).forEach(card -> res.merge(getKey(card.getName()), "H", String::concat));
        player.getGraveyard().getCards(game).forEach(card -> res.merge(getKey(card.getName()), "G", String::concat));
        game.getCommanderCardsFromCommandZone(player, CommanderCardType.ANY).forEach(card -> res.merge(getKey(card.getName()), "C", String::concat));
        return res;
    }

    /**
     * Search for a card: the one that makes the best combo closer
     *
     * @return null when combos don't need any of it
     */
    <T> T getMissing(Collection<T> cards, Player player, Game game) {
        if (combos.isEmpty()) {
            return null;
        }
        Map<String, String> places = getPlaces(player, game);
        int best = getScore(places);
        T res = null;
        for (T card : cards) {
            if (card instanceof MageObject) {
                Map<String, String> after = new HashMap<>(places);
                after.merge(getKey(((MageObject) card).getName()), "H", String::concat);
                int score = getScore(after);
                if (score > best) {
                    best = score;
                    res = card;
                }
            }
        }
        // one piece without others is not better than a good card
        return best >= ENDLESS_SCORE / 3 ? res : null;
    }

    /**
     * Combo in play: tapped pieces that must be used again, example: Kiki-Jiki for the trigger of Zealous Conscripts,
     * or the first Zealous Conscripts with Splinter Twin for the trigger of its copy
     */
    boolean isPartner(MageObject source, Permanent permanent, boolean isUntappedToo, Player player, Game game) {
        return (permanent.isTapped() || isUntappedToo)
                && permanent.isControlledBy(player.getId())
                && !source.getId().equals(permanent.getId())
                && (!getKey(source.getName()).equals(getKey(permanent.getName())) || !permanent.getAttachments().isEmpty())
                && isInPlay(player, game, source.getName(), permanent.getName());
    }

    /**
     * Are the cards parts of one combo with all pieces ready?
     */
    public boolean isInPlay(Player player, Game game, String... names) {
        if (combos.isEmpty()) {
            return false;
        }
        Map<String, String> places = null;
        for (List<Piece> pieces : combos.keySet()) {
            boolean found = true;
            for (String name : names) {
                found = found && hasPiece(pieces, name);
            }
            if (!found) {
                continue;
            }
            if (places == null) {
                places = getPlaces(player, game);
            }
            boolean ready = true;
            for (Piece piece : pieces) {
                ready = ready && getReady(piece, places.getOrDefault(piece.name, "")) == 1;
            }
            if (ready) {
                return true;
            }
        }
        return false;
    }
}
