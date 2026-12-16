package mage.client.game.board;

import org.junit.Assert;
import org.junit.Test;

public class PhaseStripLayoutTest {

    @Test
    public void test_EnoughRoomKeepsPreferredSize() {
        Assert.assertEquals(36, PhaseStripLayout.buttonSize(36, 3, 12, 1000, 14));
        Assert.assertEquals(36, PhaseStripLayout.buttonSize(36, 3, 12, 12 * 39, 14));
    }

    @Test
    public void test_ShortRoomShrinksToFit() {
        int size = PhaseStripLayout.buttonSize(36, 3, 12, 300, 14);
        Assert.assertEquals(22, size);
        Assert.assertTrue("fits", 12 * (size + 3) <= 300);
    }

    @Test
    public void test_NeverBelowMinimum() {
        Assert.assertEquals(14, PhaseStripLayout.buttonSize(36, 3, 12, 50, 14));
        Assert.assertEquals(14, PhaseStripLayout.buttonSize(36, 3, 12, -100, 14));
    }

    @Test
    public void test_NoButtons() {
        Assert.assertEquals(36, PhaseStripLayout.buttonSize(36, 3, 0, 100, 14));
    }
}
