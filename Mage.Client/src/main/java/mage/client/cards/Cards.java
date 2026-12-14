 package mage.client.cards;

 import mage.abilities.icon.CardIconRenderSettings;
 import mage.cards.MageCard;
 import mage.cards.MageCardLocation;
 import mage.cards.MageCardSpace;
 import mage.client.dialog.PreferencesDialog;
 import mage.client.game.board.HandFanLayout;
 import mage.client.plugins.adapters.MageActionCallback;
 import mage.client.plugins.impl.Plugins;
 import mage.client.util.ClientDefaultSettings;
 import mage.client.util.GUISizeHelper;
 import mage.constants.Zone;
 import mage.util.DebugUtil;
 import mage.view.CardView;
 import mage.view.CardsView;
 import mage.view.PermanentView;
 import mage.view.StackAbilityView;
 import org.apache.log4j.Logger;

 import javax.swing.*;
 import javax.swing.border.Border;
 import javax.swing.border.EmptyBorder;
 import java.awt.*;
 import java.awt.event.ComponentAdapter;
 import java.awt.event.ComponentEvent;
 import java.awt.event.MouseAdapter;
 import java.awt.event.MouseEvent;
 import java.util.*;
 import java.util.function.Consumer;

 /**
  * GUI: panel for stack and hand zones, component for lookAt and reveal windows (CardInfoWindowDialog)
  *
  * @author BetaSteward_at_googlemail.com, JayDi85
  */
 public class Cards extends javax.swing.JPanel {

     private static final Logger logger = Logger.getLogger(Cards.class);
     private static final Border EMPTY_BORDER = new EmptyBorder(0, 0, 0, 0);

     private final Map<UUID, MageCard> cards = new LinkedHashMap<>();
     private boolean dontDisplayTapped = false;
     private Zone zone;
     private int lastLoadedCardsCount = 0;
     private final JScrollPane parentScrollPane;

     /**
      * Defines whether component should be visible whenever there is no objects
      * within. True by default.
      */
     private boolean isVisibleIfEmpty = true;

     private Dimension cardDimension;

     /**
      * Peek-style fan, opt-in for the game's hand dock only (see {@link #enablePeekFan}): the cards overlap in one
      * centered row (no scrolling), only their top part is visible at rest and the hovered card rises fully above its
      * neighbours. Other screens (stack, dialogs) keep the plain row.
      */
     private boolean peekFan = false;
     private MageCard raisedCard = null; // peek fan: hovered card, drawn raised and in front
     // peek fan: card under a left-button press (a drag moves it, the fan keeps its x); forgets lost releases
     private final PeekPressTracker<MageCard> press = new PeekPressTracker<>();
     private java.util.List<MageCard> fanOrder = new ArrayList<>(); // peek fan: last order, breaks x ties after resets
     private Consumer<Boolean> raisedListener = null;
     private javax.swing.Timer raisedCheck = null; // peek fan: lowers the raised card if the mouse left it unnoticed
     // peek fan: comfortable visible width of a covered card, passed as HandFanLayout's advisory maxOverlap
     private static final int PEEK_MIN_VISIBLE_STRIP = 16;
     private static final int PEEK_RAISED_CHECK_MS = 150;

     /**
      * Creates new form Cards
      */
     public Cards() {
         this(false, null);
     }

     /**
      *
      * @param skipAddingScrollPane use parent scrolls instead own
      * @param parentScrollPane
      */
     public Cards(boolean skipAddingScrollPane, JScrollPane parentScrollPane) {
         initComponents(skipAddingScrollPane);
         setOpaque(false);
         setBackgroundColor(new Color(0, 0, 0, 100));

         // scrollpane can be own or from parent
         this.parentScrollPane = parentScrollPane;
         if (!skipAddingScrollPane) {
             jScrollPane1.setOpaque(false);
             jScrollPane1.getViewport().setOpaque(false);
             jScrollPane1.setBorder(EMPTY_BORDER);
         }

         if (Plugins.instance.isCardPluginLoaded()) {
             cardArea.setLayout(null);
         }
         cardArea.setBorder(EMPTY_BORDER);

         if (DebugUtil.GUI_GAME_DRAW_HAND_AND_STACK_BORDER) {
             setBorder(BorderFactory.createLineBorder(Color.green));
             cardArea.setBorder(BorderFactory.createLineBorder(Color.yellow));
         }

         setGUISize();
     }

     public void cleanUp() {
         if (raisedCheck != null) {
             raisedCheck.stop();
         }
     }

     public void changeGUISize() {
         setGUISize();
         for (MageCard mageCard : cards.values()) {
             mageCard.setCardBounds(0, 0, getCardDimension().width, getCardDimension().height);
             mageCard.updateArtImage();
             mageCard.doLayout();
         }
         layoutCards();
         sizeCards(getCardDimension());
     }

     private void setGUISize() {
         if (jScrollPane1 != null) {
             jScrollPane1.getVerticalScrollBar().setPreferredSize(new Dimension(GUISizeHelper.scrollBarSize, 0));
             jScrollPane1.getHorizontalScrollBar().setPreferredSize(new Dimension(0, GUISizeHelper.scrollBarSize));
             jScrollPane1.getHorizontalScrollBar().setUnitIncrement(GUISizeHelper.getCardsScrollbarUnitInc(getCardDimension().width));
         }
     }

     /**
      * Sets components background color
      *
      * @param color
      */
     public void setBackgroundColor(Color color) {
         setBackground(color);
         cardArea.setOpaque(!peekFan); // peek fan: raised cards move over other components, so never opaque
         cardArea.setBackground(color);
     }

     public void setVisibleIfEmpty(boolean isVisibleIfEmpty) {
         this.isVisibleIfEmpty = isVisibleIfEmpty;
     }

     @Override
     public void setBorder(Border border) {
         super.setBorder(border);
         if (jScrollPane1 != null) {
             jScrollPane1.setViewportBorder(border);
             jScrollPane1.setBorder(border);
         }
     }

     public boolean loadCards(CardsView cardsView, BigCard bigCard, UUID gameId, boolean revertOrder) {
         boolean changed = false;

         // auto-move scrollbars to the end of the list
         boolean moveScrollbar;
         if (zone == Zone.HAND) {
             // hand moves on new cards only
             moveScrollbar = lastLoadedCardsCount != 0 && cardsView.size() > lastLoadedCardsCount;
         } else {
             // stack moves on any changes (e.g. show current stack object)
             moveScrollbar = cardsView.size() != lastLoadedCardsCount;
         }
         this.lastLoadedCardsCount = cardsView.size();

         // remove objects no longer to display
         changed = removeOutdatedCards(cardsView);
         if (peekFan) {
             // a played card never gets its mouse exit: drop it from the hover state
             if (press.get() != null && !cards.containsValue(press.get())) {
                 press.clear();
             }
             if (raisedCard != null && !cards.containsValue(raisedCard)) {
                 setRaisedCard(null);
             }
         }

         // Workaround for bug leaving display of objects on the stack (issue #213 https://github.com/magefree/mage/issues/213)
         if (cardsView.isEmpty() && countCards() > 0) {
             // problem happens with transformable cards
             logger.fatal("Card object on the cards panel was not removed");
             for (Component comp : cardArea.getComponents()) {
                 if (comp instanceof MageCard) {
                     MageCard mageCard = (MageCard) comp;
                     logger.fatal("MageCard name:" + mageCard.getName() + " toolTiptext:" + mageCard.getToolTipText());
                 } else {
                     logger.fatal("Unknown object:" + comp.getName() + " className:" + comp.getClass().getName());
                 }
                 cardArea.remove(comp);
             }
         }

         java.util.List<CardView> orderedList = new ArrayList<>();
         if (revertOrder) {
             // order objects for display
             for (CardView card : cardsView.values()) {
                 orderedList.add(0, card);
             }
         } else {
             orderedList.addAll(cardsView.values());
         }

         // add objects to the panel
         for (CardView card : orderedList) {
             if (dontDisplayTapped) {
                 if (card instanceof PermanentView) {
                     ((PermanentView) card).overrideTapped(false);
                 }
             }
             if (card instanceof StackAbilityView) {
                 // replace ability by original card
                 CardView tmp = ((StackAbilityView) card).getSourceCard();
                 // sync settings
                 tmp.overrideRules(card.getRules());
                 tmp.setChoosable(card.isChoosable());
                 tmp.setPlayableStats(card.getPlayableStats().copy());
                 tmp.setSelected(card.isSelected());
                 tmp.setIsAbility(true);
                 tmp.overrideTargets(card.getTargets());
                 tmp.overrideId(card.getId());
                 tmp.setAbilityType(card.getAbilityType());
                 // sync card icons
                 tmp.getCardIcons().clear();
                 tmp.getCardIcons().addAll(card.getCardIcons());
                 card = tmp;
             }
             if (!cards.containsKey(card.getId())) {
                 addCard(card, bigCard, gameId);
                 changed = true;
             }
             cards.get(card.getId()).update(card);
         }

         if (changed) {
             layoutCards();
         }

         if (!isVisibleIfEmpty) {
             cardArea.setVisible(!cards.isEmpty());
         }

         sizeCards(getCardDimension());
         this.revalidate();
         this.repaint();

         // auto-scroll (must use it at the end)
         if (changed && moveScrollbar) {
             SwingUtilities.invokeLater(() -> {
                 if (jScrollPane1 != null) {
                     jScrollPane1.getHorizontalScrollBar().setValue(jScrollPane1.getHorizontalScrollBar().getMaximum());
                 }
                 if (parentScrollPane != null) {
                     parentScrollPane.getHorizontalScrollBar().setValue(parentScrollPane.getHorizontalScrollBar().getMaximum());
                 }
             });
         }

         return changed;
     }

     public void sizeCards(Dimension cardDimension) {
         cardArea.setPreferredSize(new Dimension(
                 (int) ((cards.size()) * (cardDimension.getWidth() + MageActionCallback.getHandOrStackBetweenGapX(zone)))
                         + MageActionCallback.getHandOrStackMargins(zone).getWidth(),
                 (int) (cardDimension.getHeight())
                         + MageActionCallback.getHandOrStackMargins(zone).getHeight()
                 ));
         cardArea.revalidate();
         cardArea.repaint();
     }

     public int getNumberOfCards() {
         return cards.size();
     }

     private Dimension getCardDimension() {
         if (cardDimension == null) {
             cardDimension = new Dimension(ClientDefaultSettings.dimensions.getFrameWidth(), ClientDefaultSettings.dimensions.getFrameHeight());
         }
         return cardDimension;
     }

     public void setCardDimension(Dimension dimension) {
         this.cardDimension = dimension;
         for (Component component : cardArea.getComponents()) {
             if (component instanceof MageCard) {
                 component.setBounds(0, 0, dimension.width, dimension.height);
             }
         }
         layoutCards();
     }

     private void addCard(CardView card, BigCard bigCard, UUID gameId) {
         MageCard mageCard = Plugins.instance.getMageCard(card, bigCard, new CardIconRenderSettings(), getCardDimension(), gameId, true, true, PreferencesDialog.getRenderMode(), true);
         mageCard.setCardContainerRef(cardArea);
         mageCard.update(card);
         if (zone != null) {
             mageCard.setZone(zone);
         }
         cards.put(card.getId(), mageCard);
         cardArea.add(mageCard);
         definePosition(mageCard);
         if (peekFan) {
             installPeekHover(mageCard);
         }
     }

     private void definePosition(MageCard newCard) {
         int dx = MageActionCallback.getHandOrStackMargins(zone).getLeft(); // starting position

         // search last card's position
         for (Component currentComp : cardArea.getComponents()) {
             if (!currentComp.equals(newCard) && currentComp instanceof MageCard) {
                 MageCard currentCard = (MageCard) currentComp;
                 dx = Math.max(dx, currentCard.getCardLocation().getCardX());
             }
         }

         // Y position sets here one time only (all sorting and drag manipulations works with X)
         // add card to the end
         dx += newCard.getCardLocation().getCardWidth() + MageActionCallback.getHandOrStackBetweenGapX(newCard.getZone());
         newCard.setCardLocation(dx, MageActionCallback.getHandOrStackMargins(newCard.getZone()).getTop());
     }

     private boolean removeOutdatedCards(CardsView cardsView) {
         boolean changed = false;

         // links to components
         cards.keySet().removeIf(id -> !cardsView.containsKey(id));

         // components
         for (Component comp : cardArea.getComponents()) {
             if (comp instanceof MageCard) {
                 if (!cards.containsValue(comp)) {
                     cardArea.remove(comp);
                     changed = true;
                 }
             } else {
                 logger.error("Unknown card conponent in cards panel to remove: " + comp);
             }
         }

         return changed;
     }

     private int countCards() {
         return cardArea.getComponentCount();
     }

     /**
      * This method is called from within the constructor to initialize the form.
      * WARNING: Do NOT modify this code. The content of this method is always
      * regenerated by the Form Editor.
      */
     @SuppressWarnings("unchecked")
     // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
     private void initComponents(boolean skipAddingScrollPane) {
         setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 0, 0)));
         setLayout(new java.awt.BorderLayout());

         cardArea = new javax.swing.JPanel();
         cardArea.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));

         if (skipAddingScrollPane) {
             add(cardArea, java.awt.BorderLayout.CENTER);
         } else {
             jScrollPane1 = new javax.swing.JScrollPane();
             jScrollPane1.setVerticalScrollBarPolicy(javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER);
             jScrollPane1.setViewportView(cardArea);
             add(jScrollPane1, java.awt.BorderLayout.CENTER);
         }
     }// </editor-fold>//GEN-END:initComponents

     // Variables declaration - do not modify//GEN-BEGIN:variables
     private javax.swing.JPanel cardArea;
     private javax.swing.JScrollPane jScrollPane1;
     // End of variables declaration//GEN-END:variables

     public void setHScrollSpeed(int unitIncrement) {
         if (jScrollPane1 != null) {
             jScrollPane1.getHorizontalScrollBar().setUnitIncrement(unitIncrement);
         }
     }

     public void setVScrollSpeed(int unitIncrement) {
         if (jScrollPane1 != null) {
             jScrollPane1.getVerticalScrollBar().setUnitIncrement(unitIncrement);
         }
     }

     private void layoutCards() {
         if (peekFan) {
             layoutPeekFan();
             return;
         }

         // get all the card panels
         java.util.List<MageCard> cardsToLayout = new ArrayList<>();
         for (Component component : cardArea.getComponents()) {
             if (component instanceof MageCard) {
                 cardsToLayout.add((MageCard) component);
             }
         }

         // WARNING, must be same sort code as MageActionCallback->sortLayout (if not then hand cards will be messed after drag)

         // sort the cards
         cardsToLayout.sort(Comparator.comparingInt(cp -> cp.getCardLocation().getCardX()));

         // relocate the cards (support only horizontal style: hand and stack panels)
         // TODO: add shrinking of cards list for too big amount (cards will be overlapped, use MageActionCallback.HAND_CARDS_BETWEEN_GAP_X to control it)
         int dx = MageActionCallback.getHandOrStackBetweenGapX(zone); // starting position
         for (MageCard component : cardsToLayout) {
             component.setCardLocation(dx, component.getCardLocation().getCardY());
             dx += component.getCardLocation().getCardWidth() + MageActionCallback.getHandOrStackBetweenGapX(zone);
         }
     }

     public void setZone(Zone zone) {
         this.zone = zone;
     }

     /**
      * Turns on the peek-style fan (hand dock only, call it before loading cards): overlapping centered row inside the
      * component's width, card tops visible at rest ({@link #getPeekVisibleHeight}), hovered card raised fully into the
      * headroom above them ({@link #getPeekHeadroom}). The component must be {@link #getPeekHeight} tall (for the
      * current card height); its lower part may be clipped by the parent (the hidden part of the cards). Clicks and
      * drags still go to MageActionCallback.
      */
     public void enablePeekFan() {
         if (peekFan) {
             return;
         }
         peekFan = true;
         cardArea.setOpaque(false);
         cardArea.addComponentListener(new ComponentAdapter() {
             @Override
             public void componentResized(ComponentEvent e) {
                 layoutCards();
             }
         });
         raisedCheck = new javax.swing.Timer(PEEK_RAISED_CHECK_MS, e -> lowerIfMouseLeft());
         for (MageCard mageCard : cards.values()) {
             installPeekHover(mageCard);
         }
         layoutCards();
     }

     /**
      * Peek fan: called with true when a card gets raised (hovered), false when no card is raised any more.
      */
     public void setRaisedListener(Consumer<Boolean> raisedListener) {
         this.raisedListener = raisedListener;
     }

     /**
      * Peek fan: height reserved for the hand, the top margin plus the visible part of the cards.
      */
     public static int getPeekVisibleHeight(int cardHeight) {
         return MageActionCallback.getHandOrStackMargins(Zone.HAND).getTop() + HandFanLayout.peekVisibleHeight(cardHeight);
     }

     /**
      * Peek fan: room above the visible part for a raised card (how far a hovered card rises).
      */
     public static int getPeekHeadroom(int cardHeight) {
         return HandFanLayout.raiseOffset(cardHeight);
     }

     /**
      * Peek fan: full component height (headroom + top margin + whole card).
      */
     public static int getPeekHeight(int cardHeight) {
         return getPeekHeadroom(cardHeight) + MageActionCallback.getHandOrStackMargins(Zone.HAND).getTop() + cardHeight;
     }

     private void installPeekHover(MageCard card) {
         MouseAdapter hover = new MouseAdapter() {
             @Override
             public void mouseEntered(MouseEvent e) {
                 press.onMouseEvent(e); // no button down: a lost release, forget the press
                 setRaisedCard(card);
             }

             @Override
             public void mouseExited(MouseEvent e) {
                 press.onMouseEvent(e);
                 // moving onto a child of the card (icon, transform button) is not leaving it: the check timer
                 // lowers it once the mouse is really gone
                 if (raisedCard == card && press.get() == null && !isOverCard(card, e)) {
                     setRaisedCard(null);
                 }
             }

             @Override
             public void mouseMoved(MouseEvent e) {
                 press.onMouseEvent(e);
                 // not sticky: moving up into the strip that only covers the prompt bar because the card rose
                 // lowers it, so the prompt bar (Done/Cancel) is in front again. The event comes from the drawn
                 // card panel (MageLayer forwards its listeners to it; the layer itself is a larger square), so
                 // e.getY() is measured from the visible card's top.
                 if (raisedCard == card && press.get() == null
                         && HandFanLayout.shouldLowerRaised(e.getY(), getPeekHeadroom(getCardDimension().height))) {
                     setRaisedCard(null);
                 }
             }

             @Override
             public void mousePressed(MouseEvent e) {
                 press.onPressed(card, e);
             }

             @Override
             public void mouseDragged(MouseEvent e) {
                 // MageActionCallback moved the card (drag to reorder) and laid out a plain row: fan the others again
                 layoutPeekFan();
             }

             @Override
             public void mouseReleased(MouseEvent e) {
                 // after a drag MageActionCallback lays out a plain row: back to the fan, in the new order
                 press.onReleased();
                 layoutPeekFan();
                 if (raisedCard == card && !isOverCard(card, e)) {
                     setRaisedCard(null);
                 }
             }
         };
         // listeners run after the card's own one (MageActionCallback), which was added when the card was created
         card.addMouseListener(hover);
         card.addMouseMotionListener(hover);
     }

     private static boolean isOverCard(MageCard card, MouseEvent e) {
         if (e.getComponent() == null) {
             return false;
         }
         Point p = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), card);
         return card.contains(p.x, p.y);
     }

     private void setRaisedCard(MageCard card) {
         if (raisedCard == card) {
             return;
         }
         boolean wasRaised = raisedCard != null;
         raisedCard = card;
         layoutPeekFan();
         if (raisedCheck != null) {
             if (card != null && !GraphicsEnvironment.isHeadless()) {
                 raisedCheck.restart();
             } else {
                 raisedCheck.stop();
             }
         }
         if (wasRaised != (card != null) && raisedListener != null) {
             raisedListener.accept(card != null);
         }
     }

     private void lowerIfMouseLeft() {
         if (raisedCard == null) {
             raisedCheck.stop();
             return;
         }
         Window window = SwingUtilities.getWindowAncestor(raisedCard);
         if (window == null || !window.isActive()) {
             // Alt-Tab, focus loss or a modal dialog: a pending release may never come, so forget it and lower
             press.clear();
             setRaisedCard(null);
             return;
         }
         if (press.get() != null) {
             return; // press or drag in progress: the release decides
         }
         PointerInfo pointer = MouseInfo.getPointerInfo();
         if (pointer == null || !raisedCard.isShowing()) {
             setRaisedCard(null);
             return;
         }
         Point p = pointer.getLocation();
         SwingUtilities.convertPointFromScreen(p, raisedCard);
         if (!raisedCard.contains(p.x, p.y)) {
             setRaisedCard(null);
         }
     }

     /**
      * Peek fan layout: x from {@link HandFanLayout#positions} in the current order (x, ties by the last order), y at
      * rest or raised, z-order right card in front (raised and pressed cards on top). A pressed card keeps its x (it
      * may be dragged): the others leave the slot nearest to it free, so the drop position matches what is shown.
      */
     private void layoutPeekFan() {
         java.util.List<MageCard> all = new ArrayList<>();
         for (Component component : cardArea.getComponents()) {
             if (component instanceof MageCard) {
                 all.add((MageCard) component);
             }
         }
         final java.util.List<MageCard> lastOrder = fanOrder;
         all.sort(Comparator.<MageCard>comparingInt(c -> c.getCardLocation().getCardX())
                 .thenComparingInt(c -> lastOrder.contains(c) ? lastOrder.indexOf(c) : Integer.MAX_VALUE));
         int n = all.size();
         MageCard held = press.get() != null && all.contains(press.get()) ? press.get() : null;

         Dimension card = getCardDimension();
         MageCardSpace margins = MageActionCallback.getHandOrStackMargins(Zone.HAND);
         int gap = MageActionCallback.getHandOrStackBetweenGapX(Zone.HAND);
         int slotWidth = card.width + gap; // the gap after the last card falls outside the row
         int available = Math.max(0, cardArea.getWidth() - margins.getLeft() - margins.getRight());
         // maxOverlap is advisory: the row always stays inside the dock (no scrolling), so a huge hand overlaps more
         int[] xs = HandFanLayout.positions(n, slotWidth, available + gap,
                 Math.max(0, slotWidth - PEEK_MIN_VISIBLE_STRIP));

         MageCard[] ordered = new MageCard[n];
         int heldSlot = -1;
         if (held != null) {
             int heldX = held.getCardLocation().getCardX() - margins.getLeft();
             heldSlot = 0;
             for (int i = 1; i < n; i++) {
                 if (Math.abs(xs[i] - heldX) < Math.abs(xs[heldSlot] - heldX)) {
                     heldSlot = i;
                 }
             }
             ordered[heldSlot] = held;
         }
         int slot = 0;
         for (MageCard c : all) {
             if (c == held) {
                 continue;
             }
             if (slot == heldSlot) {
                 slot++;
             }
             ordered[slot++] = c;
         }

         int headroom = getPeekHeadroom(card.height);
         for (int i = 0; i < n; i++) {
             MageCard c = ordered[i];
             int y = margins.getTop() + (c == raisedCard ? 0 : headroom);
             int x = c == held ? c.getCardLocation().getCardX() : margins.getLeft() + xs[i];
             MageCardLocation current = c.getCardLocation();
             if (current.getCardX() != x || current.getCardY() != y) {
                 c.setCardLocation(x, y);
             }
         }

         // z-order: the right card covers the left one; the raised (hovered) and pressed (dragged) cards on top
         for (int i = 0; i < n; i++) {
             setZOrder(ordered[i], n - 1 - i);
         }
         if (raisedCard != null && all.contains(raisedCard)) {
             setZOrder(raisedCard, 0);
         }
         if (held != null) {
             setZOrder(held, 0);
         }
         fanOrder = new ArrayList<>(Arrays.asList(ordered));
         cardArea.repaint();
     }

     private void setZOrder(MageCard card, int index) {
         if (cardArea.getComponentZOrder(card) != index) {
             cardArea.setComponentZOrder(card, index);
         }
     }

     /**
      * For GUI: get mage card components for update (example: change playable status)
      * Warning, do not change the list
      *
      * @return
      */
     public Map<UUID, MageCard> getMageCardsForUpdate() {
         return this.cards;
     }
 }
