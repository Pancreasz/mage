package mage.client.cards;

import org.junit.Assert;
import org.junit.Test;

import javax.swing.JPanel;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;

public class PeekPressTrackerTest {

    private static final JPanel SOURCE = new JPanel();

    private static MouseEvent event(int id, int modifiersEx, int button) {
        return new MouseEvent(SOURCE, id, System.currentTimeMillis(), modifiersEx, 5, 5, 1, false, button);
    }

    private static MouseEvent leftPress() {
        return event(MouseEvent.MOUSE_PRESSED, InputEvent.BUTTON1_DOWN_MASK, MouseEvent.BUTTON1);
    }

    @Test
    public void test_LeftPressIsRecordedRightPressIsNot() {
        PeekPressTracker<String> press = new PeekPressTracker<>();
        press.onPressed("right", event(MouseEvent.MOUSE_PRESSED, InputEvent.BUTTON3_DOWN_MASK, MouseEvent.BUTTON3));
        Assert.assertNull(press.get());
        press.onPressed("middle", event(MouseEvent.MOUSE_PRESSED, InputEvent.BUTTON2_DOWN_MASK, MouseEvent.BUTTON2));
        Assert.assertNull(press.get());
        press.onPressed("left", leftPress());
        Assert.assertEquals("left", press.get());
        press.onReleased();
        Assert.assertNull(press.get());
    }

    @Test
    public void test_DragKeepsThePress() {
        PeekPressTracker<String> press = new PeekPressTracker<>();
        press.onPressed("card", leftPress());
        // leaving / entering cards while the left button is still down (a drag): the press stays
        press.onMouseEvent(event(MouseEvent.MOUSE_EXITED, InputEvent.BUTTON1_DOWN_MASK, MouseEvent.NOBUTTON));
        press.onMouseEvent(event(MouseEvent.MOUSE_ENTERED, InputEvent.BUTTON1_DOWN_MASK, MouseEvent.NOBUTTON));
        Assert.assertEquals("card", press.get());
    }

    @Test
    public void test_LostReleaseIsForgottenOnTheNextButtonlessEvent() {
        // Alt-Tab / modal dialog mid-press: the release never reaches the card
        for (int id : new int[]{MouseEvent.MOUSE_ENTERED, MouseEvent.MOUSE_EXITED, MouseEvent.MOUSE_MOVED}) {
            PeekPressTracker<String> press = new PeekPressTracker<>();
            press.onPressed("card", leftPress());
            press.onMouseEvent(event(id, 0, MouseEvent.NOBUTTON));
            Assert.assertNull("event " + id, press.get());
        }
    }

    @Test
    public void test_ClearForgetsThePress() {
        // the raised-card check timer clears it when the window is no longer active
        PeekPressTracker<String> press = new PeekPressTracker<>();
        press.onPressed("card", leftPress());
        press.clear();
        Assert.assertNull(press.get());
    }

    @Test
    public void test_AnyButtonDown() {
        Assert.assertFalse(PeekPressTracker.isAnyButtonDown(event(MouseEvent.MOUSE_MOVED, 0, MouseEvent.NOBUTTON)));
        Assert.assertFalse(PeekPressTracker.isAnyButtonDown(event(MouseEvent.MOUSE_MOVED, InputEvent.SHIFT_DOWN_MASK, MouseEvent.NOBUTTON)));
        Assert.assertTrue(PeekPressTracker.isAnyButtonDown(event(MouseEvent.MOUSE_DRAGGED, InputEvent.BUTTON1_DOWN_MASK, MouseEvent.NOBUTTON)));
        Assert.assertTrue(PeekPressTracker.isAnyButtonDown(event(MouseEvent.MOUSE_DRAGGED, InputEvent.BUTTON3_DOWN_MASK, MouseEvent.NOBUTTON)));
    }
}
