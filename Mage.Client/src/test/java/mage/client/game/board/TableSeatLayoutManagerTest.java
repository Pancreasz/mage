package mage.client.game.board;

import org.junit.Assert;
import org.junit.Test;

import javax.swing.JPanel;
import java.awt.Insets;
import java.awt.Rectangle;
import java.util.List;

public class TableSeatLayoutManagerTest {

    @Test
    public void test_ComponentsGetSeatBounds() {
        TableSeatLayoutManager manager = new TableSeatLayoutManager();
        manager.setReserved(new Insets(0, 0, 200, 0));
        JPanel board = new JPanel(manager);
        JPanel[] seats = new JPanel[4];
        for (int i = 0; i < seats.length; i++) {
            seats[i] = new JPanel();
            board.add(seats[i], Integer.valueOf(i));
        }
        board.setSize(1600, 900);
        board.doLayout();

        List<Rectangle> expected = TableSeatLayout.compute(1600, 900, 4, new Insets(0, 0, 200, 0));
        for (int i = 0; i < seats.length; i++) {
            Assert.assertEquals("seat " + i, expected.get(i), seats[i].getBounds());
        }
    }

    @Test
    public void test_SeatCountComesFromHighestIndex() {
        TableSeatLayoutManager manager = new TableSeatLayoutManager();
        JPanel board = new JPanel(manager);
        JPanel me = new JPanel();
        JPanel opponent = new JPanel();
        board.add(opponent, Integer.valueOf(1)); // order of adding must not matter
        board.add(me, Integer.valueOf(0));
        board.setSize(1000, 800);
        board.doLayout();
        List<Rectangle> expected = TableSeatLayout.compute(1000, 800, 2, null);
        Assert.assertEquals(expected.get(0), me.getBounds());
        Assert.assertEquals(expected.get(1), opponent.getBounds());
    }

    @Test(expected = IllegalArgumentException.class)
    public void test_SeatIndexRequired() {
        new JPanel(new TableSeatLayoutManager()).add(new JPanel(), "not a seat");
    }

    @Test
    public void test_ReservedIsCopied() {
        TableSeatLayoutManager manager = new TableSeatLayoutManager();
        Insets insets = new Insets(1, 2, 3, 4);
        manager.setReserved(insets);
        insets.bottom = 99;
        Assert.assertEquals(3, manager.getReserved().bottom);
    }
}
