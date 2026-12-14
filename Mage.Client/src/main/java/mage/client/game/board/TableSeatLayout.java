package mage.client.game.board;

import java.awt.Insets;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Table seating geometry for the full-screen game board (pure, no Swing state).
 * <p>
 * Seat 0 is the local player (bottom-center). Seats 1..n-1 are opponents in turn order,
 * placed left -> across -> right:
 * 2 = across; 3 = across-left, across-right; 4 = left, across, right;
 * 5 = left, across-left, across-right, right; more than 5 (not a target) = opponents share the top half.
 * Seats never overlap and together cover the whole area inside the reserved insets.
 */
public final class TableSeatLayout {

    /**
     * Width share of each side seat (left/right) for 4 and 5 players.
     */
    static final double SIDE_SEAT_WIDTH_SHARE = 0.22;

    private TableSeatLayout() {
    }

    public static List<Rectangle> compute(int width, int height, int seatCount, Insets reserved) {
        if (seatCount < 1) {
            return Collections.emptyList();
        }
        Insets r = reserved == null ? new Insets(0, 0, 0, 0) : reserved;
        int x0 = r.left;
        int y0 = r.top;
        int w = Math.max(0, width - r.left - r.right);
        int h = Math.max(0, height - r.top - r.bottom);
        int topH = h / 2;
        int bottomH = h - topH;

        List<Rectangle> seats = new ArrayList<>(seatCount);
        if (seatCount == 1) {
            seats.add(new Rectangle(x0, y0, w, h));
            return seats;
        }

        if (seatCount == 4 || seatCount == 5) {
            int side = (int) Math.round(w * SIDE_SEAT_WIDTH_SHARE);
            int centerX = x0 + side;
            int centerW = w - 2 * side;
            seats.add(new Rectangle(centerX, y0 + topH, centerW, bottomH)); // you
            seats.add(new Rectangle(x0, y0, side, h)); // left
            if (seatCount == 4) {
                seats.add(new Rectangle(centerX, y0, centerW, topH)); // across
            } else {
                int half = centerW / 2;
                seats.add(new Rectangle(centerX, y0, half, topH)); // across-left
                seats.add(new Rectangle(centerX + half, y0, centerW - half, topH)); // across-right
            }
            seats.add(new Rectangle(centerX + centerW, y0, side, h)); // right
            return seats;
        }

        // 2, 3 and more than 5: you take the bottom half, opponents share the top half in equal columns
        seats.add(new Rectangle(x0, y0 + topH, w, bottomH));
        int opponents = seatCount - 1;
        int x = x0;
        for (int i = 0; i < opponents; i++) {
            int colW = (i == opponents - 1) ? (x0 + w - x) : w / opponents;
            seats.add(new Rectangle(x, y0, colW, topH));
            x += colW;
        }
        return seats;
    }
}
