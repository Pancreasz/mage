package mage.client.game.board;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Shared slow pulse for board glows (playable cards, priority ring). One swing timer repaints every registered
 * component while at least one is registered and showing; it stops on its own when nothing glows.
 * <p>
 * Swing thread only (register/unregister are called from paint code).
 */
public final class GlowPulse {

    public static final long PERIOD_MS = 1600;
    private static final int FRAME_MS = 80; // ~12 frames per second: smooth enough for a slow pulse

    // component -> how to repaint its glow (weak keys: a removed card or seat never stays registered)
    private static final Map<JComponent, Runnable> TARGETS = new WeakHashMap<>();
    private static Timer timer;

    private GlowPulse() {
    }

    /**
     * Pulse level 0..1 at the given time: smooth (cosine) in and out over {@link #PERIOD_MS}
     */
    public static float level(long timeMs) {
        double phase = Math.floorMod(timeMs, PERIOD_MS) / (double) PERIOD_MS;
        return (float) (0.5 - 0.5 * Math.cos(2 * Math.PI * phase));
    }

    public static float level() {
        return level(System.currentTimeMillis());
    }

    /**
     * Keeps the component's glow animated: the timer calls repaint on every frame
     *
     * @param repaint repaints the glow area only (keeps repaints of big panels cheap)
     */
    public static void register(JComponent component, Runnable repaint) {
        if (TARGETS.put(component, repaint) == null && timer == null) {
            timer = new Timer(FRAME_MS, e -> tick());
            timer.start();
        }
    }

    public static void unregister(JComponent component) {
        TARGETS.remove(component);
    }

    private static void tick() {
        for (Map.Entry<JComponent, Runnable> entry : new ArrayList<>(TARGETS.entrySet())) {
            if (entry.getKey().isShowing()) {
                entry.getValue().run();
            } else {
                TARGETS.remove(entry.getKey()); // hidden or closed: registers again on its next paint
            }
        }
        if (TARGETS.isEmpty() && timer != null) {
            timer.stop();
            timer = null;
        }
    }

    /**
     * Alpha of one glow layer: strongest next to the shape, fading outwards, brighter at the pulse peak
     *
     * @param layer  1 = next to the shape .. spread = outermost
     * @param spread number of layers
     * @param level  pulse level 0..1
     */
    public static int layerAlpha(int layer, int spread, float level) {
        float strength = 0.25f + 0.45f * level;
        float falloff = 1f - (layer - 1) / (float) Math.max(1, spread);
        return Math.max(0, Math.min(255, Math.round(255 * strength * falloff * falloff)));
    }

    /**
     * Soft glow around a rounded rectangle, outside it (outward = true) or inside its edge (outward = false)
     */
    public static void paintGlow(Graphics2D g, Rectangle shape, int arc, Color color, int spread, boolean outward, float level) {
        if (shape.width <= 0 || shape.height <= 0 || spread <= 0) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setStroke(new BasicStroke(1.5f));
            for (int i = spread; i >= 1; i--) {
                g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), layerAlpha(i, spread, level)));
                int d = outward ? i : -i;
                int w = shape.width + 2 * d;
                int h = shape.height + 2 * d;
                if (w <= 0 || h <= 0) {
                    continue;
                }
                int a = Math.max(0, arc + 2 * d);
                g2.drawRoundRect(shape.x - d, shape.y - d, w, h, a, a);
            }
        } finally {
            g2.dispose();
        }
    }
}
