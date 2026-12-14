package mage.client.game.board;

import org.junit.Assert;
import org.junit.Test;

import javax.swing.JButton;
import javax.swing.plaf.UIResource;
import java.util.ArrayList;
import java.util.List;

public class PhasePickerPanelTest {

    @Test
    public void test_ActiveButtonGetsAccentAndOthersAreReset() {
        PhasePickerPanel picker = new PhasePickerPanel(a -> {
        });
        picker.setActive(PhasePickerAction.SKIP_STACK);
        Assert.assertEquals(PhasePickerAction.SKIP_STACK, picker.getActive());
        JButton on = picker.getButton(PhasePickerAction.SKIP_STACK);
        Assert.assertEquals(PhasePickerPanel.accentColor(), on.getBackground());
        Assert.assertFalse("plain color, not UIResource (FlatLaf ignores UIResource colors)", on.getBackground() instanceof UIResource);
        Assert.assertEquals(PhasePickerPanel.ACTIVE_FOREGROUND, on.getForeground());
        for (PhasePickerAction a : PhasePickerAction.values()) {
            if (a != PhasePickerAction.SKIP_STACK) {
                assertLafColors(a, picker.getButton(a));
            }
        }

        // switching the active skip moves the highlight
        picker.setActive(PhasePickerAction.TO_NEXT_TURN);
        Assert.assertEquals(PhasePickerAction.TO_NEXT_TURN, picker.getActive());
        assertLafColors(PhasePickerAction.SKIP_STACK, on);
        Assert.assertEquals(PhasePickerPanel.accentColor(), picker.getButton(PhasePickerAction.TO_NEXT_TURN).getBackground());

        // none active
        picker.setActive(null);
        Assert.assertNull(picker.getActive());
        for (PhasePickerAction a : PhasePickerAction.values()) {
            assertLafColors(a, picker.getButton(a));
        }
    }

    private static void assertLafColors(PhasePickerAction a, JButton b) {
        // same colors a fresh button gets from the look and feel (UIResource = the LAF still owns them)
        JButton fresh = new JButton();
        Assert.assertEquals(a + " background", fresh.getBackground(), b.getBackground());
        Assert.assertEquals(a + " foreground", fresh.getForeground(), b.getForeground());
        Assert.assertTrue(a + " background is UIResource", b.getBackground() instanceof UIResource);
        Assert.assertTrue(a + " foreground is UIResource", b.getForeground() instanceof UIResource);
    }

    @Test
    public void test_ButtonsCallBackAndAreNotFocusable() {
        List<PhasePickerAction> picked = new ArrayList<>();
        PhasePickerPanel picker = new PhasePickerPanel(picked::add);
        Assert.assertFalse(picker.isFocusable());
        for (PhasePickerAction a : PhasePickerAction.values()) {
            JButton b = picker.getButton(a);
            Assert.assertFalse(a + " focusable", b.isFocusable());
            b.doClick(0);
        }
        Assert.assertEquals(java.util.Arrays.asList(PhasePickerAction.values()), picked);
    }
}
