package mage.client.game.board;

import mage.constants.PlayerAction;
import org.junit.Assert;
import org.junit.Test;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

public class PhasePickerActionTest {

    @Test
    public void test_MatchesHotkeyTable() {
        // spec section 3.4 - picker buttons must equal the F-keys
        Assert.assertEquals(PlayerAction.PASS_PRIORITY_UNTIL_NEXT_TURN, PhasePickerAction.TO_NEXT_TURN.getPlayerAction());
        Assert.assertEquals("F4", PhasePickerAction.TO_NEXT_TURN.getHotkeyText());
        Assert.assertEquals(PlayerAction.PASS_PRIORITY_UNTIL_TURN_END_STEP, PhasePickerAction.TO_END_OF_TURN.getPlayerAction());
        Assert.assertEquals("F5", PhasePickerAction.TO_END_OF_TURN.getHotkeyText());
        Assert.assertEquals(PlayerAction.PASS_PRIORITY_UNTIL_NEXT_MAIN_PHASE, PhasePickerAction.TO_NEXT_MAIN.getPlayerAction());
        Assert.assertEquals("F7", PhasePickerAction.TO_NEXT_MAIN.getHotkeyText());
        Assert.assertEquals(PlayerAction.PASS_PRIORITY_UNTIL_MY_NEXT_TURN, PhasePickerAction.TO_YOUR_TURN.getPlayerAction());
        Assert.assertEquals("F9", PhasePickerAction.TO_YOUR_TURN.getHotkeyText());
        Assert.assertEquals(PlayerAction.PASS_PRIORITY_UNTIL_STACK_RESOLVED, PhasePickerAction.SKIP_STACK.getPlayerAction());
        Assert.assertEquals("F10", PhasePickerAction.SKIP_STACK.getHotkeyText());
        Assert.assertEquals(PlayerAction.PASS_PRIORITY_UNTIL_END_STEP_BEFORE_MY_NEXT_TURN, PhasePickerAction.TO_END_STEP_BEFORE_YOUR_TURN.getPlayerAction());
        Assert.assertEquals("F11", PhasePickerAction.TO_END_STEP_BEFORE_YOUR_TURN.getHotkeyText());
        Assert.assertEquals(PlayerAction.PASS_PRIORITY_CANCEL_ALL_ACTIONS, PhasePickerAction.CANCEL_SKIP.getPlayerAction());
        Assert.assertEquals("F3", PhasePickerAction.CANCEL_SKIP.getHotkeyText());
    }

    @Test
    public void test_AllDistinct() {
        Set<PlayerAction> actions = new HashSet<>();
        for (PhasePickerAction a : PhasePickerAction.values()) {
            Assert.assertTrue("duplicate " + a, actions.add(a.getPlayerAction()));
            Assert.assertFalse(a.getLabel().isEmpty());
        }
        Assert.assertEquals(7, EnumSet.allOf(PhasePickerAction.class).size());
    }
}
