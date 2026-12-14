package mage.client.game.board;

import mage.constants.PhaseStep;
import org.junit.Assert;
import org.junit.Test;

import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.font.FontRenderContext;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Collections;

public class PhaseBadgeTest {

    private static final FontRenderContext FRC = new FontRenderContext(null, true, true);
    // Segoe UI is the FlatLaf font on Windows (falls back to Dialog where missing); Dialog/SansSerif are the Java defaults
    private static final Font[] BASE_FONTS = {
            new Font("Segoe UI", Font.PLAIN, 12),
            new Font(Font.DIALOG, Font.PLAIN, 12),
            new Font(Font.SANS_SERIF, Font.PLAIN, 12)
    };

    @Test
    public void test_EveryStepFitsTheBadge() {
        // GamePanel passes GameView.getStep().toString(), i.e. PhaseStep.toString()
        int available = PhaseBadge.textWidth(PhaseBadge.SIZE);
        for (Font base : BASE_FONTS) {
            for (PhaseStep step : PhaseStep.values()) {
                PhaseBadge.StepText t = PhaseBadge.fitStepText(step.toString(), base, FRC, available);
                String what = step + " in " + base.getFontName();
                Assert.assertTrue(what + " fits", t.fits);
                Assert.assertTrue(what, t.fontSize >= PhaseBadge.STEP_FONT_MIN && t.fontSize <= PhaseBadge.STEP_FONT_MAX);
                Assert.assertTrue(what, t.lines.size() == 1 || t.lines.size() == 2);
                Assert.assertEquals(what + " no text lost", step.toString(), String.join(" ", t.lines));
                Font font = base.deriveFont(Font.BOLD, t.fontSize);
                for (String line : t.lines) {
                    Assert.assertTrue(what + ": '" + line + "' width", PhaseBadge.width(line, font, FRC) <= available);
                }
            }
        }
    }

    @Test
    public void test_ShortStepKeepsFullSizeOnOneLine() {
        PhaseBadge.StepText t = PhaseBadge.fitStepText("Draw", BASE_FONTS[1], FRC, PhaseBadge.textWidth(PhaseBadge.SIZE));
        Assert.assertEquals(PhaseBadge.STEP_FONT_MAX, t.fontSize, 0.0);
        Assert.assertEquals(Collections.singletonList("Draw"), t.lines);
        Assert.assertTrue(t.fits);
    }

    @Test
    public void test_EmptyAndNullStep() {
        Assert.assertTrue(PhaseBadge.fitStepText("", BASE_FONTS[1], FRC, 68).fits);
        Assert.assertEquals(Collections.singletonList(""), PhaseBadge.fitStepText(null, BASE_FONTS[1], FRC, 68).lines);
    }

    @Test
    public void test_WrapsOnlyWhenTheFloorSizeIsTooWide() {
        Font base = BASE_FONTS[1];
        String s = "Precombat Main";
        double oneLineAtFloor = PhaseBadge.width(s, base.deriveFont(Font.BOLD, PhaseBadge.STEP_FONT_MIN), FRC);
        // just enough for one line at the floor: no wrap
        PhaseBadge.StepText oneLine = PhaseBadge.fitStepText(s, base, FRC, oneLineAtFloor);
        Assert.assertEquals(1, oneLine.lines.size());
        Assert.assertEquals(PhaseBadge.STEP_FONT_MIN, oneLine.fontSize, 0.0);
        // a bit less: two lines
        PhaseBadge.StepText wrapped = PhaseBadge.fitStepText(s, base, FRC, oneLineAtFloor - 1);
        Assert.assertEquals(Arrays.asList("Precombat", "Main"), wrapped.lines);
        Assert.assertTrue(wrapped.fits);
    }

    @Test
    public void test_TooLongIsReportedAtTheFloor() {
        PhaseBadge.StepText t = PhaseBadge.fitStepText("Unbreakablelongword", BASE_FONTS[1], FRC, 10);
        Assert.assertFalse(t.fits);
        Assert.assertEquals(PhaseBadge.STEP_FONT_MIN, t.fontSize, 0.0);
        Assert.assertEquals(1, t.lines.size());
    }

    @Test
    public void test_SplitInTwoPicksTheMostEvenSpace() {
        Assert.assertEquals(Arrays.asList("First Combat", "Damage"), PhaseBadge.splitInTwo("First Combat Damage"));
        Assert.assertEquals(Arrays.asList("Declare", "Attackers"), PhaseBadge.splitInTwo("Declare Attackers"));
        Assert.assertEquals(Collections.singletonList("Cleanup"), PhaseBadge.splitInTwo("Cleanup"));
    }

    @Test
    public void test_HoldPriorityStateAndTooltip() {
        PhaseBadge badge = new PhaseBadge();
        badge.update(5, "Precombat Main", "Opponent", false);
        Assert.assertFalse(badge.isHoldPriority());
        Assert.assertEquals("Turn 5 - Precombat Main (Opponent)", badge.getToolTipText());

        badge.setHoldPriority(true);
        Assert.assertTrue(badge.isHoldPriority());
        Assert.assertTrue(badge.getToolTipText(), badge.getToolTipText().startsWith("Turn 5 - Precombat Main (Opponent)"));
        Assert.assertTrue(badge.getToolTipText(), badge.getToolTipText().contains(PhaseBadge.HOLD_PRIORITY_TOOLTIP));

        // a game update keeps the hold marker
        badge.update(6, "Upkeep", "Me", true);
        Assert.assertTrue(badge.getToolTipText(), badge.getToolTipText().startsWith("Turn 6 - Upkeep (Me)"));
        Assert.assertTrue(badge.getToolTipText(), badge.getToolTipText().contains(PhaseBadge.HOLD_PRIORITY_TOOLTIP));

        badge.setHoldPriority(false);
        Assert.assertFalse(badge.isHoldPriority());
        Assert.assertEquals("Turn 6 - Upkeep (Me)", badge.getToolTipText());
    }

    @Test
    public void test_HoldPriorityBeforeFirstUpdate() {
        PhaseBadge badge = new PhaseBadge();
        badge.setHoldPriority(true);
        Assert.assertEquals(PhaseBadge.HOLD_PRIORITY_TOOLTIP, badge.getToolTipText());
        badge.setHoldPriority(false);
        Assert.assertNull(badge.getToolTipText());
    }

    private static BufferedImage render(PhaseBadge badge) {
        badge.setSize(PhaseBadge.SIZE, PhaseBadge.SIZE);
        BufferedImage image = new BufferedImage(PhaseBadge.SIZE, PhaseBadge.SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            badge.paint(g);
        } finally {
            g.dispose();
        }
        return image;
    }

    @Test
    public void test_HoldPriorityMarkerIsDrawn() {
        PhaseBadge badge = new PhaseBadge();
        badge.setFont(new Font(Font.DIALOG, Font.PLAIN, 12));
        badge.update(5, "Draw", "Opponent", false);
        BufferedImage normal = render(badge);
        badge.setHoldPriority(true);
        BufferedImage hold = render(badge);

        // the marker is an accent pill at the top center of the badge, over the ring
        Rectangle pill = PhaseBadge.holdMarkerBounds(PhaseBadge.SIZE);
        Assert.assertTrue(pill.toString(), pill.y >= 0 && pill.x >= 0 && pill.x + pill.width <= PhaseBadge.SIZE);
        Assert.assertTrue("pill above the turn text", pill.y + pill.height < PhaseBadge.SIZE / 2 - 10);
        int accentPixels = 0;
        int changed = 0;
        int accent = PhaseBadge.holdMarkerColor().getRGB();
        for (int x = pill.x; x < pill.x + pill.width; x++) {
            for (int y = pill.y; y < pill.y + pill.height; y++) {
                if (hold.getRGB(x, y) == accent) {
                    accentPixels++;
                }
                if (hold.getRGB(x, y) != normal.getRGB(x, y)) {
                    changed++;
                }
            }
        }
        int area = pill.width * pill.height;
        Assert.assertTrue("accent fill " + accentPixels + "/" + area, accentPixels > area / 3);
        Assert.assertTrue("marker changes the badge " + changed + "/" + area, changed > area / 2);

        // and is gone again when hold ends
        badge.setHoldPriority(false);
        BufferedImage again = render(badge);
        for (int x = 0; x < PhaseBadge.SIZE; x++) {
            for (int y = 0; y < PhaseBadge.SIZE; y++) {
                Assert.assertEquals(normal.getRGB(x, y), again.getRGB(x, y));
            }
        }
    }

    @Test
    public void test_ClickableControlsCursor() {
        PhaseBadge badge = new PhaseBadge();
        Assert.assertFalse(badge.isFocusable());
        Assert.assertTrue(badge.isClickable());
        Assert.assertEquals(Cursor.HAND_CURSOR, badge.getCursor().getType());
        badge.setClickable(false);
        Assert.assertFalse(badge.isClickable());
        Assert.assertEquals(Cursor.DEFAULT_CURSOR, badge.getCursor().getType());
        badge.setClickable(true);
        Assert.assertEquals(Cursor.HAND_CURSOR, badge.getCursor().getType());
    }
}
