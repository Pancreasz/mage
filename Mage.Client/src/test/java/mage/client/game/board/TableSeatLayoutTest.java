package mage.client.game.board;

import org.junit.Assert;
import org.junit.Test;

import java.awt.Insets;
import java.awt.Rectangle;
import java.util.List;

public class TableSeatLayoutTest {

    private static final int[][] SIZES = {{1920, 1080}, {1280, 720}, {1024, 768}};
    private static final Insets RESERVED = new Insets(0, 0, 250, 0); // hand + prompt area

    private static Rectangle area(int w, int h, Insets r) {
        return new Rectangle(r.left, r.top, w - r.left - r.right, h - r.top - r.bottom);
    }

    @Test
    public void test_SeatCountMatches() {
        for (int n = 1; n <= 7; n++) {
            Assert.assertEquals(n, TableSeatLayout.compute(1920, 1080, n, RESERVED).size());
        }
        Assert.assertTrue(TableSeatLayout.compute(1920, 1080, 0, RESERVED).isEmpty());
    }

    @Test
    public void test_SeatsInsideAreaNoOverlapAndFullCoverage() {
        for (int[] size : SIZES) {
            Rectangle area = area(size[0], size[1], RESERVED);
            for (int n = 1; n <= 7; n++) {
                List<Rectangle> seats = TableSeatLayout.compute(size[0], size[1], n, RESERVED);
                long covered = 0;
                for (int i = 0; i < seats.size(); i++) {
                    Rectangle s = seats.get(i);
                    Assert.assertTrue("n=" + n + " seat " + i + " " + s + " outside " + area, area.contains(s));
                    covered += (long) s.width * s.height;
                    for (int j = i + 1; j < seats.size(); j++) {
                        Assert.assertFalse("n=" + n + " seats " + i + "/" + j + " overlap", s.intersects(seats.get(j)));
                    }
                }
                Assert.assertEquals("n=" + n + " seats must cover the whole area", (long) area.width * area.height, covered);
            }
        }
    }

    @Test
    public void test_LocalPlayerIsBottomCenter() {
        for (int[] size : SIZES) {
            Rectangle area = area(size[0], size[1], RESERVED);
            for (int n = 2; n <= 7; n++) {
                Rectangle me = TableSeatLayout.compute(size[0], size[1], n, RESERVED).get(0);
                Assert.assertEquals("n=" + n + " bottom edge", area.y + area.height, me.y + me.height);
                Assert.assertEquals("n=" + n + " centered", area.getCenterX(), me.getCenterX(), 1.0);
            }
        }
    }

    @Test
    public void test_OpponentsInTurnOrderLeftToRight() {
        for (int n = 3; n <= 7; n++) {
            List<Rectangle> seats = TableSeatLayout.compute(1920, 1080, n, RESERVED);
            for (int i = 2; i < n; i++) {
                Assert.assertTrue("n=" + n + " seat " + i + " must be right of seat " + (i - 1),
                        seats.get(i).x > seats.get(i - 1).x);
            }
        }
    }

    @Test
    public void test_FourAndFivePlayersUseSideSeats() {
        Rectangle area = area(1920, 1080, RESERVED);
        for (int n = 4; n <= 5; n++) {
            List<Rectangle> seats = TableSeatLayout.compute(1920, 1080, n, RESERVED);
            Rectangle left = seats.get(1);
            Rectangle right = seats.get(n - 1);
            Assert.assertEquals(area.x, left.x);
            Assert.assertEquals(area.height, left.height);
            Assert.assertEquals(area.x + area.width, right.x + right.width);
            Assert.assertEquals(area.height, right.height);
        }
    }

    @Test
    public void test_NullReservedMeansWholeArea() {
        Rectangle me = TableSeatLayout.compute(1000, 800, 2, null).get(0);
        Assert.assertEquals(800, me.y + me.height);
        Assert.assertEquals(1000, me.width);
    }
}
