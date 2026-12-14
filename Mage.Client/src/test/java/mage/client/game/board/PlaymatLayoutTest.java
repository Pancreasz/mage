package mage.client.game.board;

import org.junit.Assert;
import org.junit.Test;

import java.awt.Dimension;
import java.awt.Rectangle;
import java.util.List;

public class PlaymatLayoutTest {

    private static final int[][] LANDSCAPE = {{1200, 400}, {800, 300}, {300, 200}, {1586, 279}, {538, 400}};
    private static final int[][] PORTRAIT = {{380, 700}, {250, 500}, {422, 800}};

    private static void assertInsideAndDisjoint(String tag, int w, int h, PlaymatLayout.Result r) {
        Rectangle bounds = new Rectangle(0, 0, w, h);
        List<Rectangle> all = r.all();
        Assert.assertEquals(tag + " rect count", 8, all.size());
        for (int i = 0; i < all.size(); i++) {
            Rectangle a = all.get(i);
            Assert.assertTrue(tag + " rect " + i + " " + a + " has negative size", a.width >= 0 && a.height >= 0);
            Assert.assertTrue(tag + " rect " + i + " " + a + " outside " + bounds, bounds.contains(a));
            for (int j = i + 1; j < all.size(); j++) {
                Assert.assertFalse(tag + " rects " + i + "/" + j + " overlap: " + a + " " + all.get(j), a.intersects(all.get(j)));
            }
        }
        Assert.assertTrue(tag + " zones " + r.zones + " outside", bounds.contains(r.zones));
        Assert.assertFalse(tag + " zones overlap battlefield", r.zones.intersects(r.battlefield));
        for (Rectangle zone : r.zoneCells()) {
            Assert.assertTrue(tag + " zone cell " + zone + " not inside zone area " + r.zones, r.zones.contains(zone));
        }
    }

    @Test
    public void test_LandscapeInsideNoOverlapBattlefieldMajority() {
        for (int[] s : LANDSCAPE) {
            int w = s[0];
            int h = s[1];
            String tag = w + "x" + h;
            PlaymatLayout.Result r = PlaymatLayout.compute(w, h);
            Assert.assertFalse(tag + " must be landscape", r.portrait);
            assertInsideAndDisjoint(tag, w, h, r);
            Assert.assertTrue(tag + " battlefield width " + r.battlefield.width + " < 55%", r.battlefield.width >= 0.55 * w);
            Assert.assertTrue(tag + " battlefield height", r.battlefield.height >= h - 2 * PlaymatLayout.PAD);
        }
    }

    @Test
    public void test_LandscapeColumnWidth() {
        Assert.assertEquals(150, PlaymatLayout.compute(1200, 400).zones.width);
        Assert.assertEquals(144, PlaymatLayout.compute(800, 300).zones.width); // 18%
        Assert.assertEquals(90, PlaymatLayout.compute(450, 300).zones.width); // 81 -> 90
        Assert.assertEquals(90, PlaymatLayout.compute(300, 200).zones.width); // narrow: 90 max, share 30%
        Assert.assertEquals(75, PlaymatLayout.compute(250, 200).zones.width); // narrow: 30% of 250
        for (int[] s : LANDSCAPE) {
            int cw = PlaymatLayout.compute(s[0], s[1]).zones.width;
            if (s[0] >= 400) {
                Assert.assertTrue(s[0] + " column " + cw, cw >= 90 && cw <= 150);
            } else {
                Assert.assertTrue(s[0] + " column " + cw, cw <= 90 && cw <= 0.30 * s[0] + 0.5);
            }
        }
    }

    @Test
    public void test_LandscapeColumnOnTheRightInOrder() {
        for (int[] s : LANDSCAPE) {
            PlaymatLayout.Result r = PlaymatLayout.compute(s[0], s[1]);
            String tag = s[0] + "x" + s[1];
            Assert.assertTrue(tag + " column right of battlefield", r.zones.x >= r.battlefield.x + r.battlefield.width);
            Rectangle[] order = {r.nameStrip, r.life, r.status, r.commandZone, r.exile, r.library, r.graveyard};
            for (int i = 0; i < order.length; i++) {
                Assert.assertEquals(tag + " cell " + i + " fills the column width", r.zones.width, order[i].width);
                Assert.assertEquals(tag + " cell " + i + " x", r.zones.x, order[i].x);
                if (i > 0) {
                    Assert.assertTrue(tag + " cell " + i + " below cell " + (i - 1), order[i].y >= order[i - 1].y + order[i - 1].height);
                }
            }
            // piles share the rest of the column height
            Rectangle[] piles = r.piles();
            for (Rectangle p : piles) {
                Assert.assertTrue(tag + " pile height " + p.height, Math.abs(p.height - piles[0].height) <= 1);
                Assert.assertTrue(tag + " pile too small " + p, p.height >= 20);
            }
            Assert.assertEquals(tag + " graveyard ends at the column bottom",
                    r.zones.y + r.zones.height, r.graveyard.y + r.graveyard.height);
        }
    }

    @Test
    public void test_PortraitStripAlongTheBottom() {
        for (int[] s : PORTRAIT) {
            int w = s[0];
            int h = s[1];
            String tag = w + "x" + h;
            PlaymatLayout.Result r = PlaymatLayout.compute(w, h);
            Assert.assertTrue(tag + " must be portrait", r.portrait);
            assertInsideAndDisjoint(tag, w, h, r);
            Assert.assertTrue(tag + " battlefield height " + r.battlefield.height + " < 55%", r.battlefield.height >= 0.55 * h);
            Assert.assertTrue(tag + " battlefield width", r.battlefield.width >= w - 2 * PlaymatLayout.PAD);
            long seatArea = (long) w * h;
            Assert.assertTrue(tag + " battlefield must get the majority of the area",
                    (long) r.battlefield.width * r.battlefield.height > seatArea / 2);
            Assert.assertTrue(tag + " strip height " + r.zones.height, r.zones.height >= 70 && r.zones.height <= 110);
            Assert.assertTrue(tag + " strip below battlefield", r.zones.y >= r.battlefield.y + r.battlefield.height);
            Assert.assertEquals(tag + " strip spans the seat width", r.battlefield.width, r.zones.width);
            // left to right: player block (name, life, status stacked), then the piles
            Rectangle[] row = {r.nameStrip, r.commandZone, r.exile, r.library, r.graveyard};
            for (int i = 1; i < row.length; i++) {
                Assert.assertTrue(tag + " cell " + i + " right of cell " + (i - 1), row[i].x >= row[i - 1].x + row[i - 1].width);
            }
            Assert.assertTrue(tag + " life below name", r.life.y >= r.nameStrip.y + r.nameStrip.height);
            Assert.assertTrue(tag + " status below life", r.status.y >= r.life.y + r.life.height);
            for (Rectangle p : r.piles()) {
                Assert.assertEquals(tag + " pile fills strip height", r.zones.height, p.height);
                Assert.assertTrue(tag + " pile too narrow " + p, p.width >= 30);
            }
        }
    }

    @Test
    public void test_PortraitStripHeightClamp() {
        Assert.assertEquals(98, PlaymatLayout.compute(380, 700).zones.height); // 14%
        Assert.assertEquals(70, PlaymatLayout.compute(250, 400).zones.height); // 56 -> 70
        Assert.assertEquals(110, PlaymatLayout.compute(500, 1000).zones.height); // 140 -> 110
    }

    @Test
    public void test_DegenerateSizesDoNotCrash() {
        int[][] sizes = {{0, 0}, {1, 1}, {50, 30}, {30, 50}, {120, 80}, {100, 100}};
        for (int[] s : sizes) {
            PlaymatLayout.Result r = PlaymatLayout.compute(s[0], s[1]);
            for (Rectangle a : r.all()) {
                Assert.assertTrue(s[0] + "x" + s[1] + " negative " + a, a.width >= 0 && a.height >= 0);
            }
        }
    }

    @Test
    public void test_ScaleOneIsDefault() {
        Assert.assertEquals(PlaymatLayout.compute(1200, 400).all(), PlaymatLayout.compute(1200, 400, 1.0f).all());
        // a bigger GUI scale gets a wider column, never wider than the seat allows
        PlaymatLayout.Result big = PlaymatLayout.compute(1200, 400, 1.5f);
        Assert.assertTrue(big.zones.width > 150);
        assertInsideAndDisjoint("scaled", 1200, 400, big);
    }

    // --- pile cell slots: content (icon + count) and the zone label ---

    private static final Dimension ICON = new Dimension(21, 21);
    private static final Dimension COUNT = new Dimension(20, 16);

    private static void assertSlotsInside(String tag, Rectangle cell, PlaymatLayout.PileSlots slots) {
        Assert.assertTrue(tag + " content " + slots.content + " outside " + cell, cell.contains(slots.content));
        Assert.assertTrue(tag + " icon " + slots.icon + " outside " + cell, cell.contains(slots.icon));
        Assert.assertTrue(tag + " count " + slots.count + " outside " + cell, cell.contains(slots.count));
        Assert.assertFalse(tag + " icon/count overlap", slots.icon.intersects(slots.count));
        if (slots.label != null) {
            Assert.assertTrue(tag + " label " + slots.label + " outside " + cell, cell.contains(slots.label));
            Assert.assertFalse(tag + " label overlaps content", slots.label.intersects(slots.content));
        }
    }

    @Test
    public void test_PileSlotsLabelBesideInWideCell() {
        Rectangle cell = new Rectangle(1000, 100, 150, 39);
        PlaymatLayout.PileSlots slots = PlaymatLayout.pileSlots(cell, ICON, COUNT, new Dimension(60, 13));
        assertSlotsInside("wide", cell, slots);
        Assert.assertNotNull("label fits beside the content", slots.label);
        Assert.assertFalse(slots.stacked);
        Assert.assertTrue("content is left-aligned", slots.content.x - cell.x <= PlaymatLayout.CELL_PAD + 1);
        Assert.assertTrue("label is right of the content", slots.label.x >= slots.content.x + slots.content.width);
    }

    @Test
    public void test_PileSlotsLabelHiddenInSmallCell() {
        Rectangle cell = new Rectangle(0, 0, 90, 26);
        PlaymatLayout.PileSlots slots = PlaymatLayout.pileSlots(cell, ICON, COUNT, new Dimension(75, 13));
        assertSlotsInside("small", cell, slots);
        Assert.assertNull("label must hide when the cell is too small", slots.label);
    }

    @Test
    public void test_PileSlotsLabelAboveInTallCell() {
        Rectangle cell = new Rectangle(0, 0, 90, 70);
        PlaymatLayout.PileSlots slots = PlaymatLayout.pileSlots(cell, ICON, COUNT, new Dimension(75, 13));
        assertSlotsInside("tall", cell, slots);
        Assert.assertNotNull(slots.label);
        Assert.assertTrue("label above content", slots.label.y + slots.label.height <= slots.content.y);
    }

    @Test
    public void test_PileSlotsStackedInNarrowCell() {
        Rectangle cell = new Rectangle(0, 0, 38, 70);
        PlaymatLayout.PileSlots slots = PlaymatLayout.pileSlots(cell, ICON, COUNT, new Dimension(55, 13));
        assertSlotsInside("narrow", cell, slots);
        Assert.assertTrue("narrow cells stack the count under the icon", slots.stacked);
        Assert.assertTrue(slots.count.y >= slots.icon.y + slots.icon.height);
        Assert.assertNull("label wider than the cell must hide", slots.label);
    }

    @Test
    public void test_SeatHighlightKeepsOldPlayerPanelPrecedence() {
        // old PlayerPanelExt borders: chosen target (green) > possible target (yellow) > active turn (green) > left (red)
        Assert.assertEquals(PlaymatPanel.Highlight.NONE, PlaymatPanel.highlightFor(false, false, false, false));
        Assert.assertEquals(PlaymatPanel.Highlight.ACTIVE, PlaymatPanel.highlightFor(true, false, false, false));
        Assert.assertEquals(PlaymatPanel.Highlight.LEFT, PlaymatPanel.highlightFor(false, true, false, false));
        Assert.assertEquals(PlaymatPanel.Highlight.TARGETABLE, PlaymatPanel.highlightFor(true, false, true, false));
        Assert.assertEquals(PlaymatPanel.Highlight.CHOSEN, PlaymatPanel.highlightFor(true, true, true, true));
        Assert.assertNull(PlaymatPanel.highlightColor(PlaymatPanel.Highlight.NONE));
        Assert.assertNotNull(PlaymatPanel.highlightColor(PlaymatPanel.Highlight.ACTIVE));
    }

    @Test
    public void test_LabelSizeCoversPaintedWidthWithSlack() {
        PlaymatPanel panel = new PlaymatPanel();
        java.awt.FontMetrics fm = panel.getFontMetrics(panel.getLabelFont());
        for (String text : PlaymatPanel.PILE_LABELS) {
            Dimension size = panel.labelSize(text);
            // painted at x + 1 with the component metrics; 2 px slack on top
            Assert.assertTrue(text + " " + size.width + " vs " + fm.stringWidth(text), size.width >= 1 + fm.stringWidth(text) + 2 - 1);
        }
    }

    @Test
    public void test_PileSlotsForEveryLayoutCell() {
        int[][] sizes = {{1200, 400}, {800, 300}, {300, 200}, {380, 700}, {250, 500}};
        for (int[] s : sizes) {
            PlaymatLayout.Result r = PlaymatLayout.compute(s[0], s[1]);
            for (Rectangle p : r.piles()) {
                assertSlotsInside(s[0] + "x" + s[1], p, PlaymatLayout.pileSlots(p, ICON, COUNT, new Dimension(75, 13)));
            }
        }
    }
}
