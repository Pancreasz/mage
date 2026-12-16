package mage.client.game.board;

import java.awt.Insets;
import java.awt.Rectangle;

/**
 * Geometry of the card detail overlay (pure function, no Swing state): "medium" size, anchored top-left of the
 * seats area, just right of the left corner button column.
 * <p>
 * Height: 50% of the seats-area height (never more than the seats area minus the top and bottom margins). Width:
 * from the real card aspect, capped to 30% of the board width; the height then follows the capped width. The big
 * card inside gets the inner width and inner width * coef height, so the overlay is sized to fit it exactly.
 */
public final class CardDetailLayout {

    public static final double HEIGHT_SHARE = 0.50;
    public static final double MAX_WIDTH_SHARE = 0.30;

    private CardDetailLayout() {
    }

    /**
     * @param board       board bounds (the seats area starts at its top)
     * @param seatsHeight height of the seats area
     * @param leftColumn  width of the left corner button column, margin included (keep-out)
     * @param margin      gap to the board edge
     * @param border      overlay border insets
     * @param cardCoef    card height / width (GUISizeHelper.CARD_WIDTH_TO_HEIGHT_COEF)
     */
    public static Rectangle bounds(Rectangle board, int seatsHeight, int leftColumn, int margin, Insets border, float cardCoef) {
        int borderW = border.left + border.right;
        int borderH = border.top + border.bottom;
        int maxHeight = Math.min(
                (int) Math.round(seatsHeight * HEIGHT_SHARE),
                Math.max(0, seatsHeight - 2 * margin));
        int width = Math.min(
                (int) Math.floor(Math.max(0, maxHeight - borderH) / cardCoef) + borderW,
                (int) Math.round(board.width * MAX_WIDTH_SHARE));
        int height = Math.min(maxHeight,
                (int) Math.ceil(Math.max(0, width - borderW) * cardCoef) + borderH);
        return new Rectangle(board.x + margin + leftColumn, margin, Math.max(0, width), Math.max(0, height));
    }

    /**
     * Bounds of a card detail the user moved or resized: the requested top-left corner and width, with the height
     * following the card aspect (the card never stretches). The card width stays between minCardWidth and the
     * largest card that fits the area; the whole overlay stays inside the area.
     *
     * @param x            requested overlay x
     * @param y            requested overlay y
     * @param width        requested overlay width (chrome included)
     * @param area         where the overlay may be (the seats area minus margins)
     * @param chrome       space around the card: border insets, plus the drag handle height on top
     * @param cardCoef     card height / width (GUISizeHelper.CARD_WIDTH_TO_HEIGHT_COEF)
     * @param minCardWidth smallest card width (ignored when the area is smaller)
     */
    public static Rectangle place(int x, int y, int width, Rectangle area, Insets chrome, float cardCoef, int minCardWidth) {
        int chromeW = chrome.left + chrome.right;
        int chromeH = chrome.top + chrome.bottom;
        int maxCard = Math.max(0, Math.min(area.width - chromeW, (int) Math.floor((area.height - chromeH) / cardCoef)));
        int card = Math.max(Math.min(minCardWidth, maxCard), Math.min(maxCard, width - chromeW));
        int w = card + chromeW;
        int h = Math.min((int) Math.ceil(card * cardCoef) + chromeH, Math.max(0, area.height));
        int px = Math.max(area.x, Math.min(x, area.x + area.width - w));
        int py = Math.max(area.y, Math.min(y, area.y + area.height - h));
        return new Rectangle(px, py, w, h);
    }

    /**
     * Card width after dragging the bottom-right resize grip by (dx, dy) from a card of startCardWidth: follows
     * the mouse direction that moved more (vertical moves are converted with the card aspect), so diagonal drags
     * feel natural. Not clamped: place() does that.
     */
    public static int resizedCardWidth(int startCardWidth, int dx, int dy, float cardCoef) {
        int fromDy = (int) Math.round(dy / cardCoef);
        return startCardWidth + (Math.abs(fromDy) > Math.abs(dx) ? fromDy : dx);
    }
}
