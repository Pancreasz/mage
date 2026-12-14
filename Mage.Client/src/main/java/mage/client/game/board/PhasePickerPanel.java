package mage.client.game.board;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Pop-up list of skip actions. Each button calls back with its action; GamePanel runs the same handler as the F-key.
 */
public class PhasePickerPanel extends JPanel {

    static final Color FALLBACK_ACCENT = new Color(0x4c8dff);
    static final Color ACTIVE_FOREGROUND = Color.WHITE;

    private final Map<PhasePickerAction, JButton> buttons = new EnumMap<>(PhasePickerAction.class);
    private PhasePickerAction active;

    public PhasePickerPanel(Consumer<PhasePickerAction> onPick) {
        super(new BorderLayout(0, 8));
        setBackground(UIManager.getColor("Panel.background"));
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")),
                BorderFactory.createEmptyBorder(10, 12, 12, 12)));
        add(new JLabel("Skip to..."), BorderLayout.NORTH);
        JPanel list = new JPanel(new GridLayout(0, 1, 0, 6));
        list.setOpaque(false);
        for (PhasePickerAction action : PhasePickerAction.values()) {
            JButton button = new JButton(action.getLabel() + "   (" + action.getHotkeyText() + ")");
            button.setFocusable(false);
            button.addActionListener(e -> onPick.accept(action));
            buttons.put(action, button);
            list.add(button);
        }
        add(list, BorderLayout.CENTER);
        setFocusable(false);
    }

    /**
     * Highlights the skip that is currently active (or none): accent background with white text. The other buttons
     * get the look-and-feel button colors back. (Not null: a null background inherits the parent's color, which
     * FlatLaf then paints as a custom background.)
     */
    public void setActive(PhasePickerAction activeOrNull) {
        active = activeOrNull;
        Color accent = accentColor();
        buttons.forEach((action, button) -> {
            boolean on = action == activeOrNull;
            button.setBackground(on ? accent : UIManager.getColor("Button.background"));
            button.setForeground(on ? ACTIVE_FOREGROUND : UIManager.getColor("Button.foreground"));
        });
        repaint();
    }

    PhasePickerAction getActive() {
        return active;
    }

    JButton getButton(PhasePickerAction action) {
        return buttons.get(action);
    }

    /**
     * Theme accent as a plain Color: FlatLaf ignores UIResource colors set on a button (treats them as its own).
     */
    static Color accentColor() {
        Color c = UIManager.getColor("Component.focusColor");
        return c == null ? FALLBACK_ACCENT : new Color(c.getRGB(), true);
    }
}
