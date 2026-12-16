package mage.client.game.board;

import javax.swing.JComponent;
import javax.swing.UIManager;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.font.FontRenderContext;
import java.util.Arrays;

/**
 * Paints a seat's playmat behind the seat's components: a rounded translucent mat, dashed outlines around the
 * battlefield area and the pile cells, small muted zone labels (hidden when their cell is too small) and the
 * seat highlight (active turn, possible / chosen target, player left) on the mat's outline.
 * <p>
 * It never takes mouse events or focus; the seat's real components sit on top of it.
 */
public class PlaymatPanel extends JComponent {

    public enum Highlight {
        NONE, ACTIVE, TARGETABLE, CHOSEN, LEFT
    }

    public static final String BATTLEFIELD_LABEL = "Battlefield";
    /** Pile labels in {@link PlaymatLayout.Result#piles()} order. */
    public static final String[] PILE_LABELS = {"Command Zone", "Exile", "Library", "Graveyard"};
    /** Shorter labels, tried when the full label doesn't fit its cell. */
    public static final String[] PILE_SHORT_LABELS = {"Command", "Exile", "Library", "Graveyard"};

    static final float MAT_ALPHA = 0.70f;
    private static final int MAT_ARC = 16;
    private static final int CELL_ARC = 8;
    private static final int LABEL_MARGIN = 6;
    private static final int LABEL_SLACK = 2;
    private static final float LEFT_OVERLAY_ALPHA = 0.62f;

    // same meaning as the old player panel borders (green = active turn or chosen target, yellow = possible target,
    // red = player left), toned for the dark theme
    private static final Color HIGHLIGHT_ACTIVE = new Color(76, 187, 94);
    private static final Color HIGHLIGHT_CHOSEN = new Color(76, 187, 94);
    private static final Color HIGHLIGHT_TARGETABLE = new Color(240, 196, 64);
    private static final Color HIGHLIGHT_LEFT = new Color(214, 78, 78);
    // priority ring: the player the game waits on, a pulsing glow inside the mat edge (blue: distinct from the
    // highlight colors above, and shown together with them)
    static final Color PRIORITY_RING_COLOR = new Color(80, 170, 255);
    static final int PRIORITY_RING_SPREAD = 9;

    private static final Color FALLBACK_PANEL = new Color(0x22, 0x26, 0x2c);
    private static final Color FALLBACK_BORDER = new Color(0x36, 0x3c, 0x46);
    private static final Color FALLBACK_MUTED = new Color(0x8b, 0x93, 0xa1);
    private static final Color FALLBACK_TEXT = new Color(0xe6, 0xe9, 0xee);

    private PlaymatLayout.Result layout;
    private Rectangle[] pileLabels = new Rectangle[0];
    private String[] pileLabelTexts = new String[0];
    private Highlight highlight = Highlight.NONE;
    private boolean priority;

    public PlaymatPanel() {
        setOpaque(false);
        setFocusable(false);
    }

    /**
     * Seat highlight with the old player panel's precedence: chosen target, then possible target, then active
     * turn, then player left.
     */
    public static Highlight highlightFor(boolean activeTurn, boolean left, boolean targetable, boolean chosen) {
        if (chosen) {
            return Highlight.CHOSEN;
        }
        if (targetable) {
            return Highlight.TARGETABLE;
        }
        if (activeTurn) {
            return Highlight.ACTIVE;
        }
        if (left) {
            return Highlight.LEFT;
        }
        return Highlight.NONE;
    }

    public static Color highlightColor(Highlight highlight) {
        switch (highlight) {
            case ACTIVE:
                return HIGHLIGHT_ACTIVE;
            case CHOSEN:
                return HIGHLIGHT_CHOSEN;
            case TARGETABLE:
                return HIGHLIGHT_TARGETABLE;
            case LEFT:
                return HIGHLIGHT_LEFT;
            default:
                return null;
        }
    }

    /**
     * @param layout         seat geometry in this component's coordinates
     * @param pileLabels     label rectangle per pile ({@link PlaymatLayout.Result#piles()} order), null = hidden
     * @param pileLabelTexts label text per pile (same order)
     */
    public void setPlaymat(PlaymatLayout.Result layout, Rectangle[] pileLabels, String[] pileLabelTexts) {
        Rectangle[] labels = pileLabels == null ? new Rectangle[0] : pileLabels.clone();
        String[] texts = pileLabelTexts == null ? new String[0] : pileLabelTexts.clone();
        if (sameLayout(this.layout, layout) && Arrays.equals(this.pileLabels, labels) && Arrays.equals(this.pileLabelTexts, texts)) {
            return; // layout passes without a geometry change don't repaint the whole seat
        }
        this.layout = layout;
        this.pileLabels = labels;
        this.pileLabelTexts = texts;
        repaint();
    }

    private static boolean sameLayout(PlaymatLayout.Result a, PlaymatLayout.Result b) {
        if (a == null || b == null) {
            return a == b;
        }
        return a.portrait == b.portrait && a.zones.equals(b.zones) && a.all().equals(b.all());
    }

    public PlaymatLayout.Result getPlaymat() {
        return layout;
    }

    public Rectangle[] getPileLabels() {
        return pileLabels.clone();
    }

    public void setHighlight(Highlight highlight) {
        Highlight h = highlight == null ? Highlight.NONE : highlight;
        if (h != this.highlight) {
            this.highlight = h;
            repaint();
        }
    }

    public Highlight getHighlight() {
        return highlight;
    }

    /**
     * Priority ring on/off: on while this seat's player has priority
     */
    public void setPriority(boolean priority) {
        if (priority != this.priority) {
            this.priority = priority;
            if (!priority) {
                GlowPulse.unregister(this);
            }
            repaint();
        }
    }

    public boolean isPriority() {
        return priority;
    }

    /**
     * Repaints only the ring's strips along the mat edges: the seat's cards over the mat center are not repainted
     * on every pulse frame
     */
    private void repaintPriorityRing() {
        Rectangle mat = matBounds(getWidth(), getHeight());
        int s = PRIORITY_RING_SPREAD + MAT_ARC / 2 + 2; // inner glow + rounded corners + stroke
        repaint(0, 0, getWidth(), mat.y + s);
        repaint(0, mat.y + mat.height - s, getWidth(), getHeight() - (mat.y + mat.height - s));
        repaint(0, 0, mat.x + s, getHeight());
        repaint(mat.x + mat.width - s, 0, getWidth() - (mat.x + mat.width - s), getHeight());
    }

    public Font getLabelFont() {
        Font base = UIManager.getFont("Label.font");
        if (base == null) {
            base = getFont() != null ? getFont() : new Font(Font.SANS_SERIF, Font.PLAIN, 12);
        }
        return base.deriveFont(Font.PLAIN, Math.max(9f, base.getSize2D() - 1.5f));
    }

    /**
     * Size of a zone label as painted (same font and antialiased text rendering as paintComponent), plus 2 px slack
     * on top of the 1 px text inset.
     */
    public Dimension labelSize(String text) {
        Font font = getLabelFont();
        FontRenderContext frc = new FontRenderContext(null, true, false);
        int width = (int) Math.ceil(font.getStringBounds(text, frc).getWidth());
        FontMetrics fm = getFontMetrics(font);
        return new Dimension(width + 1 + LABEL_SLACK, fm.getAscent() + fm.getDescent());
    }

    /** The mat's rounded rectangle inside a component of the given size. */
    public static Rectangle matBounds(int width, int height) {
        return new Rectangle(1, 1, Math.max(0, width - 3), Math.max(0, height - 3));
    }

    @Override
    public boolean contains(int x, int y) {
        // paint only: never the target of mouse events or tooltips
        return false;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            Rectangle mat = matBounds(getWidth(), getHeight());
            if (mat.width <= 0 || mat.height <= 0) {
                return;
            }
            Color panel = color("Panel.background", FALLBACK_PANEL);
            Color border = color("Component.borderColor", FALLBACK_BORDER);
            Color muted = color("Label.disabledForeground", FALLBACK_MUTED);

            // mat
            g2.setColor(withAlpha(panel, MAT_ALPHA));
            g2.fillRoundRect(mat.x, mat.y, mat.width, mat.height, MAT_ARC, MAT_ARC);

            if (layout != null) {
                // player block (name, life, status): slightly raised
                Rectangle block = layout.nameStrip.union(layout.life).union(layout.status);
                if (!block.isEmpty()) {
                    g2.setColor(withAlpha(border, 0.45f));
                    g2.fillRoundRect(block.x, block.y, block.width, block.height, CELL_ARC, CELL_ARC);
                }

                // dashed zone outlines
                Stroke dashed = new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, new float[]{5f, 4f}, 0f);
                g2.setStroke(dashed);
                g2.setColor(brighter(border));
                outline(g2, layout.battlefield);
                for (Rectangle pile : layout.piles()) {
                    outline(g2, pile);
                }

                // labels
                g2.setFont(getLabelFont());
                g2.setColor(muted);
                FontMetrics fm = g2.getFontMetrics();
                for (int i = 0; i < pileLabels.length && i < pileLabelTexts.length; i++) {
                    Rectangle r = pileLabels[i];
                    // never past the cell: skip a label whose painted width doesn't fit its slot
                    if (r != null && pileLabelTexts[i] != null && 1 + fm.stringWidth(pileLabelTexts[i]) <= r.width) {
                        g2.drawString(pileLabelTexts[i], r.x + 1, r.y + fm.getAscent());
                    }
                }
                Rectangle bf = layout.battlefield;
                int textW = fm.stringWidth(BATTLEFIELD_LABEL);
                int textH = fm.getAscent() + fm.getDescent();
                if (bf.width >= textW + 2 * LABEL_MARGIN && bf.height >= textH + 2 * LABEL_MARGIN) {
                    // top-right: cards are laid out from the left, so this corner stays free the longest
                    g2.drawString(BATTLEFIELD_LABEL, bf.x + bf.width - LABEL_MARGIN - textW, bf.y + LABEL_MARGIN / 2 + fm.getAscent());
                }
            }

            // priority ring: inside the mat edge, under the outline
            if (priority) {
                GlowPulse.register(this, this::repaintPriorityRing);
                GlowPulse.paintGlow(g2, mat, MAT_ARC, PRIORITY_RING_COLOR, PRIORITY_RING_SPREAD, false, GlowPulse.level());
            } else {
                GlowPulse.unregister(this);
            }

            // mat outline: seat highlight (active turn, targets, left) or a quiet border
            Color hl = highlightColor(highlight);
            if (hl != null) {
                g2.setStroke(new BasicStroke(2.5f));
                g2.setColor(hl);
            } else {
                g2.setStroke(new BasicStroke(1f));
                g2.setColor(border);
            }
            g2.drawRoundRect(mat.x, mat.y, mat.width, mat.height, MAT_ARC, MAT_ARC);
        } finally {
            g2.dispose();
        }
    }

    /**
     * Greys out a seat whose player left: a translucent cover over the whole seat and a "left" caption.
     * Called by the seat after its children are painted.
     */
    public static void paintLeftOverlay(Graphics g, int width, int height) {
        Rectangle mat = matBounds(width, height);
        if (mat.width <= 0 || mat.height <= 0) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(withAlpha(color("Panel.background", FALLBACK_PANEL), LEFT_OVERLAY_ALPHA));
            g2.fillRoundRect(mat.x, mat.y, mat.width, mat.height, MAT_ARC, MAT_ARC);

            Font base = UIManager.getFont("Label.font");
            if (base == null) {
                base = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
            }
            float size = Math.max(12f, Math.min(40f, Math.min(mat.width, mat.height) / 6f));
            g2.setFont(base.deriveFont(Font.BOLD, size));
            FontMetrics fm = g2.getFontMetrics();
            String text = "left";
            int x = mat.x + (mat.width - fm.stringWidth(text)) / 2;
            int y = mat.y + (mat.height - fm.getHeight()) / 2 + fm.getAscent();
            g2.setColor(withAlpha(color("Label.foreground", FALLBACK_TEXT), 0.85f));
            g2.drawString(text, x, y);
        } finally {
            g2.dispose();
        }
    }

    private static void outline(Graphics2D g2, Rectangle r) {
        if (r != null && r.width > 2 && r.height > 2) {
            g2.drawRoundRect(r.x, r.y, r.width - 1, r.height - 1, CELL_ARC, CELL_ARC);
        }
    }

    private static Color color(String key, Color fallback) {
        Color c = UIManager.getColor(key);
        return c != null ? c : fallback;
    }

    private static Color withAlpha(Color c, float alpha) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(255 * alpha));
    }

    private static Color brighter(Color c) {
        // the plain border color is barely visible on the translucent mat; lift it a little
        int r = Math.min(255, c.getRed() + 28);
        int g = Math.min(255, c.getGreen() + 28);
        int b = Math.min(255, c.getBlue() + 28);
        return new Color(r, g, b);
    }
}
