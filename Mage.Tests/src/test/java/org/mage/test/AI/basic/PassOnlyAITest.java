package org.mage.test.AI.basic;

import mage.constants.PhaseStep;
import mage.constants.PlayerAction;
import mage.constants.Zone;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBaseAI;

import java.util.Collections;

/**
 * A computer player told to only pass (BOARD_TOOL with "bots"): no spells, no attacks
 */
public class PassOnlyAITest extends CardTestPlayerBaseAI {

    private void prepare() {
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 2);
        addCard(Zone.HAND, playerA, "Silvercoat Lion"); // {1}{W}
        addCard(Zone.BATTLEFIELD, playerA, "Serra Angel"); // 4/4
        setStopAt(1, PhaseStep.END_TURN);
    }

    private void bots(String value) {
        playerA.sendPlayerAction(PlayerAction.BOARD_TOOL, null, Collections.singletonMap("bots", value));
    }

    @Test
    public void test_PassOnly() {
        prepare();
        bots("pass");
        Assert.assertTrue(playerA.getPassedAllTurns());
        execute();

        assertPermanentCount(playerA, "Silvercoat Lion", 0);
        assertTapped("Serra Angel", false);
        assertLife(playerB, 20);
    }

    @Test
    public void test_PlayAgain() {
        prepare();
        bots("pass");
        bots("play");
        Assert.assertFalse(playerA.getPassedAllTurns());
        execute();

        assertPermanentCount(playerA, "Silvercoat Lion", 1);
        assertLife(playerB, 20 - 4);
    }
}
