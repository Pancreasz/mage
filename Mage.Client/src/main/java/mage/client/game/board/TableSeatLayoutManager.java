package mage.client.game.board;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager2;
import java.awt.Rectangle;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lays out seat components with {@link TableSeatLayout}.
 * Add components with an Integer seat index constraint: 0 = local player, 1..n-1 = opponents in turn order.
 * The seat count is the highest index + 1, so a player who left keeps their seat as long as their panel stays.
 */
public class TableSeatLayoutManager implements LayoutManager2 {

    private final Map<Component, Integer> seatIndexes = new HashMap<>();
    private Insets reserved = new Insets(0, 0, 0, 0);

    public void setReserved(Insets reserved) {
        this.reserved = reserved == null ? new Insets(0, 0, 0, 0) : (Insets) reserved.clone();
    }

    public Insets getReserved() {
        return (Insets) reserved.clone();
    }

    @Override
    public void addLayoutComponent(Component comp, Object constraints) {
        if (!(constraints instanceof Integer)) {
            throw new IllegalArgumentException("TableSeatLayoutManager needs an Integer seat index constraint");
        }
        seatIndexes.put(comp, (Integer) constraints);
    }

    @Override
    public void addLayoutComponent(String name, Component comp) {
        throw new IllegalArgumentException("TableSeatLayoutManager needs an Integer seat index constraint");
    }

    @Override
    public void removeLayoutComponent(Component comp) {
        seatIndexes.remove(comp);
    }

    @Override
    public void layoutContainer(Container parent) {
        synchronized (parent.getTreeLock()) {
            int seatCount = 0;
            for (Component c : parent.getComponents()) {
                Integer index = seatIndexes.get(c);
                if (index != null) {
                    seatCount = Math.max(seatCount, index + 1);
                }
            }
            List<Rectangle> seats = TableSeatLayout.compute(parent.getWidth(), parent.getHeight(), seatCount, reserved);
            for (Component c : parent.getComponents()) {
                Integer index = seatIndexes.get(c);
                if (index != null && index < seats.size()) {
                    c.setBounds(seats.get(index));
                }
            }
        }
    }

    @Override
    public Dimension preferredLayoutSize(Container parent) {
        return new Dimension(0, 0);
    }

    @Override
    public Dimension minimumLayoutSize(Container parent) {
        return new Dimension(0, 0);
    }

    @Override
    public Dimension maximumLayoutSize(Container target) {
        return new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE);
    }

    @Override
    public float getLayoutAlignmentX(Container target) {
        return 0.5f;
    }

    @Override
    public float getLayoutAlignmentY(Container target) {
        return 0.5f;
    }

    @Override
    public void invalidateLayout(Container target) {
        // no cached state
    }
}
