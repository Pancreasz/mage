package mage.client.themes;

import org.junit.Assert;
import org.junit.Test;

import java.awt.Color;

public class ThemeTypeTest {

    @Test
    public void test_OnlyMidnightSlateExists() {
        Assert.assertEquals(1, ThemeType.values().length);
        Assert.assertEquals("Midnight Slate", ThemeType.DEFAULT.getName());
    }

    @Test
    public void test_OldSavedThemeNamesFallBackToDefault() {
        // users upgrading from stock XMage may have any of the removed themes saved in preferences
        Assert.assertSame(ThemeType.DEFAULT, ThemeType.valueByName("Coffee"));
        Assert.assertSame(ThemeType.DEFAULT, ThemeType.valueByName("Grey"));
        Assert.assertSame(ThemeType.DEFAULT, ThemeType.valueByName("Default"));
        Assert.assertSame(ThemeType.DEFAULT, ThemeType.valueByName("nonsense"));
        Assert.assertSame(ThemeType.DEFAULT, ThemeType.valueByName(null));
    }

    @Test
    public void test_BackgroundOverlaySettings() {
        Assert.assertEquals(new Color(0x14171c), ThemeType.DEFAULT.getBackgroundOverlayColor());
        Assert.assertEquals(0.75f, ThemeType.DEFAULT.getBackgroundOverlayAlpha(), 0.0001f);
    }
}
