package mage.client.game.board;

import org.junit.Assert;
import org.junit.Test;

import java.util.UUID;

public class CardDetailPinTest {

    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();

    @Test
    public void test_ClosedOpensPinned() {
        CardDetailPin pin = new CardDetailPin();
        Assert.assertFalse(pin.isPinned());
        Assert.assertEquals(CardDetailPin.Action.OPEN, pin.onMiddleClick(a, false));
        Assert.assertTrue(pin.isPinned());
        Assert.assertEquals(a, pin.getPinnedCardId());
    }

    @Test
    public void test_SameCardCloses() {
        CardDetailPin pin = new CardDetailPin();
        pin.onMiddleClick(a, false);
        Assert.assertEquals(CardDetailPin.Action.CLOSE, pin.onMiddleClick(a, true));
        Assert.assertFalse(pin.isPinned());
        Assert.assertNull(pin.getPinnedCardId());
    }

    @Test
    public void test_OtherCardSwitches() {
        CardDetailPin pin = new CardDetailPin();
        pin.onMiddleClick(a, false);
        Assert.assertEquals(CardDetailPin.Action.SWITCH, pin.onMiddleClick(b, true));
        Assert.assertEquals(b, pin.getPinnedCardId());
        Assert.assertEquals(CardDetailPin.Action.CLOSE, pin.onMiddleClick(b, true));
    }

    @Test
    public void test_OpenedByInfoButtonGetsPinned() {
        // detail open but not pinned ("i" button): a middle-click pins that card, it does not close
        CardDetailPin pin = new CardDetailPin();
        Assert.assertEquals(CardDetailPin.Action.SWITCH, pin.onMiddleClick(a, true));
        Assert.assertEquals(a, pin.getPinnedCardId());
    }

    @Test
    public void test_ClosedElsewhereReopens() {
        // closed by Esc / "i" without clear(): a stale pin must not turn the next middle-click into a close
        CardDetailPin pin = new CardDetailPin();
        pin.onMiddleClick(a, false);
        Assert.assertEquals(CardDetailPin.Action.OPEN, pin.onMiddleClick(a, false));
        Assert.assertEquals(a, pin.getPinnedCardId());
    }

    @Test
    public void test_ClearUnpins() {
        CardDetailPin pin = new CardDetailPin();
        pin.onMiddleClick(a, false);
        pin.clear();
        Assert.assertFalse(pin.isPinned());
        Assert.assertEquals(CardDetailPin.Action.OPEN, pin.onMiddleClick(a, false));
    }

    @Test
    public void test_NullCardIsIgnored() {
        CardDetailPin pin = new CardDetailPin();
        Assert.assertEquals(CardDetailPin.Action.NONE, pin.onMiddleClick(null, false));
        Assert.assertFalse(pin.isPinned());
    }
}
