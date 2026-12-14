package mage.client.game.board;

import javax.swing.JComponent;
import javax.swing.UIManager;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Round badge on the board's right edge: turn number, current step, whose turn. Clicking it opens the phase picker
 * (the click listener is added by GamePanel); when not clickable (watching, replay) it is a read-only display.
 * While the player holds priority, a "HOLD" pill is drawn on top of the badge (the old "Hold" label's new home).
 */
public class PhaseBadge extends JComponent {

    static final int SIZE = 84;
    static final int TEXT_SIDE_MARGIN = 12; // usable text width = circle diameter - this
    static final float STEP_FONT_MAX = 13f;
    static final float STEP_FONT_MIN = 8f;
    static final float STEP_FONT_DECREMENT = 0.5f;
    static final Color FALLBACK_ACCENT = new Color(0x4c8dff);
    static final String HOLD_PRIORITY_TEXT = "HOLD";
    // same text as GamePanel's old "Hold" label tooltip
    static final String HOLD_PRIORITY_TOOLTIP = "Holding priority after the next spell cast or ability activation";
    static final int HOLD_MARKER_WIDTH = 40;
    static final int HOLD_MARKER_HEIGHT = 15;

    /**
     * Step text fitted into the badge: font size and one or two lines. fits == false only if even two lines at the
     * minimum font size are too wide (then it is drawn at the minimum size anyway).
     */
    static final class StepText {
        final float fontSize;
        final List<String> lines;
        final boolean fits;

        StepText(float fontSize, List<String> lines, boolean fits) {
            this.fontSize = fontSize;
            this.lines = lines;
            this.fits = fits;
        }
    }

    private int turn;
    private String step = "";
    private boolean myTurn;
    private boolean clickable = true;
    private boolean holdPriority;
    private String stepTooltip; // turn/step text from update(), null before the first update

    public PhaseBadge() {
        setPreferredSize(new Dimension(SIZE, SIZE));
        setFocusable(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    public void update(int turn, String step, String activePlayerName, boolean myTurn) {
        this.turn = turn;
        this.step = step == null ? "" : step;
        this.myTurn = myTurn;
        stepTooltip = "Turn " + turn + " - " + this.step + (activePlayerName == null ? "" : " (" + activePlayerName + ")");
        refreshToolTip();
        repaint();
    }

    /**
     * Shows or hides the "HOLD" marker: the player holds priority after the next spell cast or ability activation.
     */
    public void setHoldPriority(boolean holdPriority) {
        this.holdPriority = holdPriority;
        refreshToolTip();
        repaint();
    }

    public boolean isHoldPriority() {
        return holdPriority;
    }

    private void refreshToolTip() {
        if (!holdPriority) {
            setToolTipText(stepTooltip);
        } else if (stepTooltip == null) {
            setToolTipText(HOLD_PRIORITY_TOOLTIP);
        } else {
            setToolTipText(stepTooltip + " - " + HOLD_PRIORITY_TOOLTIP);
        }
    }

    /**
     * Hold marker: a pill centered on the top of the badge, over the ring and above the turn text.
     */
    static Rectangle holdMarkerBounds(int badgeSize) {
        return new Rectangle(Math.max(0, (badgeSize - HOLD_MARKER_WIDTH) / 2), 0, HOLD_MARKER_WIDTH, HOLD_MARKER_HEIGHT);
    }

    static Color holdMarkerColor() {
        Color accent = UIManager.getColor("Component.focusColor");
        return accent != null ? accent : FALLBACK_ACCENT;
    }

    /**
     * Clickable = opens the phase picker (playing). Not clickable = read-only turn/step display (watching, replay).
     */
    public void setClickable(boolean clickable) {
        this.clickable = clickable;
        setCursor(clickable ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
    }

    public boolean isClickable() {
        return clickable;
    }

    /**
     * Usable text width inside a badge of the given size (circle diameter minus side margins).
     */
    static int textWidth(int badgeSize) {
        return Math.max(0, badgeSize - 4 - TEXT_SIDE_MARGIN);
    }

    /**
     * Fits the step text: one line, font stepped down from STEP_FONT_MAX to STEP_FONT_MIN; if it still does not fit,
     * two lines split at the space nearest the middle, again stepping the font down.
     */
    static StepText fitStepText(String step, Font base, FontRenderContext frc, double maxWidth) {
        String text = step == null ? "" : step;
        for (float size = STEP_FONT_MAX; size >= STEP_FONT_MIN; size -= STEP_FONT_DECREMENT) {
            if (width(text, base.deriveFont(Font.BOLD, size), frc) <= maxWidth) {
                return new StepText(size, Collections.singletonList(text), true);
            }
        }
        List<String> lines = splitInTwo(text);
        if (lines.size() == 2) {
            for (float size = STEP_FONT_MAX; size >= STEP_FONT_MIN; size -= STEP_FONT_DECREMENT) {
                Font font = base.deriveFont(Font.BOLD, size);
                if (width(lines.get(0), font, frc) <= maxWidth && width(lines.get(1), font, frc) <= maxWidth) {
                    return new StepText(size, lines, true);
                }
            }
        }
        return new StepText(STEP_FONT_MIN, lines, false);
    }

    static double width(String s, Font font, FontRenderContext frc) {
        return s.isEmpty() ? 0 : font.getStringBounds(s, frc).getWidth();
    }

    /**
     * Splits at the space that gives the most even halves; no space = one line.
     */
    static List<String> splitInTwo(String text) {
        int best = -1;
        int bestLongest = Integer.MAX_VALUE;
        for (int i = text.indexOf(' '); i >= 0; i = text.indexOf(' ', i + 1)) {
            int longest = Math.max(i, text.length() - i - 1);
            if (longest < bestLongest) {
                bestLongest = longest;
                best = i;
            }
        }
        if (best < 0) {
            return Collections.singletonList(text);
        }
        return Arrays.asList(text.substring(0, best).trim(), text.substring(best + 1).trim());
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            Color accent = UIManager.getColor("Component.focusColor");
            Color face = UIManager.getColor("Panel.background");
            Color text = UIManager.getColor("Label.foreground");
            int d = Math.min(getWidth(), getHeight()) - 4;
            g2.setColor(face == null ? Color.DARK_GRAY : face);
            g2.fillOval(2, 2, d, d);
            g2.setStroke(new BasicStroke(myTurn ? 4f : 2f));
            g2.setColor(myTurn && accent != null ? accent : (text == null ? Color.LIGHT_GRAY : text));
            g2.drawOval(2, 2, d, d);

            g2.setColor(text == null ? Color.WHITE : text);
            Font base = getFont() != null ? getFont() : g2.getFont();
            int center = 2 + d / 2;
            StepText fitted = fitStepText(step, base, g2.getFontRenderContext(), Math.max(0, d - TEXT_SIDE_MARGIN));
            Font stepFont = base.deriveFont(Font.BOLD, fitted.fontSize);
            if (fitted.lines.size() == 1) {
                drawCentered(g2, base.deriveFont(Font.PLAIN, 11f), "Turn " + turn, center - 6);
                drawCentered(g2, stepFont, fitted.lines.get(0), center + 12);
            } else {
                int lineHeight = Math.round(fitted.fontSize + 2);
                drawCentered(g2, base.deriveFont(Font.PLAIN, 11f), "Turn " + turn, center - 10);
                drawCentered(g2, stepFont, fitted.lines.get(0), center + 4);
                drawCentered(g2, stepFont, fitted.lines.get(1), center + 4 + lineHeight);
            }

            if (holdPriority) {
                Rectangle pill = holdMarkerBounds(Math.min(getWidth(), getHeight()));
                g2.setColor(holdMarkerColor());
                g2.fillRoundRect(pill.x, pill.y, pill.width, pill.height, pill.height, pill.height);
                g2.setColor(Color.WHITE);
                g2.setFont(base.deriveFont(Font.BOLD, 9f));
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(HOLD_PRIORITY_TEXT, pill.x + (pill.width - fm.stringWidth(HOLD_PRIORITY_TEXT)) / 2,
                        pill.y + (pill.height + fm.getAscent() - fm.getDescent()) / 2);
            }
        } finally {
            g2.dispose();
        }
    }

    private void drawCentered(Graphics2D g2, Font font, String s, int baselineY) {
        g2.setFont(font);
        FontMetrics fm = g2.getFontMetrics();
        int x = (getWidth() - fm.stringWidth(s)) / 2;
        g2.drawString(s, Math.max(2, x), baselineY);
    }
}
