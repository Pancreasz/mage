package mage.client.game.board;

import org.junit.Assert;
import org.junit.Test;

public class LogUnreadCounterTest {

    @Test
    public void test_CountsWhileClosedAndResetsOnOpen() {
        LogUnreadCounter counter = new LogUnreadCounter();
        Assert.assertEquals(0, counter.getUnread());
        counter.onEntryAdded();
        counter.onEntryAdded();
        Assert.assertEquals(2, counter.getUnread());
        counter.setOpen(true);
        Assert.assertEquals(0, counter.getUnread());
        counter.onEntryAdded();
        Assert.assertEquals("no unread while the log is open", 0, counter.getUnread());
        counter.setOpen(false);
        counter.onEntryAdded();
        Assert.assertEquals(1, counter.getUnread());
    }
}
