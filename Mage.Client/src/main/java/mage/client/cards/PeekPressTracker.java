package mage.client.cards;

import javax.swing.SwingUtilities;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;

/**
 * Peek fan (see {@link Cards#enablePeekFan}): remembers the card under a left-button press, so a drag keeps its x and
 * the raised card stays raised until the release. A release can get lost (Alt-Tab, focus loss, a modal dialog opened
 * mid-press): any later mouse event without a pressed button, or the window losing focus, forgets the press, so the
 * hover state can't get stuck.
 *
 * @param <T> card type (MageCard in the client)
 */
final class PeekPressTracker<T> {

    private static final int ANY_BUTTON_DOWN = InputEvent.BUTTON1_DOWN_MASK | InputEvent.BUTTON2_DOWN_MASK
            | InputEvent.BUTTON3_DOWN_MASK;

    private T pressed;

    /**
     * Mouse press on a card: only the left button starts a press (a drag to reorder is left-button only too).
     */
    void onPressed(T card, MouseEvent e) {
        if (SwingUtilities.isLeftMouseButton(e)) {
            pressed = card;
        }
    }

    /**
     * Mouse release on the pressed card (or any card): the press is over.
     */
    void onReleased() {
        pressed = null;
    }

    /**
     * Any other mouse event (enter, exit, move): no button down means the release was lost, so forget the press.
     */
    void onMouseEvent(MouseEvent e) {
        if (!isAnyButtonDown(e)) {
            pressed = null;
        }
    }

    void clear() {
        pressed = null;
    }

    T get() {
        return pressed;
    }

    static boolean isAnyButtonDown(MouseEvent e) {
        return (e.getModifiersEx() & ANY_BUTTON_DOWN) != 0;
    }
}
