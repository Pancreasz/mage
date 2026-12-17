package mage.client.game.board;

import java.awt.Rectangle;

/**
 * Geometry of the merged exile window (pure functions, no Swing state): its first spot on the desktop, and a saved
 * spot kept on the current desktop.
 */
public final class ExileWindowLayout {

    public static final double MAX_WIDTH_SHARE = 0.55;
    public static final double MAX_HEIGHT_SHARE = 0.50;
    public static final int TOP_MARGIN = 40;
    public static final int MIN_WIDTH = 240;
    public static final int MIN_HEIGHT = 140;
    public static final int MIN_VISIBLE = 60; // px of a saved window that always stay on the desktop

    private ExileWindowLayout() {
    }

    /**
     * First spot: centered near the top, as wide as the widest row needs and as tall as its rows need, capped to
     * a share of the desktop so it never covers the whole board
     *
     * @param desktopW  desktop width
     * @param desktopH  desktop height
     * @param needWidth width the widest row of cards needs (window chrome included)
     * @param needHeight height all rows need (window chrome included)
     */
    public static Rectangle defaultBounds(int desktopW, int desktopH, int needWidth, int needHeight) {
        int maxW = Math.max(MIN_WIDTH, (int) Math.round(desktopW * MAX_WIDTH_SHARE));
        int maxH = Math.max(MIN_HEIGHT, (int) Math.round(desktopH * MAX_HEIGHT_SHARE));
        int w = Math.max(MIN_WIDTH, Math.min(maxW, needWidth));
        int h = Math.max(MIN_HEIGHT, Math.min(maxH, needHeight));
        int x = Math.max(0, (desktopW - w) / 2);
        return new Rectangle(x, Math.min(TOP_MARGIN, Math.max(0, desktopH - h)), w, h);
    }

    /**
     * A saved spot on the current desktop (it may be smaller than when saved): size capped to the desktop, and at
     * least {@link #MIN_VISIBLE} px of the window (its title bar included) stay reachable
     */
    public static Rectangle keepOnDesktop(Rectangle saved, int desktopW, int desktopH) {
        int w = Math.max(Math.min(MIN_WIDTH, desktopW), Math.min(saved.width, desktopW));
        int h = Math.max(Math.min(MIN_HEIGHT, desktopH), Math.min(saved.height, desktopH));
        int visible = Math.min(MIN_VISIBLE, w);
        int x = Math.max(visible - w, Math.min(saved.x, desktopW - visible));
        int y = Math.max(0, Math.min(saved.y, desktopH - Math.min(MIN_VISIBLE, h)));
        return new Rectangle(x, y, w, h);
    }
}
