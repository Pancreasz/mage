package mage.client.game.board;

import mage.constants.PlayerAction;

/**
 * Phase picker buttons. Each one does exactly what its F-key does (GamePanel routes both to the same handler).
 */
public enum PhasePickerAction {
    TO_NEXT_MAIN("To next main phase", "F7", PlayerAction.PASS_PRIORITY_UNTIL_NEXT_MAIN_PHASE),
    TO_END_OF_TURN("To end of turn", "F5", PlayerAction.PASS_PRIORITY_UNTIL_TURN_END_STEP),
    TO_NEXT_TURN("To next turn", "F4", PlayerAction.PASS_PRIORITY_UNTIL_NEXT_TURN),
    TO_YOUR_TURN("To your turn", "F9", PlayerAction.PASS_PRIORITY_UNTIL_MY_NEXT_TURN),
    TO_END_STEP_BEFORE_YOUR_TURN("To end step before your turn", "F11", PlayerAction.PASS_PRIORITY_UNTIL_END_STEP_BEFORE_MY_NEXT_TURN),
    SKIP_STACK("Skip stack", "F10", PlayerAction.PASS_PRIORITY_UNTIL_STACK_RESOLVED),
    CANCEL_SKIP("Cancel skip", "F3", PlayerAction.PASS_PRIORITY_CANCEL_ALL_ACTIONS);

    private final String label;
    private final String hotkeyText;
    private final PlayerAction playerAction;

    PhasePickerAction(String label, String hotkeyText, PlayerAction playerAction) {
        this.label = label;
        this.hotkeyText = hotkeyText;
        this.playerAction = playerAction;
    }

    public String getLabel() {
        return label;
    }

    public String getHotkeyText() {
        return hotkeyText;
    }

    public PlayerAction getPlayerAction() {
        return playerAction;
    }
}
