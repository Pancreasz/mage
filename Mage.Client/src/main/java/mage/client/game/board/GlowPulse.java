package mage.client.game.board;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Shared slow pulse for the playable card glow, and the glow drawing (also used by the steady priority ring).
 * One swing timer repaints every registered
 * component while at least one is registered and showing; it stops on its own when nothing glows.
 * <p>
 * Swing thread only (register/unregister are called from paint code).
 */
public final class GlowPulse {

    public static final long PERIOD_MS = 1600;
    private static final int FRAME_MS = 100; // 10 frames per second: smooth enough for a slow pulse
    private static final int SPRITE_CACHE_SIZE = 48; // glow images by card size (a few sizes in a game)
    private static final int SPRITE_PAD = 2; // stroke overhang around the outermost glow layer

    // component -> how to repaint its glow (weak keys: a removed card or seat never stays registered)
    private static final Map<JComponent, Runnable> TARGETS = new WeakHashMap<>();
    private static Timer timer;
    // pre-rendered glows (full strength), drawn each frame with the pulse as opacity: no per-frame shape drawing
    private static final Map<String, BufferedImage> SPRITES = new LinkedHashMap<String, BufferedImage>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, BufferedImage> eldest) {
            return size() > SPRITE_CACHE_SIZE;
        }
    };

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
     * Opacity of a pre-rendered glow at the given pulse level: never fully gone, full at the peak
     */
    public static float spriteAlpha(float level) {
        return 0.35f + 0.65f * Math.max(0f, Math.min(1f, level));
    }

    /**
     * Area a glow sprite covers around a shape: repaint this to animate it
     */
    public static Rectangle spriteBounds(Rectangle shape, int spread) {
        int pad = spread + SPRITE_PAD;
        return new Rectangle(shape.x - pad, shape.y - pad, shape.width + 2 * pad, shape.height + 2 * pad);
    }

    /**
     * Outward glow around a rounded rectangle, from a cached image rendered once per size: each frame is one
     * image draw at the pulse's opacity
     */
    public static void paintGlowSprite(Graphics2D g, Rectangle shape, int arc, Color color, int spread, float level) {
        if (shape.width <= 0 || shape.height <= 0 || spread <= 0) {
            return;
        }
        String key = shape.width + "x" + shape.height + "/" + arc + "/" + spread + "/" + color.getRGB();
        BufferedImage sprite = SPRITES.get(key);
        if (sprite == null) {
            int pad = spread + SPRITE_PAD;
            sprite = new BufferedImage(shape.width + 2 * pad, shape.height + 2 * pad, BufferedImage.TYPE_INT_ARGB);
            Graphics2D sg = sprite.createGraphics();
            try {
                paintGlow(sg, new Rectangle(pad, pad, shape.width, shape.height), arc, color, spread, true, 1f);
            } finally {
                sg.dispose();
            }
            SPRITES.put(key, sprite);
        }
        Rectangle at = spriteBounds(shape, spread);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, spriteAlpha(level)));
            g2.drawImage(sprite, at.x, at.y, null);
        } finally {
            g2.dispose();
        }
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
