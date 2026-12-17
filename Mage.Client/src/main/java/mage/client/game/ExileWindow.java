package mage.client.game;

import mage.client.MageFrame;
import mage.client.cards.BigCard;
import mage.client.cards.Cards;
import mage.client.components.MageDesktopIconifySupport;
import mage.client.dialog.MageDialog;
import mage.client.dialog.PreferencesDialog;
import mage.client.game.board.ExileWindowLayout;
import mage.client.util.GUISizeHelper;
import mage.view.ExileView;
import org.apache.log4j.Logger;
import org.mage.plugins.card.utils.impl.ImageManagerImpl;

import javax.swing.*;
import javax.swing.event.InternalFrameAdapter;
import javax.swing.event.InternalFrameEvent;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.beans.PropertyVetoException;
import java.util.*;
import java.util.List;

/**
 * Game GUI: one window for all exile zones (replaces the stock window per exile zone). Every zone is a labelled
 * row of cards ("Exile", "Hideaway (Cemetery Tampering)", ...), the window scrolls when the rows don't fit.
 * <p>
 * It opens by itself when cards are added to exile (so cards you may play from exile are not missed), can be
 * closed or minimized, and remembers its position and size (KEY_EXILE_WINDOW_BOUNDS).
 */
public class ExileWindow extends MageDialog implements MageDesktopIconifySupport {

    private static final Logger LOGGER = Logger.getLogger(ExileWindow.class);

    private static final String KEY_EXILE_WINDOW_BOUNDS = "gameExileWindowBounds"; // "x,y,width,height"
    private static final double CARD_SCALE = 1.3; // bigger than the stock "other zones" cards
    private static final int ROW_PADDING = 8;
    private static final int SAVE_DELAY_MS = 500;

    private final JPanel rows = new JPanel();
    private final JScrollPane scroll;
    private final Map<UUID, Row> rowsByZone = new LinkedHashMap<>();
    private int lastTotal = 0;
    private boolean positioned = false;
    private boolean hiddenByDeactivate = false;
    private final javax.swing.Timer saveTimer;

    private static final class Row {
        final JPanel panel = new JPanel(new BorderLayout());
        final JLabel title = new JLabel();
        final JPanel cardsHolder = new JPanel(new BorderLayout());
        final Cards cards = new Cards();
    }

    public ExileWindow() {
        setModal(false);
        setTitle("Exile");
        setTitelBarToolTip("Exile");
        setFrameIcon(new ImageIcon(ImageManagerImpl.instance.getExileImage()));
        setIconifiable(true);
        setResizable(true);
        setClosable(true);
        setDefaultCloseOperation(HIDE_ON_CLOSE);
        addInternalFrameListener(new InternalFrameAdapter() {
            @Override
            public void internalFrameClosing(InternalFrameEvent e) {
                hideDialog();
            }
        });

        rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
        rows.setOpaque(false);
        JPanel top = new JPanel(new BorderLayout()); // rows at the top, free space below
        top.setOpaque(false);
        top.add(rows, BorderLayout.NORTH);
        scroll = new JScrollPane(top, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(scroll, BorderLayout.CENTER);

        // remember the spot the user moved/resized the window to
        saveTimer = new javax.swing.Timer(SAVE_DELAY_MS, e -> saveBounds());
        saveTimer.setRepeats(false);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentMoved(ComponentEvent e) {
                scheduleSave();
            }

            @Override
            public void componentResized(ComponentEvent e) {
                scheduleSave();
            }
        });
        changeGUISize();
    }

    /**
     * Shows the game's exile zones. Opens the window when exile got more cards than before, hides it when exile
     * is empty.
     */
    public void update(List<ExileView> exiles, BigCard bigCard, UUID gameId) {
        Set<UUID> seen = new HashSet<>();
        int total = 0;
        int index = 0;
        for (ExileView exile : exiles) {
            seen.add(exile.getId());
            Row row = rowsByZone.computeIfAbsent(exile.getId(), id -> createRow());
            // keep the server's zone order
            if (rows.getComponentZOrder(row.panel) != index) {
                rows.remove(row.panel);
                rows.add(row.panel, index);
            }
            index++;
            row.cards.loadCards(exile, bigCard, gameId, true);
            row.title.setText(exile.getName() + " (" + exile.size() + ")");
            row.panel.setVisible(!exile.isEmpty());
            total += exile.size();
        }
        for (Iterator<Map.Entry<UUID, Row>> it = rowsByZone.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Row> entry = it.next();
            if (!seen.contains(entry.getKey())) {
                entry.getValue().cards.cleanUp();
                rows.remove(entry.getValue().panel);
                it.remove();
            }
        }
        String title = "Exile (" + total + ")";
        setTitle(title);
        setTitelBarToolTip(title);
        rows.revalidate();
        rows.repaint();

        if (total == 0) {
            hideDialog();
        } else if (total > lastTotal) {
            // new cards in exile: show them (also after the window was closed or minimized)
            showWindow();
        }
        lastTotal = total;
    }

    private Row createRow() {
        Row row = new Row();
        row.panel.setOpaque(false);
        row.panel.setBorder(BorderFactory.createEmptyBorder(ROW_PADDING / 2, ROW_PADDING, ROW_PADDING / 2, ROW_PADDING));
        row.title.setBorder(BorderFactory.createEmptyBorder(0, 2, 2, 0));
        row.cardsHolder.setOpaque(false);
        row.cardsHolder.add(row.cards, BorderLayout.CENTER);
        row.panel.add(row.title, BorderLayout.NORTH);
        row.panel.add(row.cardsHolder, BorderLayout.CENTER);
        sizeRow(row);
        return row;
    }

    private static Dimension cardDimension() {
        Dimension base = GUISizeHelper.otherZonesCardDimension;
        return new Dimension((int) Math.round(base.width * CARD_SCALE), (int) Math.round(base.height * CARD_SCALE));
    }

    private static void sizeRow(Row row) {
        Dimension card = cardDimension();
        row.cards.setCardDimension(card);
        row.cards.changeGUISize();
        // one row of cards plus its horizontal scroll bar
        int height = card.height + GUISizeHelper.scrollBarSize + ROW_PADDING;
        row.cardsHolder.setPreferredSize(new Dimension(card.width, height));
        row.cardsHolder.setMinimumSize(new Dimension(0, height));
        row.panel.setMaximumSize(new Dimension(Short.MAX_VALUE, height + row.title.getPreferredSize().height + ROW_PADDING));
    }

    @Override
    public void changeGUISize() {
        for (Row row : rowsByZone.values()) {
            sizeRow(row);
        }
        rows.revalidate();
        validate();
        repaint();
    }

    private void showWindow() {
        if (!positioned) {
            positionFirstTime();
        }
        show();
        try {
            setIcon(false); // minimized: open it again
        } catch (PropertyVetoException ex) {
            LOGGER.error(null, ex);
        }
    }

    private void positionFirstTime() {
        Dimension desktop = MageFrame.getDesktop().getSize();
        Rectangle saved = loadBounds();
        Rectangle bounds;
        if (saved != null) {
            bounds = ExileWindowLayout.keepOnDesktop(saved, desktop.width, desktop.height);
        } else {
            Insets frame = getInsets();
            int chromeW = frame.left + frame.right + GUISizeHelper.scrollBarSize;
            int chromeH = frame.top + frame.bottom;
            int needW = 0;
            int needH = 0;
            for (Row row : rowsByZone.values()) {
                if (row.panel.isVisible()) {
                    Dimension size = row.panel.getPreferredSize();
                    needW = Math.max(needW, Math.max(size.width, row.cards.getPreferredSize().width));
                    needH += size.height;
                }
            }
            bounds = ExileWindowLayout.defaultBounds(desktop.width, desktop.height, needW + chromeW, needH + chromeH);
        }
        setBounds(bounds);
        positioned = true;
        saveTimer.stop(); // the first spot is not a user choice
    }

    private void scheduleSave() {
        if (positioned && isVisible() && !isIcon()) {
            saveTimer.restart();
        }
    }

    private void saveBounds() {
        Rectangle b = getBounds();
        PreferencesDialog.saveValue(KEY_EXILE_WINDOW_BOUNDS, b.x + "," + b.y + "," + b.width + "," + b.height);
    }

    private static Rectangle loadBounds() {
        String[] parts = PreferencesDialog.getCachedValue(KEY_EXILE_WINDOW_BOUNDS, "").split(",");
        if (parts.length != 4) {
            return null;
        }
        try {
            return new Rectangle(Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim()),
                    Integer.parseInt(parts[2].trim()), Integer.parseInt(parts[3].trim()));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Gear menu "Show exile": opens the window again after it was closed (nothing to show when exile is empty)
     */
    public void showIfNotEmpty() {
        if (lastTotal > 0) {
            showWindow();
        }
    }

    /**
     * Game tab hidden (another tab/pane shown): hide the window, remember whether it was open
     */
    public void onDeactivated() {
        hiddenByDeactivate = isVisible();
        hideDialog();
    }

    /**
     * Game tab shown again: reopen the window if it was open before
     */
    public void onActivated() {
        if (hiddenByDeactivate && lastTotal > 0) {
            show();
        }
        hiddenByDeactivate = false;
    }

    public void cleanUp() {
        saveTimer.stop();
        for (Row row : rowsByZone.values()) {
            row.cards.cleanUp();
        }
    }
}
