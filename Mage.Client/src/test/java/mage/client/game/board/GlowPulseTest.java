package mage.client.game.board;

import org.junit.Assert;
import org.junit.Test;

public class GlowPulseTest {

    private static final float EPS = 0.001f;

    @Test
    public void test_LevelPulsesOncePerPeriod() {
        Assert.assertEquals(0f, GlowPulse.level(0), EPS);
        Assert.assertEquals(1f, GlowPulse.level(GlowPulse.PERIOD_MS / 2), EPS);
        Assert.assertEquals(0.5f, GlowPulse.level(GlowPulse.PERIOD_MS / 4), EPS);
        Assert.assertEquals(GlowPulse.level(123), GlowPulse.level(123 + 5 * GlowPulse.PERIOD_MS), EPS);
    }

    @Test
    public void test_LevelStaysInRange() {
        for (long t = -5000; t < 5000; t += 37) {
            float level = GlowPulse.level(t);
            Assert.assertTrue("level " + level + " at " + t, level >= 0f && level <= 1f);
        }
    }

    @Test
    public void test_LayerAlphaFadesOutwardsAndBrightensAtPeak() {
        int spread = 8;
        for (int layer = 1; layer < spread; layer++) {
            Assert.assertTrue("fades outwards at layer " + layer,
                    GlowPulse.layerAlpha(layer, spread, 1f) > GlowPulse.layerAlpha(layer + 1, spread, 1f));
        }
        Assert.assertTrue("peak brighter", GlowPulse.layerAlpha(1, spread, 1f) > GlowPulse.layerAlpha(1, spread, 0f));
        Assert.assertTrue("never invisible next to the shape", GlowPulse.layerAlpha(1, spread, 0f) > 0);
        Assert.assertTrue("valid alpha", GlowPulse.layerAlpha(1, spread, 1f) <= 255);
    }
}
