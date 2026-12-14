package mage.client.game.board;

import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.SwingUtilities;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Full-screen game board: seats on the board layer, overlays (hand dock, prompt bar, stack pop-up,
 * corner buttons, log / card-detail / picker overlays) on the palette layer.
 * <p>
 * The right column API ({@link #setRightColumn}) is an M1-era leftover: GamePanel no longer uses it since the
 * M2 overlays replaced the temporary column. It is kept (default: no column) but currently unused.
 * <p>
 * Layout, bottom to top: hand dock at the bottom edge, prompt bar right above it (always visible),
 * seats fill the rest; the stack pop-up is centered in the seats area while the stack has items.
 * Once the user drags the stack pop-up by its handle, it keeps that position (clamped to the seats area).
 * <p>
 * Seats keep clear of the corner components: the seat layout gets left/right keep-out insets as wide as the widest
 * corner component on that side plus its margins (see {@link #cornerKeepOut}).
 * <p>
 * Peek-style hand dock ({@link #setHandPeek}): only the visible part of the hand is reserved at the bottom (seats and
 * prompt bar sit right above it). The dock's bounds keep a transparent headroom above the visible part, where a hovered
 * card rises, and extend below the board edge (clipped) so whole cards exist for painting. At rest the prompt bar is in
 * front of the dock (the headroom never covers its buttons); while a card is raised ({@link #setHandRaised}) the dock is
 * in front of the prompt bar. Free overlays stay in front of both, the stack pop-up behind both.
 * <p>
 * A hidden hand dock (watching a game, spec section 5) reserves nothing: seats and prompt bar are laid out as if
 * there were no hand. Showing or hiding the dock relays the board out.
 */
public class GameBoardPane extends JLayeredPane {

    public enum Corner {TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, RIGHT_CENTER}

    static final double HAND_MAX_HEIGHT_SHARE = 0.35;
    static final double PROMPT_WIDTH_SHARE = 0.6;
    static final int PROMPT_MIN_WIDTH = 400;
    static final double STACK_WIDTH_SHARE = 0.5;
    static final double STACK_MAX_HEIGHT_SHARE = 0.4;
    static final int CORNER_MARGIN = 10;
    static final int STACK_MIN_VISIBLE = 40; // px of the dragged stack pop-up that always stay on screen

    static final class BoardRects {
        Rectangle board;
        Rectangle rightColumn;
        Rectangle hand;
        Rectangle prompt;
        Rectangle stack;
        int seatsReservedBottom;
    }

    private final JComponent board;
    private JComponent rightColumn;
    private double rightColumnShare;
    private JComponent handDock;
    private JComponent promptBar;
    private JComponent stackPopup;
    private boolean stackVisible;
    private Point stackPopupLocation; // null until the user drags the pop-up (then centered placement is no longer used)
    private Dimension stackArea = new Dimension(0, 0); // seats area of the last layout: the drag bounds
    private int handPeekVisible; // peek-style dock: visible (reserved) height, 0 = default mode (whole dock reserved)
    private int handPeekHeadroom; // peek-style dock: dock height above the visible part (room for a raised card)
    private boolean handRaised; // peek-style dock: a hovered card is raised over the prompt bar
    private final Map<JComponent, Corner> cornerComponents = new LinkedHashMap<>();
    private final ComponentListener handVisibilityListener = new ComponentAdapter() {
        @Override
        public void componentShown(ComponentEvent e) {
            revalidate();
            repaint();
        }

        @Override
        public void componentHidden(ComponentEvent e) {
            revalidate();
            repaint();
        }
    };

    public GameBoardPane(JComponent board) {
        this.board = board;
        setLayout(null);
        setOpaque(false);
        add(board, JLayeredPane.DEFAULT_LAYER);
    }

    public static boolean isStackPopupVisible(int stackSize) {
        return stackSize > 0;
    }

    public void setRightColumn(JComponent column, double widthShare) {
        replace(rightColumn, column, JLayeredPane.DEFAULT_LAYER);
        rightColumn = column;
        rightColumnShare = column == null ? 0.0 : widthShare;
        revalidate();
        repaint();
    }

    public void setHandDock(JComponent hand) {
        if (handDock != null) {
            handDock.removeComponentListener(handVisibilityListener);
        }
        replace(handDock, hand, JLayeredPane.PALETTE_LAYER);
        handDock = hand;
        if (hand != null) {
            hand.addComponentListener(handVisibilityListener);
        }
        updateHandZOrder();
        revalidate();
    }

    public void setPromptBar(JComponent prompt) {
        replace(promptBar, prompt, JLayeredPane.PALETTE_LAYER);
        promptBar = prompt;
        updateHandZOrder();
        revalidate();
    }

    /**
     * Peek-style hand dock: only {@code visibleHeight} px at the bottom are reserved for the hand. The dock is placed
     * {@code headroom} px above that visible part, with its preferred height (it may extend below the board edge).
     * {@code visibleHeight <= 0} turns it off (default: the whole dock is reserved, no headroom).
     */
    public void setHandPeek(int visibleHeight, int headroom) {
        handPeekVisible = Math.max(0, visibleHeight);
        handPeekHeadroom = handPeekVisible == 0 ? 0 : Math.max(0, headroom);
        updateHandZOrder();
        revalidate();
        repaint();
    }

    /**
     * Peek-style dock only: while a hovered card is raised the dock paints (and takes the mouse) in front of the prompt
     * bar; otherwise the prompt bar is in front. No effect on the order in the default mode.
     */
    public void setHandRaised(boolean raised) {
        handRaised = raised;
        updateHandZOrder();
    }

    public boolean isHandRaised() {
        return handRaised;
    }

    private boolean isHandPeek() {
        return handPeekVisible > 0;
    }

    /**
     * Peek mode: hand dock right in front of the prompt bar while raised, right behind it at rest. Only these two
     * swap places, so overlays (front) and the stack pop-up (behind both) keep their order.
     */
    private void updateHandZOrder() {
        if (!isHandPeek() || handDock == null || promptBar == null
                || handDock.getParent() != this || promptBar.getParent() != this) {
            return;
        }
        int hand = getPosition(handDock);
        int prompt = getPosition(promptBar);
        boolean handInFront = hand < prompt;
        if (handInFront != handRaised) {
            setPosition(handDock, prompt);
            repaint(handDock.getBounds());
        }
    }

    public void setStackPopup(JComponent stack) {
        replace(stackPopup, stack, JLayeredPane.PALETTE_LAYER);
        stackPopup = stack;
        if (stack != null) {
            stack.setVisible(stackVisible);
        }
        revalidate();
    }

    public void setStackVisible(boolean visible) {
        stackVisible = visible;
        if (stackPopup != null) {
            stackPopup.setVisible(visible);
        }
        repaint();
    }

    public boolean isStackVisible() {
        return stackVisible;
    }

    /**
     * Makes the stack pop-up draggable by the given handle (a strip inside the pop-up). Only the handle reacts
     * to the mouse, so cards in the pop-up keep their normal clicks. The handle never takes keyboard focus.
     */
    public void installStackDragHandle(JComponent handle) {
        handle.setFocusable(false);
        handle.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        MouseAdapter drag = new MouseAdapter() {
            private Point pressOnPane; // pane coordinates: stable while the handle itself moves
            private Point startLocation;

            @Override
            public void mousePressed(MouseEvent e) {
                if (stackPopup == null || !SwingUtilities.isLeftMouseButton(e)) {
                    return;
                }
                pressOnPane = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), GameBoardPane.this);
                startLocation = stackPopup.getLocation();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (pressOnPane == null) {
                    return;
                }
                Point now = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), GameBoardPane.this);
                moveStackPopup(startLocation.x + now.x - pressOnPane.x, startLocation.y + now.y - pressOnPane.y);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                pressOnPane = null;
            }
        };
        handle.addMouseListener(drag);
        handle.addMouseMotionListener(drag);
    }

    /**
     * Moves the stack pop-up (clamped to the seats area) and remembers the position for later layouts.
     */
    void moveStackPopup(int x, int y) {
        if (stackPopup == null) {
            return;
        }
        stackPopupLocation = clampPopupLocation(x, y, stackPopup.getWidth(), stackPopup.getHeight(),
                stackArea.width, stackArea.height, STACK_MIN_VISIBLE);
        stackPopup.setLocation(stackPopupLocation);
    }

    /**
     * Clamps a pop-up's top-left corner so that at least {@code minVisible} px of its top strip (the drag handle)
     * stay inside a board of the given size: horizontally at least minVisible px stay on the board, vertically the
     * handle never goes above the board top and at least minVisible px stay above the board bottom.
     * A pop-up (or board) smaller than minVisible is kept fully reachable.
     */
    static Point clampPopupLocation(int x, int y, int width, int height, int boardWidth, int boardHeight, int minVisible) {
        int visibleW = Math.max(0, Math.min(minVisible, Math.min(width, boardWidth)));
        int visibleH = Math.max(0, Math.min(minVisible, Math.min(height, boardHeight)));
        int minX = visibleW - width;
        int maxX = Math.max(minX, boardWidth - visibleW);
        int maxY = Math.max(0, boardHeight - visibleH);
        return new Point(Math.max(minX, Math.min(maxX, x)), Math.max(0, Math.min(maxY, y)));
    }

    public void addCornerComponent(JComponent component, Corner corner) {
        cornerComponents.put(component, corner);
        add(component, JLayeredPane.PALETTE_LAYER);
        revalidate();
    }

    /**
     * Free overlay (log, card detail, picker...). The caller sets its bounds; it is kept above the board and
     * painted in front of the hand dock, prompt bar, stack pop-up and corner components (front of its layer:
     * a plain add() would put it behind the components added before it).
     */
    public void addOverlay(JComponent overlay) {
        add(overlay, JLayeredPane.PALETTE_LAYER);
        moveToFront(overlay);
    }

    /**
     * Stops mouse events from falling through an overlay onto the seats behind it: Swing sends a mouse event to the
     * front-most component that has a listener for it, so an overlay area without listeners (borders, labels, gaps
     * between buttons) would let clicks, hover and the wheel reach the permanents underneath. Installs one empty
     * listener as mouse, mouse-motion and mouse-wheel listener on the overlay. Child components with their own
     * listeners (buttons, text, scroll panes, cards) still get their events first.
     */
    public static void blockMouseFallThrough(JComponent overlay) {
        MouseAdapter blocker = new MouseAdapter() {
        };
        overlay.addMouseListener(blocker);
        overlay.addMouseMotionListener(blocker);
        overlay.addMouseWheelListener(blocker);
    }

    public Rectangle getBoardBounds() {
        return board.getBounds();
    }

    /**
     * Height of the seats area: board height minus hand dock and prompt bar. Computed from the current size and the
     * preferred sizes (same rules as the layout), so it is valid even before the next layout pass.
     */
    public int getSeatsAreaHeight() {
        BoardRects r = computeRects();
        return Math.max(0, r.board.height - r.seatsReservedBottom);
    }

    private void replace(JComponent old, JComponent component, Integer layer) {
        if (old != null) {
            remove(old);
        }
        if (component != null) {
            add(component, layer);
        }
    }

    private static Dimension pref(JComponent c) {
        return c == null ? new Dimension(0, 0) : c.getPreferredSize();
    }

    private BoardRects computeRects() {
        if (handDock == null || !handDock.isVisible()) {
            // no hand dock (watching): nothing reserved for it
            return computeRects(getWidth(), getHeight(), rightColumnShare, new Dimension(0, 0), pref(promptBar),
                    pref(stackPopup), 0, 0);
        }
        return computeRects(getWidth(), getHeight(), rightColumnShare, pref(handDock), pref(promptBar), pref(stackPopup),
                handPeekVisible, handPeekHeadroom);
    }

    static BoardRects computeRects(int w, int h, double rightShare, Dimension hand, Dimension prompt, Dimension stack) {
        return computeRects(w, h, rightShare, hand, prompt, stack, 0, 0);
    }

    /**
     * @param peekVisible peek-style dock: reserved (visible) hand height, 0 = default mode (the dock's preferred
     *                    height is reserved)
     * @param peekHeadroom peek-style dock: dock height above the visible part
     */
    static BoardRects computeRects(int w, int h, double rightShare, Dimension hand, Dimension prompt, Dimension stack,
                                   int peekVisible, int peekHeadroom) {
        int width = Math.max(0, w);
        int height = Math.max(0, h);
        int rightW = (int) Math.round(width * rightShare);
        int boardW = width - rightW;
        boolean peek = peekVisible > 0;
        int maxHandH = (int) Math.round(height * HAND_MAX_HEIGHT_SHARE);
        // reserved hand height: the whole dock, or only its visible part in peek mode
        int handH = Math.min(Math.max(0, peek ? peekVisible : hand.height), maxHandH);
        int promptH = Math.min(Math.max(0, prompt.height), height - handH);
        int seatsH = height - handH - promptH;
        int promptW = Math.min(boardW, Math.max(PROMPT_MIN_WIDTH, (int) Math.round(boardW * PROMPT_WIDTH_SHARE)));
        int stackW = (int) Math.round(boardW * STACK_WIDTH_SHARE);
        int stackH = Math.min(Math.max(0, stack.height), (int) Math.round(seatsH * STACK_MAX_HEIGHT_SHARE));

        BoardRects r = new BoardRects();
        r.board = new Rectangle(0, 0, boardW, height);
        r.rightColumn = new Rectangle(boardW, 0, rightW, height);
        if (peek) {
            // headroom above the visible part, the rest of the cards below the board edge (clipped by this pane)
            int headroom = Math.max(0, peekHeadroom);
            r.hand = new Rectangle(0, height - handH - headroom, boardW, Math.max(handH + headroom, hand.height));
        } else {
            r.hand = new Rectangle(0, height - handH, boardW, handH);
        }
        r.prompt = new Rectangle((boardW - promptW) / 2, seatsH, promptW, promptH);
        r.stack = new Rectangle((boardW - stackW) / 2, Math.max(0, (seatsH - stackH) / 2), stackW, stackH);
        r.seatsReservedBottom = handH + promptH;
        return r;
    }

    /**
     * Left/right keep-out for the seats: the widest registered corner component on each side plus
     * 2 * {@link #CORNER_MARGIN} (left: TOP_LEFT, BOTTOM_LEFT; right: TOP_RIGHT, BOTTOM_RIGHT, RIGHT_CENTER).
     * 0 for a side without corner components. Only left and right are set.
     */
    static Insets cornerKeepOut(Map<? extends JComponent, Corner> corners) {
        int left = 0;
        int right = 0;
        for (Map.Entry<? extends JComponent, Corner> entry : corners.entrySet()) {
            int width = entry.getKey().getPreferredSize().width;
            if (isLeftCorner(entry.getValue())) {
                left = Math.max(left, width);
            } else {
                right = Math.max(right, width);
            }
        }
        return new Insets(0, left == 0 ? 0 : left + 2 * CORNER_MARGIN, 0, right == 0 ? 0 : right + 2 * CORNER_MARGIN);
    }

    private static boolean isLeftCorner(Corner corner) {
        return corner == Corner.TOP_LEFT || corner == Corner.BOTTOM_LEFT;
    }

    Collection<JComponent> getCornerComponents() {
        return cornerComponents.keySet();
    }

    @Override
    public void doLayout() {
        BoardRects r = computeRects();
        board.setBounds(r.board);
        if (board.getLayout() instanceof TableSeatLayoutManager) {
            Insets keepOut = cornerKeepOut(cornerComponents);
            ((TableSeatLayoutManager) board.getLayout()).setReserved(
                    new Insets(0, keepOut.left, r.seatsReservedBottom, keepOut.right));
        }
        board.doLayout();
        if (rightColumn != null) {
            rightColumn.setBounds(r.rightColumn);
        }
        if (handDock != null) {
            handDock.setBounds(r.hand);
        }
        if (promptBar != null) {
            promptBar.setBounds(r.prompt);
        }
        stackArea = new Dimension(r.board.width, Math.max(0, r.board.height - r.seatsReservedBottom));
        if (stackPopup != null) {
            Rectangle stack = r.stack;
            if (stackPopupLocation != null) {
                // dragged by the user: keep that position, re-clamped to the current window size
                Point p = clampPopupLocation(stackPopupLocation.x, stackPopupLocation.y, stack.width, stack.height,
                        stackArea.width, stackArea.height, STACK_MIN_VISIBLE);
                stack = new Rectangle(p.x, p.y, stack.width, stack.height);
            }
            stackPopup.setBounds(stack);
        }
        for (Map.Entry<JComponent, Corner> entry : cornerComponents.entrySet()) {
            entry.getKey().setBounds(cornerBounds(entry.getKey().getPreferredSize(), entry.getValue(), r));
        }
    }

    private static Rectangle cornerBounds(Dimension size, Corner corner, BoardRects r) {
        int x;
        int y;
        int boardRight = r.board.x + r.board.width;
        int seatsBottom = r.board.height - r.seatsReservedBottom;
        switch (corner) {
            case TOP_LEFT:
                x = CORNER_MARGIN;
                y = CORNER_MARGIN;
                break;
            case TOP_RIGHT:
                x = boardRight - size.width - CORNER_MARGIN;
                y = CORNER_MARGIN;
                break;
            case BOTTOM_LEFT:
                x = CORNER_MARGIN;
                y = seatsBottom - size.height - CORNER_MARGIN;
                break;
            case RIGHT_CENTER:
                x = boardRight - size.width - CORNER_MARGIN;
                y = (seatsBottom - size.height) / 2;
                break;
            case BOTTOM_RIGHT:
            default:
                x = boardRight - size.width - CORNER_MARGIN;
                y = seatsBottom - size.height - CORNER_MARGIN;
                break;
        }
        return new Rectangle(Math.max(0, x), Math.max(0, y), size.width, size.height);
    }
}
