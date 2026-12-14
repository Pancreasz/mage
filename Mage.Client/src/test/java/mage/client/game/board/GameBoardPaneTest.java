package mage.client.game.board;

import org.junit.Assert;
import org.junit.Test;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public class GameBoardPaneTest {

    private static GameBoardPane.BoardRects rects(int w, int h, double rightShare, int handH, int promptH, int stackH) {
        return GameBoardPane.computeRects(w, h, rightShare,
                new Dimension(Short.MAX_VALUE, handH), new Dimension(Short.MAX_VALUE, promptH), new Dimension(Short.MAX_VALUE, stackH));
    }

    @Test
    public void test_StackPopupRule() {
        Assert.assertFalse(GameBoardPane.isStackPopupVisible(0));
        Assert.assertTrue(GameBoardPane.isStackPopupVisible(1));
        Assert.assertTrue(GameBoardPane.isStackPopupVisible(7));
    }

    @Test
    public void test_RegionsStackVerticallyWithoutOverlap() {
        int[][] sizes = {{1920, 1080}, {1280, 720}, {1024, 768}};
        for (int[] s : sizes) {
            GameBoardPane.BoardRects r = rects(s[0], s[1], 0.2, 200, 90, 180);
            Rectangle all = new Rectangle(0, 0, s[0], s[1]);
            Assert.assertTrue(all.contains(r.board));
            Assert.assertTrue(r.board.contains(r.hand));
            Assert.assertTrue(r.board.contains(r.prompt));
            Assert.assertTrue(r.board.contains(r.stack));
            Assert.assertEquals("hand at the bottom", s[1], r.hand.y + r.hand.height);
            Assert.assertEquals("prompt right above hand", r.hand.y, r.prompt.y + r.prompt.height);
            Assert.assertTrue("stack above prompt", r.stack.y + r.stack.height <= r.prompt.y);
            Assert.assertFalse(r.stack.intersects(r.prompt));
            Assert.assertFalse(r.prompt.intersects(r.hand));
            Assert.assertEquals("right column at the right edge", s[0], r.rightColumn.x + r.rightColumn.width);
            Assert.assertEquals(r.board.width, r.rightColumn.x);
            Assert.assertEquals(r.hand.height + r.prompt.height, r.seatsReservedBottom);
        }
    }

    @Test
    public void test_NoRightColumn() {
        GameBoardPane.BoardRects r = rects(1920, 1080, 0.0, 200, 90, 180);
        Assert.assertEquals(1920, r.board.width);
        Assert.assertEquals(0, r.rightColumn.width);
    }

    @Test
    public void test_HugeHandIsClamped() {
        GameBoardPane.BoardRects r = rects(1920, 1080, 0.0, 5000, 90, 180);
        Assert.assertEquals(Math.round(1080 * GameBoardPane.HAND_MAX_HEIGHT_SHARE), r.hand.height);
    }

    @Test
    public void test_TinyWindowHasNoNegativeSizes() {
        GameBoardPane.BoardRects r = rects(300, 200, 0.2, 200, 90, 180);
        for (Rectangle x : new Rectangle[]{r.board, r.rightColumn, r.hand, r.prompt, r.stack}) {
            Assert.assertTrue(x.toString(), x.width >= 0 && x.height >= 0 && x.x >= 0 && x.y >= 0);
        }
    }

    @Test
    public void test_StackVisibilityFollowsSetter() {
        GameBoardPane pane = new GameBoardPane(new JPanel(new TableSeatLayoutManager()));
        JPanel stack = new JPanel();
        pane.setStackPopup(stack);
        Assert.assertFalse(stack.isVisible());
        pane.setStackVisible(true);
        Assert.assertTrue(stack.isVisible());
        pane.setStackVisible(false);
        Assert.assertFalse(stack.isVisible());
    }

    @Test
    public void test_LayoutReservesHandAndPromptForSeats() {
        TableSeatLayoutManager seats = new TableSeatLayoutManager();
        JPanel board = new JPanel(seats);
        GameBoardPane pane = new GameBoardPane(board);
        JPanel hand = new JPanel();
        hand.setPreferredSize(new Dimension(100, 200));
        JPanel prompt = new JPanel();
        prompt.setPreferredSize(new Dimension(100, 90));
        pane.setHandDock(hand);
        pane.setPromptBar(prompt);
        pane.setSize(1920, 1080);
        pane.doLayout();
        Assert.assertEquals(290, seats.getReserved().bottom);
        Assert.assertEquals(1080 - 200, hand.getY());
    }

    @Test
    public void test_SeatsAreaHeightExcludesHandAndPrompt() {
        GameBoardPane pane = new GameBoardPane(new JPanel(new TableSeatLayoutManager()));
        JPanel hand = new JPanel();
        hand.setPreferredSize(new Dimension(100, 200));
        JPanel prompt = new JPanel();
        prompt.setPreferredSize(new Dimension(100, 90));
        pane.setHandDock(hand);
        pane.setPromptBar(prompt);
        pane.setSize(1920, 1080);
        GameBoardPane.BoardRects r = rects(1920, 1080, 0.0, 200, 90, 0);
        Assert.assertEquals(r.board.height - r.seatsReservedBottom, pane.getSeatsAreaHeight());
        Assert.assertEquals(1080 - 200 - 90, pane.getSeatsAreaHeight());
        // current size and preferred sizes, no layout pass needed
        pane.setSize(1280, 720);
        Assert.assertEquals(720 - 200 - 90, pane.getSeatsAreaHeight());
    }

    @Test
    public void test_ClampKeepsInsideLocation() {
        Point p = GameBoardPane.clampPopupLocation(100, 50, 400, 200, 1600, 700, 40);
        Assert.assertEquals(new Point(100, 50), p);
    }

    @Test
    public void test_ClampLeftAndRightKeepMinVisible() {
        // dragged far left: only the last 40 px of the handle stay on screen
        Assert.assertEquals(40 - 400, GameBoardPane.clampPopupLocation(-5000, 50, 400, 200, 1600, 700, 40).x);
        // dragged far right: only the first 40 px of the handle stay on screen
        Assert.assertEquals(1600 - 40, GameBoardPane.clampPopupLocation(5000, 50, 400, 200, 1600, 700, 40).x);
    }

    @Test
    public void test_ClampTopAndBottomKeepHandleReachable() {
        // the handle is the top strip: never above the board top
        Assert.assertEquals(0, GameBoardPane.clampPopupLocation(100, -300, 400, 200, 1600, 700, 40).y);
        // at the bottom, 40 px of the pop-up (handle included) stay visible
        Assert.assertEquals(700 - 40, GameBoardPane.clampPopupLocation(100, 5000, 400, 200, 1600, 700, 40).y);
    }

    @Test
    public void test_ClampSmallPopupAndTinyBoard() {
        // pop-up narrower than minVisible: kept fully inside
        Point p = GameBoardPane.clampPopupLocation(-100, 5000, 30, 20, 1600, 700, 40);
        Assert.assertEquals(new Point(0, 700 - 20), p);
        p = GameBoardPane.clampPopupLocation(5000, 0, 30, 20, 1600, 700, 40);
        Assert.assertEquals(1600 - 30, p.x);
        // board smaller than minVisible: no negative top, handle start stays reachable
        p = GameBoardPane.clampPopupLocation(5000, 5000, 400, 200, 20, 10, 40);
        Assert.assertTrue(p.toString(), p.x <= 0 && p.x + 400 >= 20 && p.y == 0);
    }

    private static GameBoardPane stackPane(JPanel stack) {
        GameBoardPane pane = new GameBoardPane(new JPanel(new TableSeatLayoutManager()));
        JPanel hand = new JPanel();
        hand.setPreferredSize(new Dimension(100, 200));
        JPanel prompt = new JPanel();
        prompt.setPreferredSize(new Dimension(100, 70));
        stack.setPreferredSize(new Dimension(Short.MAX_VALUE, 180));
        pane.setHandDock(hand);
        pane.setPromptBar(prompt);
        pane.setStackPopup(stack);
        pane.setStackVisible(true);
        pane.setSize(1600, 870);
        pane.doLayout();
        return pane;
    }

    @Test
    public void test_StackStaysCenteredUntilDragged() {
        JPanel stack = new JPanel();
        GameBoardPane pane = stackPane(stack);
        GameBoardPane.BoardRects r = GameBoardPane.computeRects(1600, 870, 0.0,
                new Dimension(100, 200), new Dimension(100, 70), new Dimension(Short.MAX_VALUE, 180));
        Assert.assertEquals(r.stack, stack.getBounds());
    }

    @Test
    public void test_DraggedStackPositionPersistsAndIsReclamped() {
        JPanel stack = new JPanel();
        GameBoardPane pane = stackPane(stack);
        Dimension size = stack.getSize();

        pane.moveStackPopup(30, 40);
        Assert.assertEquals(new Point(30, 40), stack.getLocation());

        // stack empties and refills, layout runs again: position kept
        pane.setStackVisible(false);
        pane.doLayout();
        pane.setStackVisible(true);
        pane.doLayout();
        Assert.assertEquals(new Point(30, 40), stack.getLocation());
        Assert.assertEquals(size, stack.getSize());

        // dragged to the far bottom right: clamped to the seats area (above prompt bar and hand)
        pane.moveStackPopup(5000, 5000);
        int seatsH = 870 - 200 - 70;
        Assert.assertEquals(new Point(1600 - GameBoardPane.STACK_MIN_VISIBLE, seatsH - GameBoardPane.STACK_MIN_VISIBLE), stack.getLocation());

        // window shrinks: re-clamped into the smaller board
        pane.setSize(1000, 600);
        pane.doLayout();
        Rectangle b = stack.getBounds();
        Assert.assertEquals(1000 - GameBoardPane.STACK_MIN_VISIBLE, b.x);
        Assert.assertTrue(b.toString(), b.y >= 0 && b.y <= 600 - 200 - 70 - GameBoardPane.STACK_MIN_VISIBLE);
    }

    @Test
    public void test_DragHandleMovesStackAndIsNotFocusable() {
        JPanel stack = new JPanel(new java.awt.BorderLayout());
        JLabel handle = new JLabel("Stack");
        stack.add(handle, java.awt.BorderLayout.NORTH);
        GameBoardPane pane = stackPane(stack);
        pane.installStackDragHandle(handle);
        stack.doLayout();
        Assert.assertFalse(handle.isFocusable());

        Point start = stack.getLocation();
        long now = System.currentTimeMillis();
        handle.dispatchEvent(new MouseEvent(handle, MouseEvent.MOUSE_PRESSED, now, InputEvent.BUTTON1_DOWN_MASK, 10, 5, 1, false, MouseEvent.BUTTON1));
        handle.dispatchEvent(new MouseEvent(handle, MouseEvent.MOUSE_DRAGGED, now, InputEvent.BUTTON1_DOWN_MASK, 10 - 100, 5 + 30, 0, false, MouseEvent.NOBUTTON));
        handle.dispatchEvent(new MouseEvent(handle, MouseEvent.MOUSE_RELEASED, now, 0, 10 - 100, 5 + 30, 1, false, MouseEvent.BUTTON1));
        Assert.assertEquals(new Point(start.x - 100, start.y + 30), stack.getLocation());
    }

    @Test
    public void test_OverlayPaintsAboveHandPromptStackAndCorners() {
        // JLayeredPane: lower position in the layer = painted in front. Same add order as GamePanel.
        GameBoardPane pane = new GameBoardPane(new JPanel(new TableSeatLayoutManager()));
        JPanel hand = new JPanel();
        JPanel prompt = new JPanel();
        JPanel stack = new JPanel();
        pane.setHandDock(hand);
        pane.setPromptBar(prompt);
        pane.setStackPopup(stack);
        JPanel overlay = new JPanel();
        pane.addOverlay(overlay);
        JPanel corner = new JPanel();
        pane.addCornerComponent(corner, GameBoardPane.Corner.RIGHT_CENTER);

        Assert.assertEquals(JLayeredPane.PALETTE_LAYER.intValue(), pane.getLayer(overlay));
        Assert.assertEquals(0, pane.getPosition(overlay));
        Assert.assertTrue(pane.getPosition(overlay) < pane.getPosition(hand));
        Assert.assertTrue(pane.getPosition(overlay) < pane.getPosition(prompt));
        Assert.assertTrue(pane.getPosition(overlay) < pane.getPosition(stack));
        Assert.assertTrue("overlay above a corner component added later", pane.getPosition(overlay) < pane.getPosition(corner));

        // existing behavior kept: the stack pop-up (dragged down) slides under the prompt bar and hand
        Assert.assertTrue(pane.getPosition(stack) > pane.getPosition(hand));
        Assert.assertTrue(pane.getPosition(stack) > pane.getPosition(prompt));
    }

    // peek-style hand dock: visible part 115 px (5 margin + 110 card), headroom 90 px, dock 5 + 200 + 90 = 295 px
    private static final int PEEK_VISIBLE = 115;
    private static final int PEEK_HEADROOM = 90;
    private static final int PEEK_DOCK = 295;

    @Test
    public void test_PeekReservesOnlyTheVisiblePart() {
        int[][] sizes = {{1920, 1080}, {1280, 720}, {1024, 768}};
        for (int[] s : sizes) {
            GameBoardPane.BoardRects r = GameBoardPane.computeRects(s[0], s[1], 0.0,
                    new Dimension(Short.MAX_VALUE, PEEK_DOCK), new Dimension(Short.MAX_VALUE, 75),
                    new Dimension(Short.MAX_VALUE, 180), PEEK_VISIBLE, PEEK_HEADROOM);
            int visibleTop = s[1] - PEEK_VISIBLE;
            Assert.assertEquals("prompt right above the visible part", visibleTop, r.prompt.y + r.prompt.height);
            Assert.assertEquals("seats reserve only the visible part", PEEK_VISIBLE + 75, r.seatsReservedBottom);
            Assert.assertEquals("headroom above the visible part", visibleTop - PEEK_HEADROOM, r.hand.y);
            Assert.assertEquals(PEEK_DOCK, r.hand.height);
            Assert.assertTrue("whole cards exist below the board edge", r.hand.y + r.hand.height > s[1]);
            Assert.assertEquals(0, r.hand.x);
            Assert.assertEquals(s[0], r.hand.width);
            Assert.assertTrue("stack above prompt", r.stack.y + r.stack.height <= r.prompt.y);
        }
    }

    @Test
    public void test_PeekVisiblePartIsClamped() {
        GameBoardPane.BoardRects r = GameBoardPane.computeRects(1000, 400, 0.0,
                new Dimension(Short.MAX_VALUE, PEEK_DOCK), new Dimension(Short.MAX_VALUE, 75),
                new Dimension(Short.MAX_VALUE, 180), 5000, PEEK_HEADROOM);
        int visible = (int) Math.round(400 * GameBoardPane.HAND_MAX_HEIGHT_SHARE);
        Assert.assertEquals(visible + 75, r.seatsReservedBottom);
        Assert.assertEquals(400 - visible, r.prompt.y + r.prompt.height);
        Assert.assertEquals(400 - visible - PEEK_HEADROOM, r.hand.y);
    }

    private static GameBoardPane peekPane(TableSeatLayoutManager seats, JPanel hand, JPanel prompt, JPanel stack) {
        GameBoardPane pane = new GameBoardPane(new JPanel(seats));
        hand.setPreferredSize(new Dimension(Short.MAX_VALUE, PEEK_DOCK));
        prompt.setPreferredSize(new Dimension(Short.MAX_VALUE, 75));
        pane.setHandDock(hand);
        pane.setPromptBar(prompt);
        pane.setStackPopup(stack);
        pane.setHandPeek(PEEK_VISIBLE, PEEK_HEADROOM);
        pane.setSize(1920, 1080);
        pane.doLayout();
        return pane;
    }

    @Test
    public void test_PeekLayoutReservesVisiblePartForSeats() {
        TableSeatLayoutManager seats = new TableSeatLayoutManager();
        JPanel hand = new JPanel();
        JPanel prompt = new JPanel();
        GameBoardPane pane = peekPane(seats, hand, prompt, new JPanel());
        Assert.assertEquals(PEEK_VISIBLE + 75, seats.getReserved().bottom);
        Assert.assertEquals(1080 - PEEK_VISIBLE - 75, pane.getSeatsAreaHeight());
        Assert.assertEquals(1080 - PEEK_VISIBLE, prompt.getY() + prompt.getHeight());
        Assert.assertEquals(1080 - PEEK_VISIBLE - PEEK_HEADROOM, hand.getY());
        Assert.assertEquals(1080 - PEEK_VISIBLE - PEEK_HEADROOM + PEEK_DOCK, hand.getY() + hand.getHeight());

        // back to the default mode: the whole dock is reserved again
        pane.setHandPeek(0, 0);
        pane.doLayout();
        Assert.assertEquals(PEEK_DOCK + 75, seats.getReserved().bottom);
        Assert.assertEquals(1080 - PEEK_DOCK, hand.getY());
    }

    @Test
    public void test_PeekRaisedHandPaintsAbovePromptOnlyWhileRaised() {
        JPanel hand = new JPanel();
        JPanel prompt = new JPanel();
        JPanel stack = new JPanel();
        GameBoardPane pane = peekPane(new TableSeatLayoutManager(), hand, prompt, stack);
        JPanel overlay = new JPanel();
        pane.addOverlay(overlay);
        pane.addCornerComponent(new JPanel(), GameBoardPane.Corner.BOTTOM_LEFT);

        // at rest: the prompt bar is in front of the dock's transparent headroom (its buttons stay clickable)
        Assert.assertTrue(pane.getPosition(prompt) < pane.getPosition(hand));
        Assert.assertFalse(pane.isHandRaised());

        pane.setHandRaised(true);
        Assert.assertTrue(pane.isHandRaised());
        Assert.assertTrue("raised card above the prompt bar", pane.getPosition(hand) < pane.getPosition(prompt));
        Assert.assertTrue("free overlays stay above the raised hand", pane.getPosition(overlay) < pane.getPosition(hand));
        Assert.assertTrue("stack pop-up stays under both", pane.getPosition(stack) > pane.getPosition(prompt));

        pane.setHandRaised(false);
        Assert.assertTrue(pane.getPosition(prompt) < pane.getPosition(hand));
        Assert.assertTrue(pane.getPosition(overlay) < pane.getPosition(prompt));
        Assert.assertTrue(pane.getPosition(stack) > pane.getPosition(hand));

        // idempotent
        pane.setHandRaised(false);
        Assert.assertTrue(pane.getPosition(prompt) < pane.getPosition(hand));
        Assert.assertEquals(JLayeredPane.PALETTE_LAYER.intValue(), pane.getLayer(hand));
    }

    @Test
    public void test_HiddenHandDockReservesNothing() {
        // watching a game: no hand dock, so seats and prompt bar are laid out as if there were no hand
        for (boolean peek : new boolean[]{false, true}) {
            TableSeatLayoutManager seats = new TableSeatLayoutManager();
            JPanel hand = new JPanel();
            JPanel prompt = new JPanel();
            GameBoardPane pane = peekPane(seats, hand, prompt, new JPanel());
            if (!peek) {
                pane.setHandPeek(0, 0);
            }
            hand.setVisible(false);
            pane.doLayout();
            Assert.assertEquals("peek=" + peek, 75, seats.getReserved().bottom);
            Assert.assertEquals(1080 - 75, pane.getSeatsAreaHeight());
            Assert.assertEquals("prompt at the bottom edge", 1080, prompt.getY() + prompt.getHeight());

            hand.setVisible(true);
            pane.doLayout();
            Assert.assertEquals((peek ? PEEK_VISIBLE : PEEK_DOCK) + 75, seats.getReserved().bottom);
        }
    }

    @Test
    public void test_HandDockVisibilityChangeRelaysOut() {
        GameBoardPane pane = new GameBoardPane(new JPanel(new TableSeatLayoutManager()));
        JPanel hand = new JPanel();
        pane.setHandDock(hand);
        Assert.assertEquals(1, java.util.Arrays.stream(hand.getComponentListeners())
                .filter(l -> l.getClass().getName().startsWith(GameBoardPane.class.getName())).count());
        // replacing the dock removes the listener from the old one
        pane.setHandDock(new JPanel());
        Assert.assertEquals(0, java.util.Arrays.stream(hand.getComponentListeners())
                .filter(l -> l.getClass().getName().startsWith(GameBoardPane.class.getName())).count());
    }

    @Test
    public void test_DefaultModeKeepsZOrderWhenRaised() {
        // without peek nothing overlaps, so the existing order (hand added first = in front) is kept
        GameBoardPane pane = new GameBoardPane(new JPanel(new TableSeatLayoutManager()));
        JPanel hand = new JPanel();
        JPanel prompt = new JPanel();
        pane.setHandDock(hand);
        pane.setPromptBar(prompt);
        int handPos = pane.getPosition(hand);
        int promptPos = pane.getPosition(prompt);
        pane.setHandRaised(true);
        pane.setHandRaised(false);
        Assert.assertEquals(handPos, pane.getPosition(hand));
        Assert.assertEquals(promptPos, pane.getPosition(prompt));
    }

    /**
     * Same search as Swing's lightweight mouse dispatch (Container.getMouseEventTarget): front-most child first,
     * depth first, the first visible component containing the point that has a mouse listener gets the event.
     * A component without listeners is skipped, so the event falls through to the siblings behind it.
     */
    private static Component mouseTarget(Container parent, int x, int y) {
        for (Component child : parent.getComponents()) { // index 0 = front
            if (!child.isVisible() || !child.contains(x - child.getX(), y - child.getY())) {
                continue;
            }
            if (child instanceof Container) {
                Component deeper = mouseTarget((Container) child, x - child.getX(), y - child.getY());
                if (deeper != null) {
                    return deeper;
                }
            }
            if (child.getMouseListeners().length > 0) {
                return child;
            }
        }
        return null;
    }

    @Test
    public void test_OverlayBlocksMouseFallThroughToSeats() {
        JPanel board = new JPanel(null);
        JPanel seat = new JPanel();
        seat.addMouseListener(new MouseAdapter() {
        }); // a permanent under the overlay
        seat.setBounds(0, 0, 800, 600);
        board.add(seat);
        GameBoardPane pane = new GameBoardPane(board);
        pane.setSize(800, 600);
        board.setBounds(0, 0, 800, 600);

        JPanel overlay = new JPanel(new java.awt.BorderLayout());
        overlay.add(new JLabel("Skip to..."), java.awt.BorderLayout.NORTH); // label without listeners
        overlay.setBounds(100, 100, 300, 200);
        pane.addOverlay(overlay);
        overlay.doLayout();

        // without the blocker: the click on the overlay's label/background reaches the seat behind it
        Assert.assertSame(seat, mouseTarget(pane, 150, 105));
        Assert.assertSame(seat, mouseTarget(pane, 250, 250));

        GameBoardPane.blockMouseFallThrough(overlay);
        Assert.assertTrue(overlay.getMouseListeners().length > 0);
        Assert.assertTrue(overlay.getMouseMotionListeners().length > 0);
        Assert.assertTrue(overlay.getMouseWheelListeners().length > 0);
        Assert.assertSame(overlay, mouseTarget(pane, 150, 105));
        Assert.assertSame(overlay, mouseTarget(pane, 250, 250));
        // outside the overlay the seat still gets its events
        Assert.assertSame(seat, mouseTarget(pane, 600, 500));

        // a child with its own listener (button, text, card) still gets its events first
        JButton button = new JButton("Next turn");
        overlay.add(button, java.awt.BorderLayout.CENTER);
        overlay.doLayout();
        Point inButton = SwingUtilities.convertPoint(button, 5, 5, pane);
        Assert.assertSame(button, mouseTarget(pane, inButton.x, inButton.y));
    }

    private static JPanel sized(int w, int h) {
        JPanel p = new JPanel();
        p.setPreferredSize(new Dimension(w, h));
        return p;
    }

    @Test
    public void test_CornerKeepOutWidths() {
        java.util.Map<JPanel, GameBoardPane.Corner> corners = new java.util.LinkedHashMap<>();
        Assert.assertEquals(new Insets(0, 0, 0, 0), GameBoardPane.cornerKeepOut(corners));
        corners.put(sized(44, 44), GameBoardPane.Corner.TOP_LEFT);
        corners.put(sized(50, 44), GameBoardPane.Corner.BOTTOM_LEFT);
        corners.put(sized(44, 44), GameBoardPane.Corner.BOTTOM_RIGHT);
        corners.put(sized(84, 84), GameBoardPane.Corner.RIGHT_CENTER);
        Insets keepOut = GameBoardPane.cornerKeepOut(corners);
        Assert.assertEquals(50 + 2 * GameBoardPane.CORNER_MARGIN, keepOut.left);
        Assert.assertEquals(84 + 2 * GameBoardPane.CORNER_MARGIN, keepOut.right);
        Assert.assertEquals(0, keepOut.top);
        Assert.assertEquals(0, keepOut.bottom);
    }

    @Test
    public void test_SeatsDoNotIntersectCornerComponents() {
        int[][] sizes = {{1586, 832}, {1906, 1042}, {1280, 720}};
        for (int[] size : sizes) {
            for (int seatCount = 2; seatCount <= 5; seatCount++) {
                TableSeatLayoutManager seatLayout = new TableSeatLayoutManager();
                JPanel board = new JPanel(seatLayout);
                for (int i = 0; i < seatCount; i++) {
                    board.add(new JPanel(), Integer.valueOf(i));
                }
                GameBoardPane pane = new GameBoardPane(board);
                pane.setHandDock(sized(100, 200));
                pane.setPromptBar(sized(100, 75));
                JPanel badge = sized(84, 84);
                pane.addCornerComponent(sized(44, 44), GameBoardPane.Corner.TOP_LEFT);
                pane.addCornerComponent(sized(44, 44), GameBoardPane.Corner.BOTTOM_LEFT);
                pane.addCornerComponent(sized(44, 44), GameBoardPane.Corner.BOTTOM_RIGHT);
                pane.addCornerComponent(badge, GameBoardPane.Corner.RIGHT_CENTER);
                pane.setSize(size[0], size[1]);
                pane.doLayout();
                Assert.assertEquals(44 + 2 * GameBoardPane.CORNER_MARGIN, seatLayout.getReserved().left);
                Assert.assertEquals(84 + 2 * GameBoardPane.CORNER_MARGIN, seatLayout.getReserved().right);
                for (Component seat : board.getComponents()) {
                    Rectangle seatBounds = seat.getBounds(); // board is at (0,0) in the pane
                    Assert.assertTrue("seat has a size", seatBounds.width > 0 && seatBounds.height > 0);
                    for (Component corner : pane.getCornerComponents()) {
                        Assert.assertFalse(size[0] + "x" + size[1] + " n=" + seatCount + " seat " + seatBounds
                                        + " intersects corner " + corner.getBounds(),
                                seatBounds.intersects(corner.getBounds()));
                    }
                }
                Assert.assertEquals("corner y positions unchanged",
                        (pane.getSeatsAreaHeight() - 84) / 2, badge.getY());
            }
        }
    }
}
