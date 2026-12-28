package org.mage.test.cards.single.mrd;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * Imprint — When this artifact enters, you may exile a nonartifact, nonland card from your hand.
 *
 * @author Pancreasz
 */
public class ChromeMoxTest extends CardTestPlayerBase {

    @Test
    public void testImprintFromOwnHand() {
        addCard(Zone.HAND, playerA, "Chrome Mox");
        addCard(Zone.HAND, playerA, "Lightning Bolt");
        addCard(Zone.HAND, playerB, "Grizzly Bears");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Chrome Mox");
        setChoice(playerA, true);
        setChoice(playerA, "Lightning Bolt");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.BEGIN_COMBAT);
        execute();

        assertExileCount(playerA, "Lightning Bolt", 1);
        assertHandCount(playerB, "Grizzly Bears", 1);
    }

    /**
     * Bug: the cards in the other players' hands could be chosen too
     */
    @Test
    public void testOtherHandsCanNotBeChosen() {
        addCard(Zone.HAND, playerA, "Chrome Mox");
        addCard(Zone.HAND, playerA, "Memnite"); // artifact
        addCard(Zone.HAND, playerB, "Grizzly Bears");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Chrome Mox");
        setChoice(playerA, true); // no card to choose after this

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.BEGIN_COMBAT);
        execute();

        assertPermanentCount(playerA, "Chrome Mox", 1);
        assertHandCount(playerB, "Grizzly Bears", 1);
        assertExileCount("Grizzly Bears", 0);
    }
}
