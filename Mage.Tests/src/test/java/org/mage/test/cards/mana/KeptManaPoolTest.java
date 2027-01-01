package org.mage.test.cards.mana;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.players.ManaPool;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * Emptying a copy of the pool tells what will be lost (used before asking "mana will be lost. Pass anyway?")
 */
public class KeptManaPoolTest extends CardTestPlayerBase {

    private void checkLost(PhaseStep step, int inPool, int lost) {
        runCode("lost mana in " + step, 1, step, playerA, (info, player, game) -> {
            ManaPool pool = player.getManaPool();
            Assert.assertEquals(info + " - in pool", inPool, pool.count());
            Assert.assertEquals(info + " - lost", lost, pool.copy().emptyPool(game));
            Assert.assertEquals(info + " - real pool must stay", inPool, pool.count());
        });
    }

    @Test
    public void test_Birgi_KeptUntilEndOfTurn() {
        // Whenever you cast a spell, add {R}. Until end of turn, you don't lose this mana as steps and phases end.
        addCard(Zone.BATTLEFIELD, playerA, "Birgi, God of Storytelling");
        addCard(Zone.HAND, playerA, "Ornithopter"); // {0}

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Ornithopter");
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        checkLost(PhaseStep.PRECOMBAT_MAIN, 1, 0);
        checkLost(PhaseStep.DECLARE_ATTACKERS, 1, 0);
        checkLost(PhaseStep.POSTCOMBAT_MAIN, 1, 0);
        checkLost(PhaseStep.END_TURN, 1, 1);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();
    }

    @Test
    public void test_NormalMana_Lost() {
        addCard(Zone.BATTLEFIELD, playerA, "Mountain");

        activateManaAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{T}: Add {R}");
        checkLost(PhaseStep.PRECOMBAT_MAIN, 1, 1);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.BEGIN_COMBAT);
        execute();
    }
}
