package mage.client.game.board;

import mage.constants.PhaseStep;

/**
 * Text of the prompt bar's right button in select mode (pure function, no Swing state).
 * <p>
 * The server uses the same select mode for "pass priority" and for finishing an action (attackers, blockers,
 * targets...), and the button always said "Done". When the prompt is a priority prompt the button now says what
 * passing does: "Resolve" while the stack has objects, else "End" + the current step. Every other select prompt
 * keeps "Done".
 * <p>
 * The server does not say which kind of prompt it is, so priority prompts are recognized by their text
 * (GameImpl.firePriorityEvent). If that text ever changes, the button falls back to "Done".
 */
public final class PriorityButtonLabel {

    public static final String DONE = "Done";
    public static final String RESOLVE = "Resolve";

    // GameImpl.firePriorityEvent messages (a " (as player)" hint may follow)
    private static final String PRIORITY_SORCERY_SPEED = "Play spells and abilities";
    private static final String PRIORITY_INSTANT_SPEED = "Play instants and activated abilities";

    private PriorityButtonLabel() {
    }

    /**
     * @param message   the prompt's main message from the server
     * @param stackSize objects on the stack
     * @param step      current step, may be null
     */
    public static String of(String message, int stackSize, PhaseStep step) {
        if (!isPriorityPrompt(message)) {
            return DONE;
        }
        if (stackSize > 0) {
            return RESOLVE;
        }
        String stepName = stepName(step);
        return stepName == null ? DONE : "End " + stepName;
    }

    static boolean isPriorityPrompt(String message) {
        if (message == null) {
            return false;
        }
        String text = message.trim();
        return text.startsWith(PRIORITY_SORCERY_SPEED) || text.startsWith(PRIORITY_INSTANT_SPEED);
    }

    /**
     * Short step name for the button, or null when there is no priority in that step
     */
    static String stepName(PhaseStep step) {
        if (step == null) {
            return null;
        }
        switch (step) {
            case UPKEEP:
                return "Upkeep";
            case DRAW:
                return "Draw";
            case PRECOMBAT_MAIN:
                return "Main 1";
            case BEGIN_COMBAT:
                return "Begin Combat";
            case DECLARE_ATTACKERS:
                return "Attackers";
            case DECLARE_BLOCKERS:
                return "Blockers";
            case FIRST_COMBAT_DAMAGE:
            case COMBAT_DAMAGE:
                return "Damage";
            case END_COMBAT:
                return "Combat";
            case POSTCOMBAT_MAIN:
                return "Main 2";
            case END_TURN:
            case CLEANUP:
                return "Turn";
            case UNTAP:
            default:
                return null;
        }
    }
}
