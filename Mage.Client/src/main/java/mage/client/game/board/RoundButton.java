package mage.client.game.board;

import javax.swing.JButton;
import javax.swing.UIManager;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Round corner button (log, card detail, gear) with an optional count badge. Never takes keyboard focus.
 */
public class RoundButton extends JButton {

    private static final int SIZE = 44;
    private int badge;

    public RoundButton(String text, String tooltip) {
        super(text);
        setToolTipText(tooltip);
        setFocusable(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setPreferredSize(new Dimension(SIZE, SIZE));
    }

    public void setBadge(int count) {
        this.badge = Math.max(0, count);
        repaint();
    }

    public int getBadge() {
        return badge;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color face = UIManager.getColor(getModel().isRollover() ? "Button.hoverBackground" : "Button.background");
            Color ring = UIManager.getColor("Component.focusColor");
            Color text = UIManager.getColor("Label.foreground");
            int d = Math.min(getWidth(), getHeight()) - 4;
            g2.setColor(face == null ? Color.DARK_GRAY : face);
            g2.fillOval(2, 2, d, d);
            g2.setStroke(new BasicStroke(2f));
            g2.setColor(ring == null ? Color.BLUE : ring);
            g2.drawOval(2, 2, d, d);
            g2.setColor(text == null ? Color.WHITE : text);
            g2.setFont(getFont().deriveFont(Font.BOLD, 16f));
            FontMetrics fm = g2.getFontMetrics();
            String s = getText();
            g2.drawString(s, (getWidth() - fm.stringWidth(s)) / 2, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
            if (badge > 0) {
                String b = badge > 99 ? "99+" : Integer.toString(badge);
                g2.setFont(getFont().deriveFont(Font.BOLD, 10f));
                fm = g2.getFontMetrics();
                int bw = Math.max(16, fm.stringWidth(b) + 6);
                g2.setColor(ring == null ? Color.BLUE : ring);
                g2.fillRoundRect(getWidth() - bw, 0, bw, 16, 16, 16);
                g2.setColor(Color.WHITE);
                g2.drawString(b, getWidth() - bw + (bw - fm.stringWidth(b)) / 2, 12);
            }
        } finally {
            g2.dispose();
        }
    }
}
