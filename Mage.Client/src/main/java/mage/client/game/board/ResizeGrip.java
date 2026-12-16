package mage.client.game.board;

import javax.swing.*;
import java.awt.*;

/**
 * Small bottom-right corner grip (three diagonal lines) for resizable board overlays. Only paints and shows the
 * resize cursor: the owner adds the mouse listeners.
 */
public class ResizeGrip extends JComponent {

    public ResizeGrip() {
        setOpaque(false);
        setFocusable(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.SE_RESIZE_CURSOR));
        setToolTipText("Drag to resize");
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            // dark backing so the lines show on light and dark card art
            g2.setColor(new Color(0, 0, 0, 120));
            g2.fillPolygon(new int[]{w, w, 0}, new int[]{0, h, h}, 3);
            Color line = UIManager.getColor("Label.foreground");
            g2.setColor(line != null ? line : Color.WHITE);
            g2.setStroke(new BasicStroke(Math.max(1f, w / 12f)));
            for (int i = 1; i <= 3; i++) {
                int d = i * w / 4;
                g2.drawLine(w - d, h - 2, w - 2, h - d);
            }
        } finally {
            g2.dispose();
        }
    }
}
