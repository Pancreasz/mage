package mage.client.themes;

import mage.client.dialog.PreferencesDialog;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/**
 * Dims background images under a translucent overlay so cards and UI stay readable on top of them.
 * Call it once when an image is loaded, not on every paint.
 */
public final class BackgroundDimmer {

    private BackgroundDimmer() {
    }

    /**
     * Dims with the current theme's overlay color and strength.
     */
    public static BufferedImage dim(BufferedImage source) {
        ThemeType theme = PreferencesDialog.getCurrentTheme();
        return dim(source, theme.getBackgroundOverlayColor(), theme.getBackgroundOverlayAlpha());
    }

    /**
     * @return a new image (same size) with the overlay painted over the source, or null for a null source;
     * the source image is never modified
     */
    public static BufferedImage dim(BufferedImage source, Color overlay, float alpha) {
        if (source == null) {
            return null;
        }
        BufferedImage result = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = result.createGraphics();
        try {
            g.drawImage(source, 0, 0, null);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            g.setColor(overlay);
            g.fillRect(0, 0, result.getWidth(), result.getHeight());
        } finally {
            g.dispose();
        }
        return result;
    }
}
