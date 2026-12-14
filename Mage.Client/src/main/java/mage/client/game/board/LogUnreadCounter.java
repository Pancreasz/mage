package mage.client.game.board;

/**
 * Unread game-log entries shown as a badge on the log button.
 */
public class LogUnreadCounter {

    private int unread;
    private boolean open;

    public void onEntryAdded() {
        if (!open) {
            unread++;
        }
    }

    public void setOpen(boolean open) {
        this.open = open;
        if (open) {
            unread = 0;
        }
    }

    public boolean isOpen() {
        return open;
    }

    public int getUnread() {
        return unread;
    }
}
