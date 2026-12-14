package mage.client.game.board;

/**
 * Geometry of the peek-style hand dock (pure functions, no Swing): the cards form one centered row that overlaps
 * instead of scrolling, and only the top {@link #PEEK_VISIBLE_SHARE} of each card is visible at rest. The hovered
 * card rises by {@link #raiseOffset} so it is fully visible.
 */
public final class HandFanLayout {

    /**
     * Share of the card height visible at rest (owner decision 2026-12-12, spec section 3.4).
     */
    public static final double PEEK_VISIBLE_SHARE = 0.55;

    private HandFanLayout() {
    }

    /**
     * Left x of each card in a row of {@code cardCount} cards inside {@code [0, availableWidth)}:
     * <ul>
     * <li>cards that fit side by side do not overlap and the row is centered;</li>
     * <li>otherwise the cards overlap just enough to fit, evenly, from the left edge to the right edge: the overlap
     * grows with the card count;</li>
     * <li>the row never leaves the available width (there is no scrolling). {@code maxOverlap} is the overlap the
     * caller considers comfortable (a card keeps {@code cardWidth - maxOverlap} px visible): it is kept whenever the
     * row fits with it, and exceeded only when the hand is too large to fit otherwise. Then the even spread still
     * leaves every card a visible strip, instead of piling cards up at the edges or pushing them off screen.</li>
     * </ul>
     * Degenerate sizes give non-negative x (all 0 when not even one card fits). Positions are ascending.
     *
     * @param maxOverlap advisory only, it never changes the result: the overlap used is always the smallest one that
     *                   fits, so it stays within {@code maxOverlap} whenever that is possible, and the "always inside
     *                   the available width" rule wins when it is not. Kept in the signature as the documented comfort
     *                   limit (the brief's interface).
     */
    public static int[] positions(int cardCount, int cardWidth, int availableWidth, int maxOverlap) {
        int n = Math.max(0, cardCount);
        int[] xs = new int[n];
        int w = Math.max(0, cardWidth);
        int available = Math.max(0, availableWidth);
        if (n == 0 || w > available) {
            return xs; // nothing to place, or not even one card fits: all at 0
        }
        double step;
        int start;
        if ((long) n * w <= available) {
            step = w;
            start = (int) ((available - (long) n * w) / 2); // centered
        } else {
            // n >= 2 here (one card always fits at this point). The needed overlap is the smallest one that fits, so
            // it is <= maxOverlap whenever maxOverlap fits, and the width wins when it doesn't (see the doc above).
            // The row then fills the width exactly: first card at 0, last at available - w
            double needed = (double) ((long) n * w - available) / (n - 1);
            step = w - needed;
            start = 0;
        }
        int maxX = available - w;
        for (int i = 0; i < n; i++) {
            int x = start + (int) Math.round(i * step);
            xs[i] = Math.max(0, Math.min(maxX, x));
        }
        return xs;
    }

    /**
     * Height of the card part visible at rest.
     */
    public static int peekVisibleHeight(int cardHeight) {
        return (int) Math.round(Math.max(0, cardHeight) * PEEK_VISIBLE_SHARE);
    }

    /**
     * How far the hovered card rises: the hidden part of the card, so the raised card is fully visible.
     * Also the transparent headroom the dock keeps above the visible part, and how far it extends below the board.
     */
    public static int raiseOffset(int cardHeight) {
        return Math.max(0, cardHeight) - peekVisibleHeight(cardHeight);
    }

    /**
     * The raised card is lowered when the pointer is in its top {@code raiseOffset} px: the strip that only covers the
     * prompt bar because the card rose. Lowered, the card is entirely below that point (no raise/lower loop), and the
     * prompt bar's buttons are in front again.
     *
     * @param yInCard pointer y in the raised card's coordinates
     */
    public static boolean shouldLowerRaised(int yInCard, int raiseOffset) {
        return raiseOffset > 0 && yInCard < raiseOffset;
    }
}
