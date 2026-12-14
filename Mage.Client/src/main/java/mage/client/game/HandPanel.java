package mage.client.game;

import java.awt.*;
import java.util.UUID;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import mage.client.cards.BigCard;
import mage.client.util.GUISizeHelper;
import mage.constants.Zone;
import mage.view.CardsView;

/**
 * Game hand dock: peek-style fan (see {@link mage.client.cards.Cards#enablePeekFan}). Cards overlap in one centered
 * row instead of scrolling; only their top part is visible at rest and the hovered card rises fully. The dock needs
 * {@link #getPeekHeight} px: {@link #getPeekHeadroom} of transparent room for a raised card, then the
 * {@link #getPeekVisibleHeight} px reserved on the board, then the hidden rest of the cards (may be clipped).
 * <p>
 * No scroll pane: a scroll pane listens to the mouse wheel, which would make the transparent headroom catch the mouse
 * over the prompt bar and the board below it. The dock's own components have no mouse listeners, so only the cards
 * take the mouse.
 */
public class HandPanel extends JPanel {

    public HandPanel() {
        initComponents();
        changeGUISize();
    }

    public void initComponents() {
        hand = new mage.client.cards.Cards(true, null);
        hand.setCardDimension(GUISizeHelper.handCardDimension);
        hand.enablePeekFan();

        setOpaque(false);
        setLayout(new BorderLayout());
        add(hand, BorderLayout.CENTER);

        hand.setBackgroundColor(new Color(0, 0, 0, 0));
        hand.setVisibleIfEmpty(false);
        hand.setBorder(EMPTY_BORDER);
        hand.setZone(Zone.HAND);
    }

    public void cleanUp() {
        hand.cleanUp();
    }

    public void changeGUISize() {
        setGUISize();
    }

    private void setGUISize() {
        hand.setCardDimension(GUISizeHelper.handCardDimension);
        hand.changeGUISize();
    }

    public void loadCards(CardsView cards, BigCard bigCard, UUID gameId) {
        hand.loadCards(cards, bigCard, gameId, false);
    }

    /**
     * Called with true while a hovered card is raised (it then overlaps the prompt bar), false when none is.
     */
    public void setRaisedListener(Consumer<Boolean> listener) {
        hand.setRaisedListener(listener);
    }

    /**
     * Height to reserve at the bottom of the board: the visible card tops. All three sizes follow the GUI size
     * preference (hand card size), also before {@link #changeGUISize} has resized the cards.
     */
    public int getPeekVisibleHeight() {
        return mage.client.cards.Cards.getPeekVisibleHeight(GUISizeHelper.handCardDimension.height);
    }

    /**
     * Transparent room above the visible part, where a hovered card rises.
     */
    public int getPeekHeadroom() {
        return mage.client.cards.Cards.getPeekHeadroom(GUISizeHelper.handCardDimension.height);
    }

    /**
     * Full dock height (headroom + visible part + hidden rest of the cards).
     */
    public int getPeekHeight() {
        return mage.client.cards.Cards.getPeekHeight(GUISizeHelper.handCardDimension.height);
    }

    private static final Border EMPTY_BORDER = new EmptyBorder(0, 0, 0, 0);
    private mage.client.cards.Cards hand;

}
