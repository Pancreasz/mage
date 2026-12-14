package mage.client.game.board;

import org.junit.Assert;
import org.junit.Test;

public class HandFanLayoutTest {

    private static void assertInsideAndAscending(int[] xs, int cardWidth, int availableWidth) {
        for (int i = 0; i < xs.length; i++) {
            Assert.assertTrue("x[" + i + "]=" + xs[i] + " >= 0", xs[i] >= 0);
            Assert.assertTrue("x[" + i + "]=" + xs[i] + " card inside " + availableWidth, xs[i] + cardWidth <= availableWidth);
            if (i > 0) {
                Assert.assertTrue("ascending at " + i, xs[i] >= xs[i - 1]);
            }
        }
    }

    private static int maxOverlap(int[] xs, int cardWidth) {
        int max = 0;
        for (int i = 1; i < xs.length; i++) {
            max = Math.max(max, cardWidth - (xs[i] - xs[i - 1]));
        }
        return max;
    }

    @Test
    public void test_NoCards() {
        Assert.assertEquals(0, HandFanLayout.positions(0, 100, 1000, 80).length);
    }

    @Test
    public void test_OneCardCentered() {
        int[] xs = HandFanLayout.positions(1, 100, 1000, 80);
        Assert.assertEquals(1, xs.length);
        Assert.assertEquals(450, xs[0]);
    }

    @Test
    public void test_FittingCardsDoNotOverlapAndAreCentered() {
        int[] xs = HandFanLayout.positions(7, 100, 1000, 80);
        Assert.assertArrayEquals(new int[]{150, 250, 350, 450, 550, 650, 750}, xs);
        Assert.assertEquals(0, maxOverlap(xs, 100));
        // centered: same free space on both sides
        Assert.assertEquals(xs[0], 1000 - (xs[6] + 100));
    }

    @Test
    public void test_ExactFitFillsTheWidth() {
        int[] xs = HandFanLayout.positions(10, 100, 1000, 80);
        Assert.assertEquals(0, xs[0]);
        Assert.assertEquals(900, xs[9]);
        Assert.assertEquals(0, maxOverlap(xs, 100));
    }

    @Test
    public void test_TooManyCardsOverlapInsteadOfOverflowing() {
        // 15 cards of 100 px in 1000 px: the smallest overlap that fits, (1500 - 1000) / 14 = 35.7 px, spread evenly
        // from the left edge to the right edge
        int[] xs = HandFanLayout.positions(15, 100, 1000, 80);
        assertInsideAndAscending(xs, 100, 1000);
        Assert.assertEquals(0, xs[0]);
        Assert.assertEquals(900, xs[14]);
        for (int i = 1; i < xs.length; i++) {
            int step = xs[i] - xs[i - 1];
            Assert.assertTrue("even step " + step, step == 64 || step == 65);
        }
        Assert.assertEquals(36, maxOverlap(xs, 100));
    }

    @Test
    public void test_MaxOverlapIsAdvisory() {
        // the "always inside the width" rule wins: a tighter or looser maxOverlap gives the same row
        int[] reference = HandFanLayout.positions(15, 100, 1000, 80);
        Assert.assertArrayEquals(reference, HandFanLayout.positions(15, 100, 1000, 10));
        Assert.assertArrayEquals(reference, HandFanLayout.positions(15, 100, 1000, 0));
        Assert.assertArrayEquals(reference, HandFanLayout.positions(15, 100, 1000, 100));
        Assert.assertArrayEquals(HandFanLayout.positions(7, 100, 1000, 80), HandFanLayout.positions(7, 100, 1000, 0));
    }

    @Test
    public void test_OverlapGrowsWithTheCardCount() {
        int previous = -1;
        for (int n = 10; n <= 20; n++) {
            int[] xs = HandFanLayout.positions(n, 100, 1000, 95);
            assertInsideAndAscending(xs, 100, 1000);
            int overlap = maxOverlap(xs, 100);
            Assert.assertTrue("n=" + n + " overlap " + overlap + " >= " + previous, overlap >= previous);
            previous = overlap;
        }
        Assert.assertTrue(previous > 0);
    }

    @Test
    public void test_BeyondMaxOverlapStaysInsideAndEven() {
        // 40 cards would need ~77 px overlap, but at most 50 is wanted: the row must still fit (no scrolling),
        // so the cards are spread evenly over the whole width and each keeps a visible strip
        int[] xs = HandFanLayout.positions(40, 100, 1000, 50);
        assertInsideAndAscending(xs, 100, 1000);
        Assert.assertEquals(0, xs[0]);
        Assert.assertEquals(900, xs[39]);
        for (int i = 1; i < xs.length; i++) {
            int step = xs[i] - xs[i - 1];
            Assert.assertTrue("step " + step, step >= 22 && step <= 24);
        }
    }

    @Test
    public void test_MaxOverlapKeptWhenItFits() {
        // needed overlap (25 px) below the max (80 px): exactly what is needed, no more
        int[] xs = HandFanLayout.positions(5, 100, 400, 80);
        assertInsideAndAscending(xs, 100, 400);
        Assert.assertEquals(25, maxOverlap(xs, 100));
        Assert.assertEquals(0, xs[0]);
        Assert.assertEquals(300, xs[4]);
    }

    @Test
    public void test_DegenerateSizes() {
        // available narrower than one card: everything at 0, never negative
        int[] xs = HandFanLayout.positions(3, 100, 60, 80);
        Assert.assertArrayEquals(new int[]{0, 0, 0}, xs);
        xs = HandFanLayout.positions(3, 100, 0, 80);
        Assert.assertArrayEquals(new int[]{0, 0, 0}, xs);
        xs = HandFanLayout.positions(2, 0, 500, 0);
        assertInsideAndAscending(xs, 0, 500);
        Assert.assertEquals(0, HandFanLayout.positions(-1, 100, 1000, 80).length);
    }

    @Test
    public void test_PeekHeights() {
        Assert.assertEquals(0.55, HandFanLayout.PEEK_VISIBLE_SHARE, 1e-9);
        Assert.assertEquals(110, HandFanLayout.peekVisibleHeight(200));
        Assert.assertEquals(90, HandFanLayout.raiseOffset(200));
        for (int h = 0; h < 400; h += 7) {
            Assert.assertEquals(h, HandFanLayout.peekVisibleHeight(h) + HandFanLayout.raiseOffset(h));
        }
    }

    @Test
    public void test_RaisedCardLowersInTheRaiseStripOnly() {
        int raise = HandFanLayout.raiseOffset(200); // 90
        // pointer in the strip above the card's rest top: lower (prompt bar's buttons in front again)
        Assert.assertTrue(HandFanLayout.shouldLowerRaised(0, raise));
        Assert.assertTrue(HandFanLayout.shouldLowerRaised(raise - 1, raise));
        // pointer on the part that is also there at rest: stay raised
        Assert.assertFalse(HandFanLayout.shouldLowerRaised(raise, raise));
        Assert.assertFalse(HandFanLayout.shouldLowerRaised(199, raise));
        Assert.assertFalse("no raise, nothing to lower", HandFanLayout.shouldLowerRaised(0, 0));
        // no loop: any lowering point is above the lowered card (y - raise < 0), and any point on the card at rest
        // is outside the strip once the card is raised again (y + raise >= raise)
        for (int y = -5; y < 200; y++) {
            if (HandFanLayout.shouldLowerRaised(y, raise)) {
                Assert.assertTrue(y - raise < 0);
            }
            if (y >= 0) {
                Assert.assertFalse(HandFanLayout.shouldLowerRaised(y + raise, raise));
            }
        }
    }
}
