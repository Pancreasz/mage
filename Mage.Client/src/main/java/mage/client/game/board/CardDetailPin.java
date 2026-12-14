package mage.client.game.board;

import java.util.UUID;

/**
 * Middle-click state of the card detail overlay (no Swing state): which card the detail is pinned to.
 * <ul>
 * <li>detail closed: open it, pinned to the clicked card;</li>
 * <li>detail open and pinned to the clicked card: close it;</li>
 * <li>detail open on another card (or opened by the "i" button, not pinned): switch to the clicked card.</li>
 * </ul>
 * While pinned, hovering other cards must not change the detail. Closing the detail any other way (Esc, the "i"
 * button) must call {@link #clear()}.
 */
public final class CardDetailPin {

    public enum Action {
        /** nothing to do (no card) */
        NONE,
        /** show the detail, pinned to the card */
        OPEN,
        /** detail already shown: show the card instead, pinned */
        SWITCH,
        /** hide the detail, unpinned */
        CLOSE
    }

    private UUID pinnedCardId;

    public Action onMiddleClick(UUID cardId, boolean detailVisible) {
        if (cardId == null) {
            return Action.NONE;
        }
        if (!detailVisible) {
            pinnedCardId = cardId;
            return Action.OPEN;
        }
        if (cardId.equals(pinnedCardId)) {
            pinnedCardId = null;
            return Action.CLOSE;
        }
        pinnedCardId = cardId;
        return Action.SWITCH;
    }

    public void clear() {
        pinnedCardId = null;
    }

    public boolean isPinned() {
        return pinnedCardId != null;
    }

    public UUID getPinnedCardId() {
        return pinnedCardId;
    }
}
