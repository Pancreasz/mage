package mage.client.game.board;

import org.junit.Assert;
import org.junit.Test;

import java.awt.Insets;
import java.awt.Rectangle;

public class CardDetailLayoutTest {

    private static final float COEF = 445f / 312f; // GUISizeHelper.CARD_WIDTH_TO_HEIGHT_COEF
    private static final Insets BORDER = new Insets(1, 1, 1, 1);
    private static final int MARGIN = 10;
    private static final int LEFT_COLUMN = 50;

    private static void assertCardFits(String tag, Rectangle r) {
        // the big card gets the inner width and inner width * coef height: it must fit inside the overlay
        int innerW = r.width - BORDER.left - BORDER.right;
        int innerH = r.height - BORDER.top - BORDER.bottom;
        Assert.assertTrue(tag + " card height " + innerW * COEF + " > inner " + innerH, Math.ceil(innerW * COEF) <= innerH);
        Assert.assertTrue(tag + " not card shaped " + r, innerH - innerW * COEF < 2);
    }

    @Test
    public void test_FullHdIsHalfTheSeatsHeightAtTheCardAspect() {
        Rectangle board = new Rectangle(0, 0, 1920, 1080);
        int seats = 800;
        Rectangle r = CardDetailLayout.bounds(board, seats, LEFT_COLUMN, MARGIN, BORDER, COEF);

        Assert.assertEquals("x after the left corner column", MARGIN + LEFT_COLUMN, r.x);
        Assert.assertEquals("y", MARGIN, r.y);
        Assert.assertTrue("height " + r.height + " not ~50% of " + seats, r.height <= seats / 2 && r.height >= seats / 2 - 2);
        Assert.assertTrue("width capped", r.width <= Math.round(board.width * 0.30));
        assertCardFits("1920", r);
        // much smaller than the old full-height detail (seats - 2 * margin)
        Assert.assertTrue(r.height < seats - 2 * MARGIN - 300);
    }

    @Test
    public void test_NarrowBoardCapsWidthAt30Percent() {
        Rectangle board = new Rectangle(0, 0, 600, 900);
        int seats = 800; // 50% = 400 high -> ~280 wide, more than 30% of 600
        Rectangle r = CardDetailLayout.bounds(board, seats, LEFT_COLUMN, MARGIN, BORDER, COEF);

        Assert.assertEquals(180, r.width);
        Assert.assertTrue("height " + r.height + " follows the capped width", r.height < seats / 2);
        assertCardFits("narrow", r);
    }

    @Test
    public void test_SmallBoard() {
        Rectangle board = new Rectangle(0, 0, 1024, 600);
        int seats = 360;
        Rectangle r = CardDetailLayout.bounds(board, seats, LEFT_COLUMN, MARGIN, BORDER, COEF);

        Assert.assertTrue("height " + r.height, r.height <= 180 && r.height >= 178);
        Assert.assertTrue(r.width > 0 && r.width <= Math.round(1024 * 0.30));
        assertCardFits("small", r);
    }

    @Test
    public void test_BoardOffsetMovesX() {
        Rectangle board = new Rectangle(40, 0, 1920, 1080);
        Rectangle r = CardDetailLayout.bounds(board, 800, LEFT_COLUMN, MARGIN, BORDER, COEF);
        Assert.assertEquals(40 + MARGIN + LEFT_COLUMN, r.x);
    }

    @Test
    public void test_TinySeatsAreaStaysInsideAndNonNegative() {
        Rectangle board = new Rectangle(0, 0, 800, 100);
        for (int seats = 0; seats <= 30; seats++) {
            Rectangle r = CardDetailLayout.bounds(board, seats, LEFT_COLUMN, MARGIN, BORDER, COEF);
            Assert.assertTrue("seats " + seats + " " + r, r.width >= 0 && r.height >= 0);
            Assert.assertTrue("seats " + seats + " " + r + " below the seats area", r.y + r.height <= Math.max(MARGIN, seats - MARGIN));
        }
    }

    private static final Insets CHROME = new Insets(1 + 20, 1, 1, 1); // border + drag handle on top
    private static final Rectangle AREA = new Rectangle(10, 10, 1900, 780);

    private static void assertPlacedCardFits(String tag, Rectangle r) {
        int innerW = r.width - CHROME.left - CHROME.right;
        int innerH = r.height - CHROME.top - CHROME.bottom;
        Assert.assertTrue(tag + " card height " + innerW * COEF + " > inner " + innerH, Math.ceil(innerW * COEF) <= innerH);
        Assert.assertTrue(tag + " not card shaped " + r, innerH - innerW * COEF < 2);
    }

    @Test
    public void test_PlaceKeepsRequestedSpotAndCardShape() {
        Rectangle r = CardDetailLayout.place(300, 100, 302, AREA, CHROME, COEF, 120);
        Assert.assertEquals(300, r.x);
        Assert.assertEquals(100, r.y);
        Assert.assertEquals(302, r.width);
        assertPlacedCardFits("requested", r);
    }

    @Test
    public void test_PlaceKeepsOverlayInsideTheArea() {
        Rectangle r = CardDetailLayout.place(5000, 5000, 302, AREA, CHROME, COEF, 120);
        Assert.assertTrue("inside " + r, AREA.contains(r));
        Assert.assertEquals("right edge", AREA.x + AREA.width, r.x + r.width);
        Assert.assertEquals("bottom edge", AREA.y + AREA.height, r.y + r.height);

        r = CardDetailLayout.place(-400, -400, 302, AREA, CHROME, COEF, 120);
        Assert.assertEquals(AREA.x, r.x);
        Assert.assertEquals(AREA.y, r.y);
    }

    @Test
    public void test_PlaceClampsCardWidth() {
        Rectangle tiny = CardDetailLayout.place(100, 100, 10, AREA, CHROME, COEF, 120);
        Assert.assertEquals("min card width", 120 + 2, tiny.width);
        assertPlacedCardFits("tiny", tiny);

        Rectangle huge = CardDetailLayout.place(100, 100, 5000, AREA, CHROME, COEF, 120);
        Assert.assertTrue("fits the area height " + huge, huge.height <= AREA.height);
        Assert.assertTrue("inside " + huge, AREA.contains(huge));
        assertPlacedCardFits("huge", huge);
    }

    @Test
    public void test_PlaceInAreaSmallerThanMinimum() {
        Rectangle small = new Rectangle(0, 0, 100, 90);
        Rectangle r = CardDetailLayout.place(0, 0, 400, small, CHROME, COEF, 120);
        Assert.assertTrue("inside " + r, small.contains(r));
        Assert.assertTrue(r.width >= 0 && r.height >= 0);
    }

    @Test
    public void test_ResizeFollowsTheLargerMove() {
        Assert.assertEquals(250, CardDetailLayout.resizedCardWidth(200, 50, 10, COEF));
        Assert.assertEquals(200 + Math.round(143 / COEF), CardDetailLayout.resizedCardWidth(200, 5, 143, COEF));
        Assert.assertEquals(150, CardDetailLayout.resizedCardWidth(200, -50, 0, COEF));
        Assert.assertEquals(200, CardDetailLayout.resizedCardWidth(200, 0, 0, COEF));
    }
}
