package mage.client.game.board;

/**
 * Size of the phase strip buttons (Untap ... Pass) in the right column above the phase badge (pure function, no
 * Swing state): the preferred GUI size, shrunk so the whole strip fits the height it may use.
 */
public final class PhaseStripLayout {

    private PhaseStripLayout() {
    }

    /**
     * @param preferredSize   button size from the GUI size settings
     * @param gap             vertical gap per button
     * @param count           number of buttons
     * @param availableHeight height the strip may use
     * @param minSize         smallest button size (used even when the strip does not fit)
     */
    public static int buttonSize(int preferredSize, int gap, int count, int availableHeight, int minSize) {
        if (count <= 0) {
            return preferredSize;
        }
        int fit = availableHeight / count - gap;
        return Math.max(minSize, Math.min(preferredSize, fit));
    }
}
