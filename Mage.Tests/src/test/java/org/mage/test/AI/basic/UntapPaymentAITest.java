package org.mage.test.AI.basic;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBaseAI;

/**
 * Mana Vault: "At the beginning of your upkeep, you may pay {4}. If you do, untap Mana Vault." asks also when it is untapped
 */
public class UntapPaymentAITest extends CardTestPlayerBaseAI {

    private void upkeep(boolean tapped) {
        addCard(Zone.BATTLEFIELD, playerA, "Mana Vault", 1, tapped);
        addCard(Zone.BATTLEFIELD, playerA, "Ancient Tomb", 2); // {C}{C} and 2 damage to you
        setStopAt(1, PhaseStep.DRAW);
        execute();
    }

    @Test
    public void test_UntappedIsNotPaidFor() {
        upkeep(false);
        assertTappedCount("Ancient Tomb", false, 2);
        assertLife(playerA, 20);
    }

    @Test
    public void test_TappedIsPaidFor() {
        upkeep(true);
        assertTapped("Mana Vault", false);
        assertLife(playerA, 20 - 4);
    }
}
