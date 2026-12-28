package org.mage.test.cards.single.trc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * {T}: Target opponent whose turn it is may cast a spell from their hand without paying its mana cost.
 * If they do, you copy that spell. You may choose new targets for the copy. If they don't, you draw a card.
 *
 * @author Pancreasz
 */
public class CmdrTroiOutgoingEmpathTest extends CardTestPlayerBase {

    private static final String troi = "Cmdr. Troi, Outgoing Empath";

    @Test
    public void testOpponentCastsAndControllerCopies() {
        addCard(Zone.BATTLEFIELD, playerA, troi);
        addCard(Zone.HAND, playerB, "Lightning Bolt");

        checkPlayableAbility("not on your own turn", 1, PhaseStep.PRECOMBAT_MAIN, playerA, "{T}: Target opponent", false);
        activateAbility(2, PhaseStep.PRECOMBAT_MAIN, playerA, "{T}: Target opponent", playerB);
        setChoice(playerB, true); // cast it
        addTarget(playerB, playerA);
        setChoice(playerA, true); // new target for the copy
        addTarget(playerA, playerB);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.BEGIN_COMBAT);
        execute();

        assertLife(playerA, 20 - 3);
        assertLife(playerB, 20 - 3);
        assertGraveyardCount(playerB, "Lightning Bolt", 1);
        assertHandCount(playerA, 0);
    }

    @Test
    public void testPermanentSpellCopyBecomesToken() {
        addCard(Zone.BATTLEFIELD, playerA, troi);
        addCard(Zone.HAND, playerB, "Grizzly Bears");
        addCard(Zone.HAND, playerB, "Forest"); // a land is no spell

        activateAbility(2, PhaseStep.PRECOMBAT_MAIN, playerA, "{T}: Target opponent", playerB);
        setChoice(playerB, true);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.BEGIN_COMBAT);
        execute();

        assertPermanentCount(playerA, "Grizzly Bears", 1);
        assertPermanentCount(playerB, "Grizzly Bears", 1);
    }

    @Test
    public void testOpponentRefusesAndControllerDraws() {
        addCard(Zone.BATTLEFIELD, playerA, troi);
        addCard(Zone.HAND, playerB, "Lightning Bolt");

        activateAbility(2, PhaseStep.PRECOMBAT_MAIN, playerA, "{T}: Target opponent", playerB);
        setChoice(playerB, false);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.BEGIN_COMBAT);
        execute();

        assertHandCount(playerA, 1);
        assertHandCount(playerB, "Lightning Bolt", 1);
        assertLife(playerA, 20);
    }
}
