package mage.client.themes;

import org.junit.Assert;
import org.junit.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

public class BackgroundDimmerTest {

    // the real theme values (no PreferencesDialog needed)
    private static final Color OVERLAY = ThemeType.DEFAULT.getBackgroundOverlayColor();
    private static final float ALPHA = ThemeType.DEFAULT.getBackgroundOverlayAlpha();

    private static BufferedImage whiteImage(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, width, height);
        g.dispose();
        return image;
    }

    private static void assertChannel(String channelName, int actual, int overlayChannel) {
        double expected = 255 * (1 - ALPHA) + overlayChannel * ALPHA;
        Assert.assertEquals(channelName + " channel", expected, actual, 2.0);
    }

    @Test
    public void test_NullStaysNull() {
        Assert.assertNull(BackgroundDimmer.dim(null, OVERLAY, ALPHA));
    }

    @Test
    public void test_SizeIsKept() {
        BufferedImage result = BackgroundDimmer.dim(whiteImage(40, 30), OVERLAY, ALPHA);
        Assert.assertEquals(40, result.getWidth());
        Assert.assertEquals(30, result.getHeight());
    }

    @Test
    public void test_WhiteBecomesDimmedSlate() {
        BufferedImage result = BackgroundDimmer.dim(whiteImage(10, 10), OVERLAY, ALPHA);
        Color pixel = new Color(result.getRGB(5, 5));
        // about (79, 81, 85) for #14171c at 0.75
        assertChannel("red", pixel.getRed(), OVERLAY.getRed());
        assertChannel("green", pixel.getGreen(), OVERLAY.getGreen());
        assertChannel("blue", pixel.getBlue(), OVERLAY.getBlue());
    }

    @Test
    public void test_SourceIsNotModified() {
        BufferedImage source = whiteImage(10, 10);
        BackgroundDimmer.dim(source, OVERLAY, ALPHA);
        Assert.assertEquals(Color.WHITE.getRGB(), source.getRGB(5, 5));
    }
}
