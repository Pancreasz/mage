package mage.client.game;

import mage.client.MageFrame;
import mage.client.SessionHandler;
import mage.client.cards.BigCard;
import mage.client.components.HoverButton;
import mage.client.components.MageRoundPane;
import mage.client.components.ext.dlg.DialogManager;
import mage.client.dialog.PreferencesDialog;
import mage.client.game.board.PlaymatLayout;
import mage.client.util.CardsViewUtil;
import mage.client.util.GUISizeHelper;
import mage.client.util.ImageHelper;
import mage.client.util.gui.BufferedImageBuilder;
import mage.client.util.gui.countryBox.CountryUtil;
import mage.components.ImagePanel;
import mage.components.ImagePanelStyle;
import mage.constants.CardType;
import mage.constants.ManaType;
import mage.designations.DesignationType;
import mage.util.DebugUtil;
import mage.utils.timer.PriorityTimer;
import mage.view.*;
import org.mage.card.arcane.ManaSymbols;

import javax.swing.*;
import javax.swing.GroupLayout.Alignment;
import javax.swing.LayoutStyle.ComponentPlacement;
import javax.swing.border.Border;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.*;

import static mage.constants.Constants.*;

/**
 * Game GUI: player panel with avatar and icons
 * <p>
 * Lifecycle:
 * - create and put to parent panel
 * - init by static data like player info
 * - update by dynamic data like timer and game view data
 * <p>
 * Warning, it un-support GUI or fonts settings in real time, so must re-create it
 *
 * @author nantuko, JayDi85, Susucr
 */
public class PlayerPanelExt extends javax.swing.JPanel {

    // TODO: *.form file was lost, panel must be reworks in designer:
    //  - new form file useless cause player panel must support gui scale (see sizeMod) - it can be done by dynamic components creating only
    //  - so it must migrate to new flow/box layout and runtime creating (current code uses "magic" GroupLayout from NetBeans GUI designer)
    private UUID playerId;
    private UUID gameId;
    private PlayerView player;
    private boolean isMe;

    private BigCard bigCard;

    private static final String DEFAULT_AVATAR_PATH = "/avatars/" + DEFAULT_AVATAR_ID + ".jpg";

    private static final int PANEL_WIDTH = 94;
    private static final int PANEL_HEIGHT = 270; // full mode (with avatar image)
    private static final int PANEL_HEIGHT_SMALL = 218; // small mode (with avatar button) // TODO: no need in small mode after GUI scale added
    private static final int PANEL_HEIGHT_EXTRA_FOR_ME = 25; // hints button

    private Border GREEN_BORDER;
    private Border RED_BORDER;
    private Border YELLOW_BORDER;
    private Border EMPTY_BORDER;

    float guiScaleMod = 1.0f;

    private Color activeValueColor = new Color(244, 9, 47);
    private Font fontValuesZero;
    private Font fontValuesNonZero;

    private int avatarId = -1;
    private String flagName;
    private String basicTooltipText;
    private static final Map<UUID, Integer> playerLives = new HashMap<>();

    private final Font defaultFont;

    private PriorityTimer timer;

    public PlayerPanelExt() {
        this(1.0f);
    }

    public PlayerPanelExt(float guiScaleMod) {
        // save default font cause panel can be recreated manually
        this.defaultFont = this.getFont();

        createAllComponents(guiScaleMod);
    }

    /**
     * Refresh full panel's components due actual GUI settings
     */
    public void fullRefresh(float guiScaleMod) {
        // playmat mode: the old components are thrown away, so forget them and re-apply the mode to the new ones
        boolean wasPlaymatMode = this.playmatMode;
        this.playmatMode = false;
        this.playmatMoves.clear();
        for (Component c : this.playmatClickForwarded) {
            c.removeMouseListener(this.playmatBlockClick);
        }
        this.playmatClickForwarded.clear();
        this.cleanUp();
        this.removeAll();
        // the mana maps are filled by initComponents(); without this they keep the old labels and buttons
        this.manaLabels.clear();
        this.manaButtons.clear();
        this.createAllComponents(guiScaleMod);
        if (wasPlaymatMode) {
            setPlaymatMode(true);
        }
        this.invalidate();
    }

    public void createAllComponents(float guiScaleMod) {
        this.guiScaleMod = guiScaleMod;
        this.setFont(this.defaultFont.deriveFont(sizeMod(this.defaultFont.getSize2D())));
        this.fontValuesZero = this.getFont().deriveFont(Font.PLAIN);
        this.fontValuesNonZero = this.getFont().deriveFont(Font.BOLD);
        this.GREEN_BORDER = new LineBorder(Color.green, sizeMod(3));
        this.RED_BORDER = new LineBorder(Color.red, sizeMod(2));
        this.YELLOW_BORDER = new LineBorder(Color.yellow, sizeMod(3));
        this.EMPTY_BORDER = BorderFactory.createEmptyBorder(0, 0, 0, 0);

        setPreferredSize(new Dimension(sizeMod(PANEL_WIDTH), sizeMod(PANEL_HEIGHT)));
        initComponents();
        setGUISize();
    }

    private int sizeMod(int value) {
        return GUISizeHelper.guiSizeScale(value, this.guiScaleMod);
    }

    private float sizeMod(float value) {
        return GUISizeHelper.guiSizeScale(value, this.guiScaleMod);
    }

    public void init(UUID gameId, UUID playerId, boolean controlled, BigCard bigCard, int priorityTime) {
        this.gameId = gameId;
        this.playerId = playerId;
        this.bigCard = bigCard;
        this.isMe = controlled;
        cheat.setVisible(SessionHandler.isTestMode() && this.isMe);
        cheat.setFocusable(false);
        toolHintsHelper.setVisible(this.isMe);
        toolHintsHelper.setFocusable(false);
        flagName = null;
        avatarId = -1;
        if (priorityTime > 0 && priorityTime != Integer.MAX_VALUE) {
            long delay = 1000L;

            timer = new PriorityTimer(priorityTime, delay, () -> {
                // do nothing
            });
            final PriorityTimer pt = timer;
            timer.setTaskOnTick(() -> {
                int priorityTimeValue = pt.getCount() + pt.getBufferCount();
                String text = getPriorityTimeLeftString(priorityTimeValue);
                // Set timer text colors (note, if you change it here, change it in update() as well)
                final Color textColor;  // use default in HoverButton
                final Color foregroundColor;
                if (pt.getBufferCount() > 0) {
                    textColor = Color.GREEN;
                    foregroundColor = Color.GREEN.darker().darker();
                } else if (pt.getCount() < 300) { // visual indication for under 5 minutes
                    textColor = Color.RED;
                    foregroundColor = Color.RED.darker().darker();
                } else {
                    textColor = null;
                    foregroundColor = Color.BLACK;
                }

                SwingUtilities.invokeLater(() -> {
                    PlayerPanelExt.this.avatar.setTopText(text);
                    PlayerPanelExt.this.avatar.setTopTextColor(textColor);
                    PlayerPanelExt.this.timerLabel.setText(text);
                    PlayerPanelExt.this.setTimerLabelForeground(textColor, foregroundColor);
                    PlayerPanelExt.this.avatar.repaint();
                });
            });
            timer.init(gameId);
        }
    }

    public void cleanUp() {
        if (timer != null) {
            this.timer.cancel();
        }
    }

    public void changeGUISize() {
        setGUISize();
    }

    private void setGUISize() {

    }

    private void setTextForLabel(String category, JLabel label, JComponent relatedComponent, int amount, boolean alwaysBlack) {
        setTextForLabel(category, label, relatedComponent, amount, alwaysBlack, Color.BLACK);
    }

    private void setTextForLabel(String category, JLabel label, JComponent relatedComponent, int amount, boolean alwaysBlack, Color fontColor) {
        label.setText(Integer.toString(amount));
        label.setToolTipText(category + ": " + amount);
        if (relatedComponent != null) {
            relatedComponent.setToolTipText(category + ": " + amount);
        }

        if (amount != 0 || alwaysBlack) {
            label.setForeground(fontColor);
            label.setFont(fontValuesNonZero);
        } else {
            label.setForeground(new Color(100, 100, 100));
            label.setFont(fontValuesZero);
        }
    }

    private boolean isCardsPlayable(Collection<CardView> cards, GameView gameView, Set<UUID> possibleTargets) {
        if (cards == null || gameView == null) {
            return false;
        }

        // can play
        if (gameView.getCanPlayObjects() != null && !gameView.getCanPlayObjects().isEmpty()) {
            for (CardView card : cards) {
                if (gameView.getCanPlayObjects().containsObject(card.getId())) {
                    return true;
                }
            }
        }

        // can select
        if (possibleTargets != null && !possibleTargets.isEmpty()) {
            for (CardView card : cards) {
                if (possibleTargets.contains(card.getId())) {
                    return true;
                }
            }
        }

        return false;
    }

    // Not the most optimized, but we just query a few counterName here.
    // More optimized would use a Map<String, CounterView>
    private static int counterOfName(PlayerView player, String name) {
        return player
                .getCounters()
                .stream()
                .filter(counter -> counter.getName().equals(name))
                .map(CounterView::getCount)
                .findFirst()
                .orElse(0);
    }

    public void update(GameView game, PlayerView player, Set<UUID> possibleTargets, Set<UUID> chosenTargets) {
        this.player = player;
        int pastLife = player.getLife();
        if (playerLives != null) {
            if (playerLives.containsKey(player.getPlayerId())) {
                pastLife = playerLives.get(player.getPlayerId());
            }
            playerLives.put(player.getPlayerId(), player.getLife());
        }
        int playerLife = player.getLife();

        boolean displayLife = "true".equals(MageFrame.getPreferences().get(PreferencesDialog.KEY_DISPLAY_LIVE_ON_AVATAR, "true"));
        avatar.setCenterText(displayLife ? String.valueOf(playerLife) : null);

        if (displayLife) {
            if (playerLife != pastLife) {
                if (playerLife > pastLife) {
                    avatar.gainLifeDisplay();
                } else {
                    avatar.loseLifeDisplay();
                }
            } else {
                avatar.stopLifeDisplay();
            }
        }

        updateAvatar();

        if (playerLife > 99) {
            Font font = lifeLabel.getFont();
            font = font.deriveFont(sizeMod(9f));
            lifeLabel.setFont(font);
            changedFontLife = true;
        } else if (changedFontLife) {
            Font font = lifeLabel.getFont();
            font = font.deriveFont(sizeMod(12f));
            lifeLabel.setFont(font);
            changedFontLife = false;
        }
        setTextForLabel("life", lifeLabel, life, playerLife, false, PreferencesDialog.getCurrentTheme().getTextColor());
        setTextForLabel("poison", poisonLabel, poison, counterOfName(player, "poison"), false, PreferencesDialog.getCurrentTheme().getTextColor());
        setTextForLabel("energy", energyLabel, energy, counterOfName(player, "energy"), false, PreferencesDialog.getCurrentTheme().getTextColor());
        setTextForLabel("experience", experienceLabel, experience, counterOfName(player, "experience"), false, PreferencesDialog.getCurrentTheme().getTextColor());
        setTextForLabel("rad", radLabel, rad, counterOfName(player, "rad"), false, PreferencesDialog.getCurrentTheme().getTextColor());
        setTextForLabel("ticket", ticketLabel, ticket, counterOfName(player, "ticket"), false, PreferencesDialog.getCurrentTheme().getTextColor());
        setTextForLabel("hand zone", handLabel, hand, player.getHandCount(), false, PreferencesDialog.getCurrentTheme().getTextColor());
        int libraryCards = player.getLibraryCount();
        if (libraryCards > 99) {
            Font font = libraryLabel.getFont();
            font = font.deriveFont(sizeMod(9f));
            libraryLabel.setFont(font);
            changedFontLibrary = true;
        } else if (changedFontLibrary) {
            Font font = libraryLabel.getFont();
            font = font.deriveFont(sizeMod(12f));
            libraryLabel.setFont(font);
            changedFontLibrary = false;
        }
        setTextForLabel("library zone", libraryLabel, library, libraryCards, false, PreferencesDialog.getCurrentTheme().getTextColor());

        int graveCards = player.getGraveyard().size();
        if (graveCards > 99) {
            if (!changedFontGrave) {
                Font font = graveLabel.getFont();
                font = font.deriveFont(sizeMod(9f));
                graveLabel.setFont(font);
                changedFontGrave = true;
            }
        } else if (changedFontGrave) {
            Font font = lifeLabel.getFont();
            font = font.deriveFont(sizeMod(12f));
            graveLabel.setFont(font);
            changedFontGrave = false;
        }

        Color graveColor = isCardsPlayable(player.getGraveyard().values(), game, possibleTargets) ? activeValueColor : PreferencesDialog.getCurrentTheme().getTextColor();
        setTextForLabel("graveyard zone", graveLabel, grave, graveCards, false, graveColor);
        graveLabel.setToolTipText("Card Types: " + qtyCardTypes(player.getGraveyard()));

        Color commandColor = PreferencesDialog.getCurrentTheme().getTextColor();
        for (CommandObjectView com : player.getCommandObjectList()) {
            if (game != null && game.getCanPlayObjects() != null && game.getCanPlayObjects().containsObject(com.getId())) {
                commandColor = activeValueColor;
                break;
            }
            if (possibleTargets != null && possibleTargets.contains(com.getId())) {
                commandColor = activeValueColor;
                break;
            }
        }
        setTextForLabel("command zone", commandLabel, commandZone, player.getCommandObjectList().size(), false, commandColor);

        int exileCards = player.getExile().size();
        Color exileColor = isCardsPlayable(player.getExile().values(), game, possibleTargets) ? activeValueColor : PreferencesDialog.getCurrentTheme().getTextColor();
        if (exileCards > 99) {
            if (!changedFontExile) {
                Font font = exileLabel.getFont();
                font = font.deriveFont(sizeMod(9f));
                exileLabel.setFont(font);
                changedFontExile = true;
            }
        } else if (changedFontExile) {
            Font font = lifeLabel.getFont();
            font = font.deriveFont(sizeMod(12f));
            exileLabel.setFont(font);
            changedFontExile = false;
        }
        setTextForLabel("exile zone", exileLabel, exileZone, exileCards, false, exileColor);

        if (!MageFrame.isLite()) {
            int id = player.getUserData().getAvatarId();
            if (!(id > 1000) && (id != 64) && (id < MIN_AVATAR_ID || id > MAX_AVATAR_ID)) {
                id = DEFAULT_AVATAR_ID;
            }
            if (id != avatarId) {
                avatarId = id;
                String path = "/avatars/" + avatarId + ".jpg";
                if (avatarId == 64) {
                    path = "/avatars/i64.jpg";
                } else if (avatarId >= 1000) {
                    avatarId = avatarId - 1000;
                    path = "/avatars/special/" + avatarId + ".gif";
                }
                Image image = ImageHelper.getImageFromResources(path);
                setPlaymatAvatarImage(image);
                Rectangle buttonRect = new Rectangle(sizeMod(80), sizeMod(80));
                BufferedImage buttonImage = ImageHelper.getResizedImage(BufferedImageBuilder.bufferImage(image, BufferedImage.TYPE_INT_ARGB), buttonRect);
                this.avatar.update(this.player.getName(), buttonImage, buttonImage, buttonImage, buttonImage, buttonRect);
            }
        }
        if (this.timer != null) {
            if (player.getPriorityTimeLeftSecs() != Integer.MAX_VALUE) {
                String priorityTimeValue = getPriorityTimeLeftString(player);
                this.timer.setCount(player.getPriorityTimeLeftSecs());
                this.timer.setBufferCount(player.getBufferTimeLeft());
                this.avatar.setTopText(priorityTimeValue);
                this.timerLabel.setText(priorityTimeValue);
                // Set timer text colors (note, if you change it here, change it in init()::timer.setTaskOnTick() as well)
                final Color textColor; // use default in HoverButton
                final Color foregroundColor;
                if (player.getBufferTimeLeft() > 0) {
                    textColor = Color.GREEN;
                    foregroundColor = Color.GREEN.darker().darker();
                } else if (player.getPriorityTimeLeftSecs() < 300) { // visual indication for under 5 minutes
                    textColor = Color.RED;
                    foregroundColor = Color.RED.darker().darker();
                } else {
                    textColor = null;
                    foregroundColor = Color.BLACK;
                }
                this.avatar.setTopTextColor(textColor);
                setTimerLabelForeground(textColor, foregroundColor);
            }
            if (player.isTimerActive()) {
                this.timer.resume();
            } else {
                this.timer.pause();
            }
        }

        if (player.isActive()) {
            this.avatar.setBorder(GREEN_BORDER);
            this.btnPlayer.setBorder(GREEN_BORDER);
            setGreenBackgroundColor();
        } else {
            resetBackgroundColor();
            if (player.hasLeft()) {
                this.avatar.setBorder(RED_BORDER);
                this.btnPlayer.setBorder(RED_BORDER);
                setDeadBackgroundColor();
            } else {
                this.avatar.setBorder(EMPTY_BORDER);
                this.btnPlayer.setBorder(EMPTY_BORDER);
            }
        }

        // possible targeting
        if (possibleTargets != null && possibleTargets.contains(this.playerId)) {
            this.avatar.setBorder(YELLOW_BORDER);
            this.btnPlayer.setBorder(YELLOW_BORDER);
        }

        // selected targeting (draw as priority)
        if (chosenTargets != null && chosenTargets.contains(this.playerId)) {
            this.avatar.setBorder(GREEN_BORDER); // TODO: use diff green color for chosen targeting and current priority?
            this.btnPlayer.setBorder(GREEN_BORDER);
        }

        update(player.getManaPool());

        if (playmatMode) {
            // counters, floating mana and fonts changed: re-place the zone column
            layoutPlaymat();
            repaint();
        }
    }

    private void resetBackgroundColor() {
        panelBackground.setBackgroundColor(PreferencesDialog.getCurrentTheme().getPlayerPanel_inactiveBackgroundColor());
    }

    private void setGreenBackgroundColor() {
        panelBackground.setBackgroundColor(PreferencesDialog.getCurrentTheme().getPlayerPanel_activeBackgroundColor());
    }

    private void setDeadBackgroundColor() {
        panelBackground.setBackgroundColor(PreferencesDialog.getCurrentTheme().getPlayerPanel_deadBackgroundColor());
    }

    /**
     * Updates the avatar image and tooltip text
     */
    private void updateAvatar() {
        if (flagName == null) { // do only once
            avatar.setText(this.player.getName());
            flagName = player.getUserData().getFlagName();
            String flagPath = "/flags/" + flagName + (flagName.endsWith(".png") ? "" : ".png");
            this.avatar.setTopTextImage(ImageHelper.getImageFromResourcesScaledToHeight(flagPath, sizeMod(11)));
            String countryName = CountryUtil.getCountryName(flagName);
            basicTooltipText = "<HTML>Name: " + player.getName()
                    + "<br/>Flag: " + (countryName == null ? "Unknown" : countryName)
                    + "<br/>This match wins: " + player.getWins() + " of " + player.getWinsNeeded() + " (to win the match)";
        }

        // extend tooltip
        StringBuilder tooltipText = new StringBuilder(basicTooltipText);
        tooltipText.append("<br/>Match time remaining: ").append(getPriorityTimeLeftString(player));

        // designations
        this.avatar.clearTopTextImagesRight();
        for (String name : player.getDesignationNames()) {
            tooltipText.append("<br/>").append(name);
            if (DesignationType.CITYS_BLESSING.toString().equals(name)) {
                this.avatar.addTopTextImageRight(ImageHelper.getImageFromResourcesScaledToHeight("/info/city_blessing.png", sizeMod(11)));
            }
        }
        if (player.isMonarch()) {
            tooltipText.append("<br/>").append("The Monarch");
            this.avatar.addTopTextImageRight(ImageHelper.getImageFromResourcesScaledToHeight("/info/crown.png", sizeMod(11)));
        }
        if (player.isInitiative()) {
            tooltipText.append("<br/>").append("Have the Initiative");
            this.avatar.addTopTextImageRight(ImageHelper.getImageFromResourcesScaledToHeight("/info/initiative.png", sizeMod(11)));
        }

        // counters
        for (CounterView counter : player.getCounters()) {
            tooltipText.append("<br/>").append(counter.getName()).append(" counters: ").append(counter.getCount());
        }

        avatar.setToolTipText(tooltipText.toString());
        avatar.repaint();

        // used if avatar image can't be used
        this.btnPlayer.setText(player.getName());
        this.btnPlayer.setToolTipText(tooltipText.toString());
    }

    private String getPriorityTimeLeftString(PlayerView player) {
        int priorityTimeLeft = player.getPriorityTimeLeftSecs() + player.getBufferTimeLeft();
        return getPriorityTimeLeftString(priorityTimeLeft);
    }

    private String getPriorityTimeLeftString(int priorityTimeLeft) {
        int h = priorityTimeLeft / 3600;
        int m = (priorityTimeLeft % 3600) / 60;
        int s = priorityTimeLeft % 60;
        return (h < 10 ? "0" : "") + h + ':' + (m < 10 ? "0" : "") + m + ':' + (s < 10 ? "0" : "") + s;
    }

    protected void update(ManaPoolView pool) {
        for (Map.Entry<JLabel, ManaType> mana : manaLabels.entrySet()) {
            String category = mana.getValue().toString() + " mana";
            switch (mana.getValue()) {
                case BLACK:
                    setTextForLabel(category, mana.getKey(), manaButtons.get(mana.getKey()), pool.getBlack(), false, activeValueColor);
                    break;
                case RED:
                    setTextForLabel(category, mana.getKey(), manaButtons.get(mana.getKey()), pool.getRed(), false, activeValueColor);
                    break;
                case WHITE:
                    setTextForLabel(category, mana.getKey(), manaButtons.get(mana.getKey()), pool.getWhite(), false, activeValueColor);
                    break;
                case GREEN:
                    setTextForLabel(category, mana.getKey(), manaButtons.get(mana.getKey()), pool.getGreen(), false, activeValueColor);
                    break;
                case BLUE:
                    setTextForLabel(category, mana.getKey(), manaButtons.get(mana.getKey()), pool.getBlue(), false, activeValueColor);
                    break;
                case COLORLESS:
                    setTextForLabel(category, mana.getKey(), manaButtons.get(mana.getKey()), pool.getColorless(), false, activeValueColor);
                    break;
            }
        }
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        panelBackground = new MageRoundPane();
        panelBackground.setPreferredSize(new Dimension(sizeMod(PANEL_WIDTH - 2), sizeMod(PANEL_HEIGHT)));
        timerLabel = new JLabel();
        lifeLabel = new JLabel();
        handLabel = new JLabel();
        poisonLabel = new JLabel();
        energyLabel = new JLabel();
        experienceLabel = new JLabel();
        radLabel = new JLabel();
        ticketLabel = new JLabel();
        graveLabel = new JLabel();
        commandLabel = new JLabel();
        libraryLabel = new JLabel();
        setOpaque(false);

        panelBackground.setXOffset(sizeMod(3));
        panelBackground.setYOffset(sizeMod(3));
        panelBackground.setVisible(true);

        if (DebugUtil.GUI_GAME_DRAW_PLAYER_PANEL_BORDER) {
            setBorder(BorderFactory.createLineBorder(Color.green));
            panelBackground.setBorder(BorderFactory.createLineBorder(Color.yellow));
        }

        // avatar in normal mode (image)
        Rectangle r = new Rectangle(sizeMod(80), sizeMod(80));
        Image image = ImageHelper.getImageFromResources(DEFAULT_AVATAR_PATH);
        BufferedImage resized = ImageHelper.getResizedImage(BufferedImageBuilder.bufferImage(image, BufferedImage.TYPE_INT_ARGB), r);
        avatar = new HoverButton("", resized, resized, resized, r, this.guiScaleMod);
        String showPlayerNamePermanently = MageFrame.getPreferences().get(PreferencesDialog.KEY_SHOW_PLAYER_NAMES_PERMANENTLY, "true");
        if (showPlayerNamePermanently.equals("true")) {
            avatar.setTextAlwaysVisible(true);
        }
        avatar.setTextOffsetButtonY(sizeMod(10));
        avatar.setObserver(() -> SessionHandler.sendPlayerUUID(gameId, playerId));

        // avatar in small mode (button)
        btnPlayer = new JButton();
        btnPlayer.setFont(this.getFont());
        btnPlayer.setText("Player");
        btnPlayer.setVisible(false);
        btnPlayer.setToolTipText("Player");
        btnPlayer.setPreferredSize(new Dimension(sizeMod(20), sizeMod(40)));
        btnPlayer.addActionListener(e -> SessionHandler.sendPlayerUUID(gameId, playerId));

        // timer area /small layout
        timerLabel.setToolTipText("Time left");
        timerLabel.setSize(sizeMod(80), sizeMod(12));
        timerLabel.setHorizontalAlignment(SwingConstants.CENTER);

        // life
        r = new Rectangle(sizeMod(18), sizeMod(18));
        lifeLabel.setToolTipText("Life");
        lifeLabel.setHorizontalAlignment(SwingConstants.CENTER);
        Image imageLife = ImageHelper.getImageFromResources("/info/life.png");
        BufferedImage resizedLife = ImageHelper.getResizedImage(BufferedImageBuilder.bufferImage(imageLife, BufferedImage.TYPE_INT_ARGB), r);
        life = new ImagePanel(resizedLife, ImagePanelStyle.ACTUAL);
        life.setToolTipText("Life");
        life.setOpaque(false);

        // hand
        r = new Rectangle(sizeMod(18), sizeMod(18));
        handLabel.setToolTipText("Hand");
        handLabel.setHorizontalAlignment(SwingConstants.CENTER);
        Image imageHand = ImageHelper.getImageFromResources("/info/hand.png");
        BufferedImage resizedHand = ImageHelper.getResizedImage(BufferedImageBuilder.bufferImage(imageHand, BufferedImage.TYPE_INT_ARGB), r);
        hand = new ImagePanel(resizedHand, ImagePanelStyle.ACTUAL);
        hand.setToolTipText("Hand");
        hand.setOpaque(false);

        // poison
        r = new Rectangle(sizeMod(18), sizeMod(18));
        Image imagePoison = ImageHelper.getImageFromResources("/info/poison.png");
        BufferedImage resizedPoison = ImageHelper.getResizedImage(BufferedImageBuilder.bufferImage(imagePoison, BufferedImage.TYPE_INT_ARGB), r);
        poison = new ImagePanel(resizedPoison, ImagePanelStyle.ACTUAL);
        poison.setOpaque(false);
        setTextForLabel("poison", poisonLabel, poison, 0, false);
        poisonLabel.setHorizontalAlignment(SwingConstants.CENTER);

        // library
        r = new Rectangle(sizeMod(19), sizeMod(19));
        libraryLabel.setToolTipText("Library");
        libraryLabel.setHorizontalAlignment(SwingConstants.CENTER);
        Image imageLibrary = ImageHelper.getImageFromResources("/info/library.png");
        BufferedImage resizedLibrary = ImageHelper.getResizedImage(BufferedImageBuilder.bufferImage(imageLibrary, BufferedImage.TYPE_INT_ARGB), r);
        library = new HoverButton(null, resizedLibrary, resizedLibrary, resizedLibrary, r, this.guiScaleMod);
        library.setToolTipText("Library");
        library.setOpaque(false);
        library.setObserver(() -> btnLibraryActionPerformed(null));

        // energy
        r = new Rectangle(sizeMod(18), sizeMod(18));
        Image imageEnergy = ImageHelper.getImageFromResources("/info/energy.png");
        BufferedImage resizedEnergy = ImageHelper.getResizedImage(BufferedImageBuilder.bufferImage(imageEnergy, BufferedImage.TYPE_INT_ARGB), r);
        energy = new ImagePanel(resizedEnergy, ImagePanelStyle.ACTUAL);
        energy.setToolTipText("Energy");
        energy.setOpaque(false);
        setTextForLabel("energy", energyLabel, energy, 0, false);
        energyLabel.setHorizontalAlignment(SwingConstants.CENTER);

        // experience
        r = new Rectangle(sizeMod(18), sizeMod(18));
        Image imageExperience = ImageHelper.getImageFromResources("/info/experience.png");
        BufferedImage resizedExperience = ImageHelper.getResizedImage(BufferedImageBuilder.bufferImage(imageExperience, BufferedImage.TYPE_INT_ARGB), r);
        experience = new ImagePanel(resizedExperience, ImagePanelStyle.ACTUAL);
        experience.setToolTipText("Experience");
        experience.setOpaque(false);
        setTextForLabel("experience", experienceLabel, experience, 0, false);
        experienceLabel.setHorizontalAlignment(SwingConstants.CENTER);

        // rad
        r = new Rectangle(sizeMod(16), sizeMod(16));
        Image imageRad = ImageHelper.getImageFromResources("/info/rad.png");
        BufferedImage resizedRad = ImageHelper.getResizedImage(BufferedImageBuilder.bufferImage(imageRad, BufferedImage.TYPE_INT_ARGB), r);
        rad = new ImagePanel(resizedRad, ImagePanelStyle.ACTUAL);
        rad.setToolTipText("Rad");
        rad.setOpaque(false);
        setTextForLabel("rad", radLabel, rad, 0, false);
        radLabel.setHorizontalAlignment(SwingConstants.CENTER);

        // ticket
        r = new Rectangle(sizeMod(16), sizeMod(16));
        Image imageTicket = ImageHelper.getImageFromResources("/info/ticket.png");
        BufferedImage resizedTicket = ImageHelper.getResizedImage(BufferedImageBuilder.bufferImage(imageTicket, BufferedImage.TYPE_INT_ARGB), r);
        ticket = new ImagePanel(resizedTicket, ImagePanelStyle.ACTUAL);
        ticket.setToolTipText("Ticket");
        ticket.setOpaque(false);
        setTextForLabel("ticket", ticketLabel, ticket, 0, false);
        ticketLabel.setHorizontalAlignment(SwingConstants.CENTER);

        // graveyard
        r = new Rectangle(sizeMod(21), sizeMod(21));
        graveLabel.setToolTipText("Card Types: 0");
        graveLabel.setHorizontalAlignment(SwingConstants.CENTER);
        Image imageGrave = ImageHelper.getImageFromResources("/info/grave.png");
        BufferedImage resizedGrave = ImageHelper.getResizedImage(BufferedImageBuilder.bufferImage(imageGrave, BufferedImage.TYPE_INT_ARGB), r);
        grave = new HoverButton(null, resizedGrave, resizedGrave, resizedGrave, r, this.guiScaleMod);
        grave.setToolTipText("Graveyard");
        grave.setOpaque(false);
        grave.setObserver(() -> btnGraveActionPerformed(null));

        // exile
        exileLabel = new JLabel();
        exileLabel.setToolTipText("Exile");
        exileLabel.setHorizontalAlignment(SwingConstants.CENTER);
        image = ImageHelper.getImageFromResources("/info/exile.png");
        r = new Rectangle(sizeMod(21), sizeMod(21));
        resized = ImageHelper.getResizedImage(BufferedImageBuilder.bufferImage(image, BufferedImage.TYPE_INT_ARGB), r);
        exileZone = new HoverButton(null, resized, resized, resized, r, this.guiScaleMod);
        exileZone.setToolTipText("Exile");
        exileZone.setOpaque(false);
        exileZone.setObserver(() -> btnExileZoneActionPerformed(null));
        exileZone.setBounds(sizeMod(25), 0, sizeMod(21), sizeMod(21));

        zonesPanel = new JPanel();
        zonesPanel.setPreferredSize(new Dimension(sizeMod(100), sizeMod(60)));
        zonesPanel.setSize(sizeMod(100), sizeMod(60));
        zonesPanel.setLayout(null);
        zonesPanel.setOpaque(false);

        // hints
        toolHintsHelper = new JButton();
        toolHintsHelper.setFont(this.getFont());
        toolHintsHelper.setText("Hints");
        toolHintsHelper.setToolTipText("Open card hints helper window");
        toolHintsHelper.addActionListener(this::btnToolHintsHelperActionPerformed);
        toolHintsHelper.setBounds(sizeMod(3), sizeMod(2 + 21 + 2), sizeMod(73), sizeMod(21));
        zonesPanel.add(toolHintsHelper);

        // command
        r = new Rectangle(sizeMod(21), sizeMod(21));
        image = ImageHelper.getImageFromResources("/info/command_zone.png");
        resized = ImageHelper.getResizedImage(BufferedImageBuilder.bufferImage(image, BufferedImage.TYPE_INT_ARGB), r);
        commandZone = new HoverButton(null, resized, resized, resized, r, this.guiScaleMod);
        commandZone.setToolTipText("Command Zone (Commanders, Emblems, and Planes)");
        commandZone.setOpaque(false);
        commandZone.setObserver(() -> btnCommandZoneActionPerformed(null));
        commandZone.setBounds(sizeMod(3), 0, sizeMod(21), sizeMod(21));
        zonesPanel.add(commandZone);
        commandLabel.setToolTipText("Command zone");
        commandLabel.setBounds(sizeMod(25), 0, sizeMod(21), sizeMod(21));
        zonesPanel.add(commandLabel);

        // cheat
        r = new Rectangle(sizeMod(25), sizeMod(21));
        image = ImageHelper.getImageFromResources("/info/cheat.png");
        resized = ImageHelper.getResizedImage(BufferedImageBuilder.bufferImage(image, BufferedImage.TYPE_INT_ARGB), r);
        cheat = new JButton();
        cheat.setIcon(new ImageIcon(resized));
        cheat.setToolTipText("Cheat button (activate it on your priority only)");
        cheat.addActionListener(this::btnCheatActionPerformed);
        cheat.setBounds(sizeMod(40), sizeMod(2), sizeMod(25), sizeMod(21));
        zonesPanel.add(cheat);

        // Add mana symbols
        // TODO: replace "button + label" to label on rework
        /*
        MouseAdapter manaMouseAdapter = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent evt) {
                JLabel label =  (JLabel) evt.getSource();
                if (manaLabels.containsKey(label)) {
                    btnManaActionPerformed(manaLabels.get(label));
                }
            }
        };

        JLabel manaCountLabelW = new JLabel();
        manaCountLabelW.setToolTipText("White mana");
        setTextForLabel(manaCountLabelW, 0, false);
        manaCountLabelW.setIcon(new ImageIcon(ManaSymbols.getSizedManaSymbol("W", sizeMod(15))));
        manaCountLabelW.addMouseListener(manaMouseAdapter);
        manaLabels.put(manaCountLabelW, ManaType.WHITE);l
        //*/
        ///*

        // mana W
        JLabel manaCountLabelW = new JLabel();
        manaCountLabelW.setHorizontalAlignment(SwingConstants.CENTER);
        manaLabels.put(manaCountLabelW, ManaType.WHITE);
        r = new Rectangle(sizeMod(15), sizeMod(15));
        BufferedImage imageManaW = ManaSymbols.getSizedManaSymbol("W", sizeMod(15));
        HoverButton btnWhiteMana = new HoverButton(null, imageManaW, imageManaW, imageManaW, r, this.guiScaleMod);
        btnWhiteMana.setOpaque(false);
        btnWhiteMana.setObserver(() -> btnManaActionPerformed(ManaType.WHITE));
        manaButtons.put(manaCountLabelW, btnWhiteMana);
        setTextForLabel(ManaType.WHITE.toString() + " mana", manaCountLabelW, btnWhiteMana, 0, false);
        //*/

        // mana U
        JLabel manaCountLabelU = new JLabel();
        manaLabels.put(manaCountLabelU, ManaType.BLUE);
        manaCountLabelU.setHorizontalAlignment(SwingConstants.CENTER);
        r = new Rectangle(sizeMod(15), sizeMod(15));
        BufferedImage imageManaU = ManaSymbols.getSizedManaSymbol("U", sizeMod(15));
        HoverButton btnBlueMana = new HoverButton(null, imageManaU, imageManaU, imageManaU, r, this.guiScaleMod);
        btnBlueMana.setOpaque(false);
        btnBlueMana.setObserver(() -> btnManaActionPerformed(ManaType.BLUE));
        manaButtons.put(manaCountLabelU, btnBlueMana);
        setTextForLabel(ManaType.BLUE.toString() + " mana", manaCountLabelU, btnBlueMana, 0, false);

        // mana B
        JLabel manaCountLabelB = new JLabel();
        manaLabels.put(manaCountLabelB, ManaType.BLACK);
        manaCountLabelB.setHorizontalAlignment(SwingConstants.CENTER);
        r = new Rectangle(sizeMod(15), sizeMod(15));
        BufferedImage imageManaB = ManaSymbols.getSizedManaSymbol("B", sizeMod(15));
        HoverButton btnBlackMana = new HoverButton(null, imageManaB, imageManaB, imageManaB, r, this.guiScaleMod);
        btnBlackMana.setOpaque(false);
        btnBlackMana.setObserver(() -> btnManaActionPerformed(ManaType.BLACK));
        manaButtons.put(manaCountLabelB, btnBlackMana);
        setTextForLabel(ManaType.BLACK.toString() + " mana", manaCountLabelB, btnBlackMana, 0, false);

        // mana R
        JLabel manaCountLabelR = new JLabel();
        manaLabels.put(manaCountLabelR, ManaType.RED);
        manaCountLabelR.setHorizontalAlignment(SwingConstants.CENTER);
        r = new Rectangle(sizeMod(15), sizeMod(15));
        BufferedImage imageManaR = ManaSymbols.getSizedManaSymbol("R", sizeMod(15));
        HoverButton btnRedMana = new HoverButton(null, imageManaR, imageManaR, imageManaR, r, this.guiScaleMod);
        btnRedMana.setOpaque(false);
        btnRedMana.setObserver(() -> btnManaActionPerformed(ManaType.RED));
        manaButtons.put(manaCountLabelR, btnRedMana);
        setTextForLabel(ManaType.RED.toString() + " mana", manaCountLabelR, btnRedMana, 0, false);

        // mana G
        JLabel manaCountLabelG = new JLabel();
        manaLabels.put(manaCountLabelG, ManaType.GREEN);
        manaCountLabelG.setHorizontalAlignment(SwingConstants.CENTER);
        r = new Rectangle(sizeMod(15), sizeMod(15));
        BufferedImage imageManaG = ManaSymbols.getSizedManaSymbol("G", sizeMod(15));
        HoverButton btnGreenMana = new HoverButton(null, imageManaG, imageManaG, imageManaG, r, this.guiScaleMod);
        btnGreenMana.setOpaque(false);
        btnGreenMana.setObserver(() -> btnManaActionPerformed(ManaType.GREEN));
        manaButtons.put(manaCountLabelG, btnGreenMana);
        setTextForLabel(ManaType.GREEN.toString() + " mana", manaCountLabelG, btnGreenMana, 0, false);

        // mana C
        JLabel manaCountLabelX = new JLabel();
        manaLabels.put(manaCountLabelX, ManaType.COLORLESS);
        manaCountLabelX.setHorizontalAlignment(SwingConstants.CENTER);
        r = new Rectangle(sizeMod(15), sizeMod(15));
        BufferedImage imageManaX = ManaSymbols.getSizedManaSymbol("C", sizeMod(15));
        HoverButton btnColorlessMana = new HoverButton(null, imageManaX, imageManaX, imageManaX, r, this.guiScaleMod);
        btnColorlessMana.setOpaque(false);
        btnColorlessMana.setObserver(() -> btnManaActionPerformed(ManaType.COLORLESS));
        manaButtons.put(manaCountLabelX, btnColorlessMana);
        setTextForLabel(ManaType.COLORLESS + " mana", manaCountLabelX, btnColorlessMana, 0, false);

        // STRUCTURE
        // TODO: rework to readable/editable layout logic
        GroupLayout gl_panelBackground = new GroupLayout(panelBackground);
        gl_panelBackground.setHorizontalGroup(
                gl_panelBackground.createParallelGroup(Alignment.LEADING)
                        .addGroup(gl_panelBackground.createSequentialGroup()
                                .addGap(sizeMod(7))
                                .addGroup(gl_panelBackground.createParallelGroup(Alignment.LEADING)
                                        .addComponent(btnPlayer, Alignment.TRAILING, GroupLayout.DEFAULT_SIZE, GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                        .addComponent(timerLabel, Alignment.TRAILING, GroupLayout.DEFAULT_SIZE, GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                        .addComponent(avatar, Alignment.TRAILING, GroupLayout.DEFAULT_SIZE, sizeMod(80), Short.MAX_VALUE))
                                .addGap(sizeMod(6)))
                        .addGroup(gl_panelBackground.createSequentialGroup()
                                .addGap(sizeMod(9))
                                // The left column of icon+label
                                .addGroup(gl_panelBackground.createParallelGroup(Alignment.LEADING)
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addComponent(life, GroupLayout.PREFERRED_SIZE, sizeMod(18), GroupLayout.PREFERRED_SIZE)
                                                .addComponent(lifeLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addComponent(poison, GroupLayout.PREFERRED_SIZE, sizeMod(18), GroupLayout.PREFERRED_SIZE)
                                                .addComponent(poisonLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addComponent(energy, GroupLayout.PREFERRED_SIZE, sizeMod(18), GroupLayout.PREFERRED_SIZE)
                                                .addComponent(energyLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addComponent(rad, GroupLayout.PREFERRED_SIZE, sizeMod(18), GroupLayout.PREFERRED_SIZE)
                                                .addComponent(radLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(2))
                                                .addComponent(btnWhiteMana, GroupLayout.PREFERRED_SIZE, sizeMod(15), GroupLayout.PREFERRED_SIZE)
                                                .addComponent(manaCountLabelW, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(2))
                                                .addComponent(btnBlueMana, GroupLayout.PREFERRED_SIZE, sizeMod(15), GroupLayout.PREFERRED_SIZE)
                                                .addComponent(manaCountLabelU, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(2))
                                                .addComponent(btnBlackMana, GroupLayout.PREFERRED_SIZE, sizeMod(15), GroupLayout.PREFERRED_SIZE)
                                                .addComponent(manaCountLabelB, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addComponent(grave, GroupLayout.PREFERRED_SIZE, sizeMod(18), GroupLayout.PREFERRED_SIZE)
                                                .addComponent(graveLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE)))
                                // The right column of icon+label
                                .addGroup(gl_panelBackground.createParallelGroup(Alignment.LEADING)
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addComponent(hand, GroupLayout.PREFERRED_SIZE, sizeMod(18), GroupLayout.PREFERRED_SIZE)
                                                .addComponent(handLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addComponent(library, GroupLayout.PREFERRED_SIZE, sizeMod(18), GroupLayout.PREFERRED_SIZE)
                                                .addComponent(libraryLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addComponent(experience, GroupLayout.PREFERRED_SIZE, sizeMod(18), GroupLayout.PREFERRED_SIZE)
                                                .addComponent(experienceLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addComponent(ticket, GroupLayout.PREFERRED_SIZE, sizeMod(18), GroupLayout.PREFERRED_SIZE)
                                                .addComponent(ticketLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(2))
                                                .addComponent(btnRedMana, GroupLayout.PREFERRED_SIZE, sizeMod(15), GroupLayout.PREFERRED_SIZE)
                                                .addComponent(manaCountLabelR, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(2))
                                                .addComponent(btnGreenMana, GroupLayout.PREFERRED_SIZE, sizeMod(15), GroupLayout.PREFERRED_SIZE)
                                                .addComponent(manaCountLabelG, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(2))
                                                .addComponent(btnColorlessMana, GroupLayout.PREFERRED_SIZE, sizeMod(15), GroupLayout.PREFERRED_SIZE)
                                                .addComponent(manaCountLabelX, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addComponent(exileZone, GroupLayout.PREFERRED_SIZE, sizeMod(18), GroupLayout.PREFERRED_SIZE)
                                                .addComponent(exileLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE)))
                                .addGap(sizeMod(4)))
                        .addGroup(gl_panelBackground.createSequentialGroup()
                                .addGap(sizeMod(6))
                                .addComponent(zonesPanel, GroupLayout.DEFAULT_SIZE, GroupLayout.PREFERRED_SIZE, GroupLayout.PREFERRED_SIZE)
                                .addGap(sizeMod(6))));
        gl_panelBackground.setVerticalGroup(
                gl_panelBackground.createParallelGroup(Alignment.LEADING)
                        .addGroup(gl_panelBackground.createSequentialGroup()
                                .addGap(sizeMod(6))
                                .addComponent(avatar, GroupLayout.PREFERRED_SIZE, sizeMod(80), GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(ComponentPlacement.RELATED)
                                .addComponent(btnPlayer, GroupLayout.PREFERRED_SIZE, sizeMod(30), GroupLayout.PREFERRED_SIZE)
                                .addComponent(timerLabel)
                                .addGap(sizeMod(2))
                                // Life & Hand
                                .addGroup(gl_panelBackground.createParallelGroup(Alignment.LEADING)
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(1))
                                                .addComponent(life, GroupLayout.PREFERRED_SIZE, sizeMod(18), GroupLayout.PREFERRED_SIZE))
                                        .addComponent(lifeLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE)
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(1))
                                                .addComponent(hand, GroupLayout.PREFERRED_SIZE, sizeMod(18), GroupLayout.PREFERRED_SIZE))
                                        .addComponent(handLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                // Poison & Library
                                .addGroup(gl_panelBackground.createParallelGroup(Alignment.LEADING)
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(1))
                                                .addComponent(poison, GroupLayout.PREFERRED_SIZE, sizeMod(18), GroupLayout.PREFERRED_SIZE))
                                        .addComponent(poisonLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE)
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(1))
                                                .addComponent(library, GroupLayout.PREFERRED_SIZE, sizeMod(18), GroupLayout.PREFERRED_SIZE))
                                        .addComponent(libraryLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                // Energy & Experience
                                .addGroup(gl_panelBackground.createParallelGroup(Alignment.LEADING)
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(1))
                                                .addComponent(energy, GroupLayout.PREFERRED_SIZE, sizeMod(18), GroupLayout.PREFERRED_SIZE))
                                        .addComponent(energyLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE)
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(1))
                                                .addComponent(experience, GroupLayout.PREFERRED_SIZE, sizeMod(18), GroupLayout.PREFERRED_SIZE))
                                        .addComponent(experienceLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                // Rad & Ticket
                                .addGroup(gl_panelBackground.createParallelGroup(Alignment.LEADING)
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(1))
                                                .addComponent(rad, GroupLayout.PREFERRED_SIZE, sizeMod(18), GroupLayout.PREFERRED_SIZE))
                                        .addComponent(radLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE)
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(1))
                                                .addComponent(ticket, GroupLayout.PREFERRED_SIZE, sizeMod(18), GroupLayout.PREFERRED_SIZE))
                                        .addComponent(ticketLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                // W & R
                                .addGroup(gl_panelBackground.createParallelGroup(Alignment.LEADING)
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(1))
                                                .addComponent(btnWhiteMana, GroupLayout.PREFERRED_SIZE, sizeMod(15), GroupLayout.PREFERRED_SIZE))
                                        .addComponent(manaCountLabelW, GroupLayout.PREFERRED_SIZE, sizeMod(17), GroupLayout.PREFERRED_SIZE)
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(1))
                                                .addComponent(btnRedMana, GroupLayout.PREFERRED_SIZE, sizeMod(15), GroupLayout.PREFERRED_SIZE))
                                        .addComponent(manaCountLabelR, GroupLayout.PREFERRED_SIZE, sizeMod(17), GroupLayout.PREFERRED_SIZE))
                                // U & G
                                .addGroup(gl_panelBackground.createParallelGroup(Alignment.LEADING)
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(1))
                                                .addComponent(btnBlueMana, GroupLayout.PREFERRED_SIZE, sizeMod(15), GroupLayout.PREFERRED_SIZE))
                                        .addComponent(manaCountLabelU, GroupLayout.PREFERRED_SIZE, sizeMod(17), GroupLayout.PREFERRED_SIZE)
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(1))
                                                .addComponent(btnGreenMana, GroupLayout.PREFERRED_SIZE, sizeMod(15), GroupLayout.PREFERRED_SIZE))
                                        .addComponent(manaCountLabelG, GroupLayout.PREFERRED_SIZE, sizeMod(17), GroupLayout.PREFERRED_SIZE))
                                // B & X
                                .addGroup(gl_panelBackground.createParallelGroup(Alignment.LEADING)
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(1))
                                                .addComponent(btnBlackMana, GroupLayout.PREFERRED_SIZE, sizeMod(15), GroupLayout.PREFERRED_SIZE))
                                        .addComponent(manaCountLabelB, GroupLayout.PREFERRED_SIZE, sizeMod(17), GroupLayout.PREFERRED_SIZE)
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addGap(sizeMod(1))
                                                .addComponent(btnColorlessMana, GroupLayout.PREFERRED_SIZE, sizeMod(15), GroupLayout.PREFERRED_SIZE))
                                        .addComponent(manaCountLabelX, GroupLayout.PREFERRED_SIZE, sizeMod(17), GroupLayout.PREFERRED_SIZE))
                                // grave & exile
                                .addGroup(gl_panelBackground.createParallelGroup(Alignment.LEADING)
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addComponent(grave, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                        .addComponent(graveLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE)
                                        .addGroup(gl_panelBackground.createSequentialGroup()
                                                .addComponent(exileZone, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                        .addComponent(exileLabel, GroupLayout.PREFERRED_SIZE, sizeMod(20), GroupLayout.PREFERRED_SIZE))
                                .addGap(sizeMod(2))
                                .addComponent(zonesPanel, GroupLayout.PREFERRED_SIZE, GroupLayout.PREFERRED_SIZE, GroupLayout.PREFERRED_SIZE)));
        panelBackground.setLayout(gl_panelBackground);
        GroupLayout groupLayout = new GroupLayout(this);
        groupLayout.setHorizontalGroup(
                groupLayout.createParallelGroup(Alignment.LEADING)
                        .addGroup(groupLayout.createSequentialGroup()
                                .addComponent(panelBackground, GroupLayout.PREFERRED_SIZE, GroupLayout.PREFERRED_SIZE, GroupLayout.PREFERRED_SIZE))
        );
        groupLayout.setVerticalGroup(
                groupLayout.createParallelGroup(Alignment.LEADING)
                        .addGroup(groupLayout.createSequentialGroup()
                                .addComponent(panelBackground, GroupLayout.PREFERRED_SIZE, GroupLayout.PREFERRED_SIZE, GroupLayout.PREFERRED_SIZE))
        );
        setLayout(groupLayout);

    }// </editor-fold>//GEN-END:initComponents

    public void sizePlayerPanel(boolean smallMode) {
        if (playmatMode) {
            // the playmat seat decides the size (see setPlaymatMode)
            return;
        }
        // TODO: after few releases - delete small mode code, no needs anymore with gui scale, 2024-08-12
        int extraForMe = this.isMe ? PANEL_HEIGHT_EXTRA_FOR_ME : 0;
        if (smallMode) {
            avatar.setVisible(false);
            btnPlayer.setVisible(true);
            timerLabel.setVisible(true);
            panelBackground.setPreferredSize(new Dimension(sizeMod(PANEL_WIDTH - 2), sizeMod(PANEL_HEIGHT_SMALL + extraForMe)));
            panelBackground.setBounds(0, 0, sizeMod(PANEL_WIDTH - 2), sizeMod(PANEL_HEIGHT_SMALL + extraForMe));
        } else {
            avatar.setVisible(true);
            btnPlayer.setVisible(false);
            timerLabel.setVisible(false);
            panelBackground.setPreferredSize(new Dimension(sizeMod(PANEL_WIDTH - 2), sizeMod(PANEL_HEIGHT + extraForMe)));
            panelBackground.setBounds(0, 0, sizeMod(PANEL_WIDTH - 2), sizeMod(PANEL_HEIGHT + extraForMe));
        }
    }

    private void btnManaActionPerformed(ManaType manaType) {
        SessionHandler.sendPlayerManaType(gameId, player.getPlayerId(), manaType);
    }

    private void btnGraveActionPerformed(java.awt.event.ActionEvent evt) {
        MageFrame.getGame(gameId).openGraveyardWindow(player.getName());
    }

    private void btnLibraryActionPerformed(java.awt.event.ActionEvent evt) {
        MageFrame.getGame(gameId).openTopLibraryWindow(player.getName());
    }

    private void btnCommandZoneActionPerformed(java.awt.event.ActionEvent evt) {
        DialogManager.getManager(gameId).showEmblemsDialog(CardsViewUtil.convertCommandObject(player.getCommandObjectList()), bigCard, gameId);
    }

    private void btnExileZoneActionPerformed(java.awt.event.ActionEvent evt) {
        DialogManager.getManager(gameId).showExileDialog(player.getExile(), bigCard, gameId);
    }

    private void btnCheatActionPerformed(java.awt.event.ActionEvent evt) {
        SessionHandler.cheatShow(gameId, playerId);
    }

    private void btnToolHintsHelperActionPerformed(java.awt.event.ActionEvent evt) {
        MageFrame.getGame(gameId).openCardHintsWindow("main");
    }

    public PlayerView getPlayer() {
        return player;
    }

    private int qtyCardTypes(mage.view.CardsView cardsView) {
        Set<String> cardTypesPresent = new LinkedHashSet<String>() {
        };
        for (CardView card : cardsView.values()) {
            Set<CardType> cardTypes = EnumSet.noneOf(CardType.class);
            cardTypes.addAll(card.getCardTypes());
            for (CardType cardType : cardTypes) {
                cardTypesPresent.add(cardType.toString());
            }
        }
        if (cardTypesPresent.isEmpty()) {
            return 0;
        } else {
            return cardTypesPresent.size();
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // Playmat mode (hand-written; initComponents() and its GroupLayout stay untouched).
    // The existing components, with their handlers, are moved into the seat's zone column or strip
    // (see mage.client.game.board.PlaymatLayout and PlayAreaPanel). Leaving the mode puts every component back
    // into its old parent and restores the old layouts.
    // ------------------------------------------------------------------------------------------------------------

    private static final ManaType[] PLAYMAT_MANA_ORDER = {
            ManaType.WHITE, ManaType.BLUE, ManaType.BLACK, ManaType.RED, ManaType.GREEN, ManaType.COLORLESS
    };

    private static final class PlaymatMove {
        final Component component;
        final Container parent;
        final Rectangle bounds;
        final boolean visible;
        final Font font;
        final int horizontalAlignment;

        PlaymatMove(Component component) {
            this.component = component;
            this.parent = component.getParent();
            this.bounds = component.getBounds();
            this.visible = component.isVisible();
            this.font = component.getFont();
            if (component instanceof JLabel) {
                this.horizontalAlignment = ((JLabel) component).getHorizontalAlignment();
            } else if (component instanceof AbstractButton) {
                this.horizontalAlignment = ((AbstractButton) component).getHorizontalAlignment();
            } else {
                this.horizontalAlignment = -1;
            }
        }

        void restore() {
            parent.add(component);
            component.setBounds(bounds);
            component.setVisible(visible);
            component.setFont(font);
            if (horizontalAlignment >= 0) {
                if (component instanceof JLabel) {
                    ((JLabel) component).setHorizontalAlignment(horizontalAlignment);
                } else if (component instanceof AbstractButton) {
                    ((AbstractButton) component).setHorizontalAlignment(horizontalAlignment);
                }
            }
        }
    }

    private boolean playmatMode;
    private LayoutManager playmatSavedLayout;
    private LayoutManager playmatSavedBackgroundLayout;
    private final ArrayList<PlaymatMove> playmatMoves = new ArrayList<>();
    private PlaymatLayout.Result playmatCells; // relative to this panel
    private PlaymatLayout.PileSlots[] playmatPileSlots; // relative to this panel, PlaymatLayout.Result#piles() order
    private Image playmatAvatarImage;
    private int playmatAvatarIconSize = -1;
    // monarch / initiative / city's blessing: shown on the avatar in the old layout, on the name strip here
    private JLabel playmatMonarch;
    private JLabel playmatInitiative;
    private JLabel playmatCitysBlessing;
    // the whole player block (name, life, status row) is the player click target, like the old avatar
    private final java.util.List<Component> playmatClickForwarded = new ArrayList<>();
    private final java.awt.event.MouseAdapter playmatBlockClick = new java.awt.event.MouseAdapter() {
        @Override
        public void mousePressed(java.awt.event.MouseEvent e) {
            PlaymatLayout.Result cells = playmatCells;
            if (!playmatMode || cells == null || !SwingUtilities.isLeftMouseButton(e)) {
                return;
            }
            Point p = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), PlayerPanelExt.this);
            if (playerBlock(cells).contains(p)) {
                btnPlayer.doClick(); // existing handler: choose this player
            }
        }
    };

    public boolean isPlaymatMode() {
        return playmatMode;
    }

    /**
     * Playmat mode: this panel becomes the seat's zone column (or strip) - small avatar + name, large life, hand
     * count, status row (timer, floating mana, non-zero counters, hints/cheat buttons) and the four piles
     * (command zone, exile, library, graveyard). The cells come from {@link #setPlaymatCells}.
     */
    public void setPlaymatMode(boolean enabled) {
        if (enabled == playmatMode) {
            return;
        }
        if (enabled) {
            enterPlaymatMode();
        } else {
            leavePlaymatMode();
        }
        revalidate();
        repaint();
    }

    private void enterPlaymatMode() {
        // detach the GroupLayouts before moving anything: Container.remove() would otherwise drop the components
        // from their groups and the old layout could not be restored
        playmatSavedLayout = getLayout();
        playmatSavedBackgroundLayout = panelBackground.getLayout();
        setLayout(null);
        panelBackground.setLayout(null);

        playmatMoves.clear();
        for (Component c : panelBackground.getComponents()) {
            if (c != zonesPanel) {
                moveToPlaymat(c);
            }
        }
        // the command zone, hints and cheat buttons live in the small zones panel (null layout)
        moveToPlaymat(commandZone);
        moveToPlaymat(commandLabel);
        moveToPlaymat(toolHintsHelper);
        moveToPlaymat(cheat);
        remove(panelBackground);
        playmatMode = true;

        // the 80 px avatar doesn't fit the mat: its name, life and timer are shown by btnPlayer, lifeLabel and
        // timerLabel; btnPlayer keeps the avatar's click (choose this player) and the highlight borders
        avatar.setVisible(false);
        btnPlayer.setVisible(true);
        btnPlayer.setFocusable(false); // board overlays never take keyboard focus (F-key hotkeys)
        btnPlayer.setHorizontalAlignment(SwingConstants.LEFT);
        btnPlayer.setIconTextGap(sizeMod(4));
        if (playmatAvatarImage == null) {
            playmatAvatarImage = ImageHelper.getImageFromResources(DEFAULT_AVATAR_PATH);
        }
        playmatAvatarIconSize = -1;
        // FlatLaf gives text buttons a 72 px minimum width; the status row has no room for it
        toolHintsHelper.putClientProperty("JComponent.minimumWidth", 0);
        toolHintsHelper.setMargin(new Insets(0, sizeMod(4), 0, sizeMod(4)));
        if (Color.BLACK.equals(timerLabel.getForeground())) {
            timerLabel.setForeground(PreferencesDialog.getCurrentTheme().getTextColor());
        }
        playmatMonarch = playmatDesignationLabel("/info/crown.png", "The Monarch");
        playmatInitiative = playmatDesignationLabel("/info/initiative.png", "Have the Initiative");
        playmatCitysBlessing = playmatDesignationLabel("/info/city_blessing.png", DesignationType.CITYS_BLESSING.toString());
        // clicks on the passive parts of the player block choose the player (buttons keep their own clicks)
        playmatClickForwarded.clear();
        for (Component c : new Component[]{this, life, lifeLabel, hand, handLabel, timerLabel, poison, poisonLabel,
                energy, energyLabel, experience, experienceLabel, rad, radLabel, ticket, ticketLabel,
                playmatMonarch, playmatInitiative, playmatCitysBlessing}) {
            c.addMouseListener(playmatBlockClick);
            playmatClickForwarded.add(c);
        }
        layoutPlaymat();
    }

    private JLabel playmatDesignationLabel(String path, String tooltip) {
        JLabel label = new JLabel(new ImageIcon(ImageHelper.getImageFromResourcesScaledToHeight(path, sizeMod(16))));
        label.setToolTipText(tooltip);
        label.setVisible(false);
        add(label);
        return label;
    }

    private static Rectangle playerBlock(PlaymatLayout.Result cells) {
        return cells.nameStrip.union(cells.life).union(cells.status);
    }

    private void moveToPlaymat(Component c) {
        if (c == null || c.getParent() == null || c.getParent() == this) {
            return;
        }
        playmatMoves.add(new PlaymatMove(c));
        c.getParent().remove(c);
        add(c);
    }

    private void leavePlaymatMode() {
        playmatMode = false;
        for (Component c : playmatClickForwarded) {
            c.removeMouseListener(playmatBlockClick);
        }
        playmatClickForwarded.clear();
        for (JLabel label : new JLabel[]{playmatMonarch, playmatInitiative, playmatCitysBlessing}) {
            if (label != null) {
                remove(label);
            }
        }
        playmatMonarch = null;
        playmatInitiative = null;
        playmatCitysBlessing = null;
        for (PlaymatMove move : playmatMoves) {
            remove(move.component);
            move.restore();
        }
        playmatMoves.clear();
        add(panelBackground);
        panelBackground.setLayout(playmatSavedBackgroundLayout);
        setLayout(playmatSavedLayout);
        btnPlayer.setIcon(null);
        playmatAvatarIconSize = -1;
    }

    /**
     * Zone cells for playmat mode, in the seat's coordinates; this panel covers {@code seat.zones}.
     *
     * @param pileSlots content slots per pile, {@link PlaymatLayout.Result#piles()} order, seat coordinates
     */
    public void setPlaymatCells(PlaymatLayout.Result seat, PlaymatLayout.PileSlots[] pileSlots) {
        int dx = -seat.zones.x;
        int dy = -seat.zones.y;
        this.playmatCells = seat.translated(dx, dy);
        PlaymatLayout.PileSlots[] own = new PlaymatLayout.PileSlots[pileSlots == null ? 0 : pileSlots.length];
        for (int i = 0; i < own.length; i++) {
            own[i] = pileSlots[i] == null ? null : pileSlots[i].translated(dx, dy);
        }
        this.playmatPileSlots = own;
        if (playmatMode) {
            // only bounds change here; Swing repaints moved/resized components itself
            layoutPlaymat();
        }
    }

    /** Pile button size (the graveyard, exile and command zone icons; the library icon is 2 px smaller). */
    public Dimension getPlaymatPileIconSize() {
        return new Dimension(sizeMod(21), sizeMod(21));
    }

    /** Room for a pile count up to 99 (bigger counts switch to a smaller font, see update). */
    public Dimension getPlaymatPileCountSize() {
        FontMetrics fm = getFontMetrics(fontValuesNonZero);
        return new Dimension(fm.stringWidth("99") + sizeMod(4), fm.getAscent() + fm.getDescent());
    }

    private void setPlaymatAvatarImage(Image image) {
        playmatAvatarImage = image;
        playmatAvatarIconSize = -1;
        if (playmatMode) {
            updatePlaymatAvatarIcon();
        }
    }

    private void setTimerLabelForeground(Color textColor, Color foregroundColor) {
        if (playmatMode) {
            // dark mat: the bright variants (as on the avatar) or the theme's text color instead of black
            timerLabel.setForeground(textColor != null ? textColor : PreferencesDialog.getCurrentTheme().getTextColor());
        } else {
            timerLabel.setForeground(foregroundColor);
        }
    }

    @Override
    public void doLayout() {
        if (playmatMode) {
            layoutPlaymat();
        } else {
            super.doLayout();
        }
    }

    private void layoutPlaymat() {
        PlaymatLayout.Result cells = playmatCells;
        if (!playmatMode || cells == null) {
            return;
        }
        layoutPlaymatNameStrip(cells.nameStrip);
        layoutPlaymatLife(cells.life);
        layoutPlaymatStatus(cells.status);
        placePlaymatPile(0, commandZone, commandLabel);
        placePlaymatPile(1, exileZone, exileLabel);
        placePlaymatPile(2, library, libraryLabel);
        placePlaymatPile(3, grave, graveLabel);
    }

    private void layoutPlaymatNameStrip(Rectangle cell) {
        // designation icons right-aligned in the strip, the name button takes the rest
        JLabel[] icons = {playmatMonarch, playmatInitiative, playmatCitysBlessing};
        boolean[] active = {
                player != null && player.isMonarch(),
                player != null && player.isInitiative(),
                player != null && player.getDesignationNames().contains(DesignationType.CITYS_BLESSING.toString())
        };
        int gap = sizeMod(2);
        int right = cell.x + cell.width;
        for (int i = 0; i < icons.length; i++) {
            JLabel icon = icons[i];
            if (icon == null) {
                continue;
            }
            Dimension size = icon.getPreferredSize();
            boolean show = active[i] && cell.height >= size.height / 2 && right - size.width - gap >= cell.x + cell.width / 2;
            if (show) {
                right -= size.width + gap;
                icon.setBounds(right, cell.y + (cell.height - size.height) / 2, size.width, Math.min(size.height, cell.height));
            }
            icon.setVisible(show);
        }
        btnPlayer.setBounds(cell.x, cell.y, Math.max(0, right - cell.x - (right < cell.x + cell.width ? gap : 0)), cell.height);
        btnPlayer.setVisible(!cell.isEmpty());
        updatePlaymatAvatarIcon();
    }

    private void updatePlaymatAvatarIcon() {
        Insets insets = btnPlayer.getInsets();
        int size = Math.min(btnPlayer.getHeight() - insets.top - insets.bottom, sizeMod(32));
        if (playmatAvatarImage == null || size < 12) {
            if (btnPlayer.getIcon() != null) {
                btnPlayer.setIcon(null);
            }
            playmatAvatarIconSize = -1;
            return;
        }
        if (size != playmatAvatarIconSize) {
            BufferedImage scaled = ImageHelper.getResizedImage(
                    BufferedImageBuilder.bufferImage(playmatAvatarImage, BufferedImage.TYPE_INT_ARGB), new Rectangle(size, size));
            btnPlayer.setIcon(new ImageIcon(scaled));
            playmatAvatarIconSize = size;
        }
    }

    private void layoutPlaymatLife(Rectangle cell) {
        boolean room = cell.width > 0 && cell.height > 0;
        int pad = sizeMod(3);
        int iconSize = Math.min(sizeMod(18), Math.max(0, cell.height));
        int cy = cell.y + cell.height / 2;

        // hand count, right-aligned
        Dimension handPref = handLabel.getPreferredSize();
        int handX = cell.x + cell.width - pad - (iconSize + 1 + handPref.width);
        boolean handFits = room && handX >= cell.x + pad;
        hand.setVisible(handFits);
        handLabel.setVisible(handFits);
        if (handFits) {
            hand.setBounds(handX, cy - iconSize / 2, iconSize, iconSize);
            handLabel.setBounds(handX + iconSize + 1, cell.y, handPref.width, cell.height);
        } else {
            handX = cell.x + cell.width;
        }

        // life: as large as the cell allows, the heart icon only if there is room for it
        String text = lifeLabel.getText() == null ? "" : lifeLabel.getText();
        int space = Math.max(0, handX - pad - (cell.x + pad));
        Font font = fontValuesNonZero.deriveFont(Font.BOLD, Math.max(9f, Math.min(sizeMod(40f), cell.height * 0.8f)));
        FontMetrics fm = getFontMetrics(font);
        boolean heart = fm.stringWidth(text) + iconSize + pad <= space;
        while (!heart && font.getSize2D() > 9f && fm.stringWidth(text) > space) {
            font = font.deriveFont(font.getSize2D() - 1f);
            fm = getFontMetrics(font);
        }
        if (!font.equals(lifeLabel.getFont())) {
            lifeLabel.setFont(font);
        }
        lifeLabel.setHorizontalAlignment(SwingConstants.LEFT);
        int x = cell.x + pad;
        life.setVisible(room && heart);
        if (heart) {
            life.setBounds(x, cy - iconSize / 2, iconSize, iconSize);
            x += iconSize + pad;
        }
        lifeLabel.setBounds(x, cell.y, Math.max(0, Math.min(fm.stringWidth(text) + 4, handX - x)), cell.height);
        lifeLabel.setVisible(room);
    }

    private void layoutPlaymatStatus(Rectangle cell) {
        // everything that can appear in the status row
        java.util.List<Component> candidates = new ArrayList<>();
        candidates.add(timerLabel);
        for (ManaType type : PLAYMAT_MANA_ORDER) {
            JLabel label = manaLabelFor(type);
            if (label != null) {
                candidates.add(manaButtons.get(label));
                candidates.add(label);
            }
        }
        Component[][] counters = {
                {poison, poisonLabel}, {energy, energyLabel}, {experience, experienceLabel}, {rad, radLabel}, {ticket, ticketLabel}
        };
        String[] counterNames = {"poison", "energy", "experience", "rad", "ticket"};
        for (Component[] counter : counters) {
            Collections.addAll(candidates, counter);
        }
        candidates.add(toolHintsHelper);
        candidates.add(cheat);

        // what to show, in priority order: timer (timed games), floating mana, my hints / cheat buttons,
        // then non-zero counters
        java.util.List<Component[]> items = new ArrayList<>();
        if (timer != null) {
            items.add(new Component[]{timerLabel});
        }
        if (player != null) {
            ManaPoolView pool = player.getManaPool();
            for (ManaType type : PLAYMAT_MANA_ORDER) {
                JLabel label = manaLabelFor(type);
                if (label != null && pool != null && manaAmount(pool, type) > 0) {
                    items.add(new Component[]{manaButtons.get(label), label});
                }
            }
        }
        if (isMe) {
            items.add(new Component[]{toolHintsHelper});
            if (SessionHandler.isTestMode()) {
                items.add(new Component[]{cheat});
            }
        }
        if (player != null) {
            for (int i = 0; i < counters.length; i++) {
                if (counterOfName(player, counterNames[i]) != 0) {
                    items.add(counters[i]);
                }
            }
        }

        // flow into as many rows as fit; what doesn't fit stays hidden (the name tooltip still lists counters)
        Map<Component, Rectangle> placed = new HashMap<>();
        if (cell.width > 0 && cell.height > 0) {
            int gap = sizeMod(4);
            int rowH = Math.min(cell.height, Math.max(sizeMod(18), getFontMetrics(fontValuesNonZero).getHeight()));
            int rows = Math.max(1, cell.height / Math.max(1, rowH));
            int left = cell.x + sizeMod(3);
            int right = cell.x + cell.width - sizeMod(2);
            int top = cell.y + (cell.height - rows * rowH) / 2;
            int x = left;
            int row = 0;
            for (Component[] item : items) {
                int width = playmatItemWidth(item);
                if (x + width > right && x > left) {
                    row++;
                    x = left;
                }
                if (row >= rows || x + width > right) {
                    continue; // a smaller item later in the list may still fit
                }
                int y = top + row * rowH;
                if (item.length == 2) {
                    int iconSize = item[0] instanceof HoverButton ? sizeMod(15) : sizeMod(18);
                    placed.put(item[0], new Rectangle(x, y + (rowH - iconSize) / 2, iconSize, iconSize));
                    placed.put(item[1], new Rectangle(x + iconSize + 1, y, width - iconSize - 1, rowH));
                    ((JLabel) item[1]).setHorizontalAlignment(SwingConstants.LEFT);
                } else {
                    placed.put(item[0], new Rectangle(x, y, width, rowH));
                }
                x += width + gap;
            }
        }
        // visibility set once, from the final decision
        for (Component c : candidates) {
            if (c == null) {
                continue;
            }
            Rectangle bounds = placed.get(c);
            if (bounds != null) {
                c.setBounds(bounds);
            }
            c.setVisible(bounds != null);
        }
    }

    private int playmatItemWidth(Component[] item) {
        if (item.length == 2) {
            int iconSize = item[0] instanceof HoverButton ? sizeMod(15) : sizeMod(18);
            return iconSize + 1 + item[1].getPreferredSize().width;
        }
        return item[0].getPreferredSize().width;
    }

    private JLabel manaLabelFor(ManaType type) {
        for (Map.Entry<JLabel, ManaType> entry : manaLabels.entrySet()) {
            if (entry.getValue() == type) {
                return entry.getKey();
            }
        }
        return null;
    }

    private static int manaAmount(ManaPoolView pool, ManaType type) {
        switch (type) {
            case WHITE:
                return pool.getWhite();
            case BLUE:
                return pool.getBlue();
            case BLACK:
                return pool.getBlack();
            case RED:
                return pool.getRed();
            case GREEN:
                return pool.getGreen();
            case COLORLESS:
                return pool.getColorless();
            default:
                return 0;
        }
    }

    private void placePlaymatPile(int index, JComponent button, JLabel count) {
        PlaymatLayout.PileSlots slots = playmatPileSlots == null || index >= playmatPileSlots.length ? null : playmatPileSlots[index];
        if (slots == null) {
            button.setVisible(false);
            count.setVisible(false);
            return;
        }
        button.setBounds(slots.icon);
        button.setVisible(!slots.icon.isEmpty());
        count.setBounds(slots.count);
        count.setHorizontalAlignment(slots.stacked ? SwingConstants.CENTER : SwingConstants.LEFT);
        count.setVisible(!slots.count.isEmpty());
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private HoverButton avatar;
    private JButton btnPlayer;
    private ImagePanel life;
    private ImagePanel poison;
    private ImagePanel energy;
    private ImagePanel experience;
    private ImagePanel rad;
    private ImagePanel ticket;
    private ImagePanel hand;
    private HoverButton grave;
    private HoverButton library;
    private JButton cheat;
    private JButton toolHintsHelper;
    private MageRoundPane panelBackground;

    private JLabel timerLabel;
    private JLabel lifeLabel;
    private JLabel handLabel;
    private JLabel libraryLabel;
    private JLabel poisonLabel;
    private JLabel energyLabel;
    private JLabel experienceLabel;
    private JLabel radLabel;
    private JLabel ticketLabel;
    private JLabel graveLabel;
    private JLabel commandLabel;
    private JLabel exileLabel;

    private JPanel zonesPanel;
    private HoverButton exileZone;
    private HoverButton commandZone;
    // End of variables declaration//GEN-END:variables

    private boolean changedFontLibrary;
    private boolean changedFontLife;
    private boolean changedFontGrave;
    private boolean changedFontExile;
    private final Map<JLabel, ManaType> manaLabels = new HashMap<>();
    private final Map<JLabel, HoverButton> manaButtons = new HashMap<>();

}
