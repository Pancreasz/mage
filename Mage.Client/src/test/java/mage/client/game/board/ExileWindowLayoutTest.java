package mage.client.game.board;

import org.junit.Assert;
import org.junit.Test;

import java.awt.Rectangle;

public class ExileWindowLayoutTest {

    @Test
    public void test_DefaultFitsItsRowsNearTheTop() {
        Rectangle r = ExileWindowLayout.defaultBounds(1920, 1000, 700, 400);
        Assert.assertEquals(700, r.width);
        Assert.assertEquals(400, r.height);
        Assert.assertEquals("centered", (1920 - 700) / 2, r.x);
        Assert.assertEquals(ExileWindowLayout.TOP_MARGIN, r.y);
    }

    @Test
    public void test_DefaultIsCappedToShareOfDesktop() {
        Rectangle r = ExileWindowLayout.defaultBounds(1920, 1000, 5000, 5000);
        Assert.assertEquals(Math.round(1920 * ExileWindowLayout.MAX_WIDTH_SHARE), r.width);
        Assert.assertEquals(Math.round(1000 * ExileWindowLayout.MAX_HEIGHT_SHARE), r.height);
    }

    @Test
    public void test_DefaultHasMinimumSize() {
        Rectangle r = ExileWindowLayout.defaultBounds(1920, 1000, 10, 10);
        Assert.assertEquals(ExileWindowLayout.MIN_WIDTH, r.width);
        Assert.assertEquals(ExileWindowLayout.MIN_HEIGHT, r.height);
    }

    @Test
    public void test_SavedSpotIsKept() {
        Rectangle saved = new Rectangle(300, 200, 800, 450);
        Assert.assertEquals(saved, ExileWindowLayout.keepOnDesktop(saved, 1920, 1000));
    }

    @Test
    public void test_SavedSpotStaysReachableOnSmallerDesktop() {
        Rectangle r = ExileWindowLayout.keepOnDesktop(new Rectangle(1800, 950, 800, 450), 1280, 700);
        Assert.assertTrue("left part reachable " + r, r.x <= 1280 - ExileWindowLayout.MIN_VISIBLE);
        Assert.assertTrue("title bar reachable " + r, r.y <= 700 - ExileWindowLayout.MIN_VISIBLE && r.y >= 0);

        r = ExileWindowLayout.keepOnDesktop(new Rectangle(-2000, -50, 800, 450), 1280, 700);
        Assert.assertTrue("right part reachable " + r, r.x + r.width >= ExileWindowLayout.MIN_VISIBLE);
        Assert.assertEquals("title bar never above the desktop", 0, r.y);

        r = ExileWindowLayout.keepOnDesktop(new Rectangle(0, 0, 3000, 2000), 1280, 700);
        Assert.assertEquals(1280, r.width);
        Assert.assertEquals(700, r.height);
    }
}
