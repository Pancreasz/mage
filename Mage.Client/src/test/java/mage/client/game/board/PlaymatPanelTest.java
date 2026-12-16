package mage.client.game.board;

import org.junit.Assert;
import org.junit.Test;

public class PlaymatPanelTest {

    @Test
    public void test_PriorityRingIsSeparateFromHighlight() {
        PlaymatPanel panel = new PlaymatPanel();
        Assert.assertFalse(panel.isPriority());

        panel.setHighlight(PlaymatPanel.Highlight.ACTIVE);
        panel.setPriority(true);
        Assert.assertTrue(panel.isPriority());
        Assert.assertEquals("ring keeps the seat highlight", PlaymatPanel.Highlight.ACTIVE, panel.getHighlight());

        panel.setPriority(false);
        Assert.assertFalse(panel.isPriority());
        Assert.assertEquals(PlaymatPanel.Highlight.ACTIVE, panel.getHighlight());
    }

    @Test
    public void test_RingColorDiffersFromHighlights() {
        for (PlaymatPanel.Highlight h : PlaymatPanel.Highlight.values()) {
            Assert.assertNotEquals(h.name(), PlaymatPanel.highlightColor(h), PlaymatPanel.PRIORITY_RING_COLOR);
        }
    }
}
