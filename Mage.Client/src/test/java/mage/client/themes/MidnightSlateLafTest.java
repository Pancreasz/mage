package mage.client.themes;

import org.junit.Assert;
import org.junit.Test;

import javax.swing.LookAndFeel;
import javax.swing.UIDefaults;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import java.awt.Color;

/**
 * Checks that the Midnight Slate palette file is found and applied on top of FlatLaf Dark.
 */
public class MidnightSlateLafTest {

    @Test
    public void test_Name() {
        Assert.assertEquals("Midnight Slate", new MidnightSlateLaf().getName());
    }

    @Test
    public void test_PaletteFileIsLoaded() {
        UIDefaults defaults = new MidnightSlateLaf().getDefaults();
        // FlatDarkLaf's own background is #3c3f41, so this only passes if MidnightSlateLaf.properties was loaded
        Assert.assertEquals(new Color(0x1b1e23), defaults.getColor("Panel.background"));
        // must be our accent, not the Windows system accent color
        Assert.assertEquals(new Color(0x4c8dff), defaults.getColor("Component.focusColor"));
    }

    /**
     * FlatLaf's automatic UI scale (125% on this machine) grows the font from 12 to 15 compared to stock Nimbus
     * and clips text in fixed-width dialogs. setup() must pin the scale to 1 unless the user chose one.
     * (The resulting font size depends on the OS and on FlatLaf's one-time static scale init, so the mechanism
     * is asserted, not the size.)
     */
    @Test
    public void test_SetupPinsUiScaleUnlessUserSetIt() {
        String key = MidnightSlateLaf.UI_SCALE_PROPERTY;
        String old = System.getProperty(key);
        // setup() installs a global look and feel, don't leak it into other tests
        LookAndFeel previousLaf = UIManager.getLookAndFeel();
        try {
            System.clearProperty(key);
            Assert.assertTrue(MidnightSlateLaf.setup());
            Assert.assertEquals("1", System.getProperty(key));

            System.setProperty(key, "1.5");
            Assert.assertTrue(MidnightSlateLaf.setup());
            Assert.assertEquals("1.5", System.getProperty(key));
        } finally {
            if (old == null) {
                System.clearProperty(key);
            } else {
                System.setProperty(key, old);
            }
            if (previousLaf != null) {
                try {
                    UIManager.setLookAndFeel(previousLaf);
                } catch (UnsupportedLookAndFeelException e) {
                    Assert.fail("can't restore previous look and feel: " + e);
                }
            }
        }
    }
}
