package mage.player.ai;

import mage.Mana;
import mage.cards.Card;
import mage.game.Game;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * AI: mulligan choices
 */
final class OpeningHand {

    private static final int CHEAP = 2; // mana value of early mana rocks
    private static final int EARLY = 3; // must have something to play until this turn
    private static final int MAX_LANDS = 5;
    private static final int ALL_COLORS = 31;

    private final Collection<Card> cards;
    private final Game game;
    private final List<Card> lands;
    private final long rocks;

    OpeningHand(Collection<Card> cards, Game game) {
        this.cards = cards;
        this.game = game;
        this.lands = cards.stream().filter(card -> card.isLand(game)).collect(Collectors.toList());
        this.rocks = cards.stream().filter(this::isCheapRock).count();
    }

    /**
     * @param isFree next hand has same size, so an average hand is not enough to keep
     */
    boolean isBad(boolean isFree) {
        if (lands.size() > Math.min(MAX_LANDS, cards.size() - 2)) {
            return true;
        }
        if (lands.size() < 2) {
            return lands.isEmpty() || rocks < 2;
        }
        return isFree && (lands.size() + rocks < EARLY || cards.stream().noneMatch(this::isEarlyPlay));
    }

    /**
     * Card to put on the bottom of the library
     */
    UUID getWorst() {
        boolean tooManyLands = lands.size() > 4 || lands.size() == cards.size();
        return cards.stream()
                .filter(card -> card.isLand(game) == tooManyLands)
                .max(Comparator.comparingInt(Card::getManaValue))
                .map(Card::getId)
                .orElse(null);
    }

    private boolean isCheapRock(Card card) {
        return !card.isLand(game) && card.isPermanent(game) && card.getManaValue() <= CHEAP && !card.getMana().isEmpty();
    }

    private boolean isEarlyPlay(Card card) {
        if (card.isLand(game) || card.getManaValue() > EARLY) {
            return false;
        }
        int colors = 0;
        for (Card land : lands) {
            if (land.getMana().isEmpty()) {
                return true; // fetch lands can find any color
            }
            for (Mana mana : land.getMana()) {
                colors |= mana.getAny() > 0 ? ALL_COLORS : getColors(mana);
            }
        }
        return (getColors(card.getManaCost().getMana()) & ~colors) == 0;
    }

    private static int getColors(Mana mana) {
        return (mana.getWhite() > 0 ? 1 : 0)
                | (mana.getBlue() > 0 ? 2 : 0)
                | (mana.getBlack() > 0 ? 4 : 0)
                | (mana.getRed() > 0 ? 8 : 0)
                | (mana.getGreen() > 0 ? 16 : 0);
    }
}
