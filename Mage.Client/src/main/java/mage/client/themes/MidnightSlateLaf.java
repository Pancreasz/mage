package mage.client.themes;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;

/**
 * XMage "Midnight Slate" look and feel: FlatLaf Dark with XMage's slate palette.
 * <p>
 * Colors are not set in code: FlatLaf automatically loads MidnightSlateLaf.properties
 * (same package, same name) on top of FlatDarkLaf.properties.
 */
public class MidnightSlateLaf extends FlatDarkLaf {

    public static final String NAME = "Midnight Slate";

    static final String UI_SCALE_PROPERTY = "flatlaf.uiScale";

    /**
     * Installs this look and feel.
     *
     * @return true on success, false if FlatLaf could not be applied (the error is logged by FlatLaf)
     */
    public static boolean setup() {
        // FlatLaf derives its UI scale from the Windows system font (e.g. 125% -> font 15 instead of 12),
        // which makes every fixed-width XMage dialog clip its text. Keep stock (Nimbus) sizing unless
        // the user explicitly asked for a scale, e.g. with -Dflatlaf.uiScale=1.25
        if (System.getProperty(UI_SCALE_PROPERTY) == null) {
            System.setProperty(UI_SCALE_PROPERTY, "1");
        }
        return FlatLaf.setup(new MidnightSlateLaf());
    }

    @Override
    public String getName() {
        return NAME;
    }
}
