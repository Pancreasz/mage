package org.mage.test.cards.single.trk;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

/**
 * Target opponent looks at the top card of your library, then exiles it face down. You look at the top two cards of
 * their library, then exile them face down. For each card exiled this way, the player who exiled it may play it for as
 * long as it remains exiled. Mana of any type can be spent to cast spells this way.
 *
 * @author Pancreasz
 */
public class VulcanMindMeldTest extends CardTestPlayerBase {

    @Test
    public void testBothPlayersPlayTheExiledCards() {
        skipInitShuffling();
        addCard(Zone.HAND, playerA, "Vulcan Mind-Meld");
        addCard(Zone.BATTLEFIELD, playerA, "Island", 3);
        addCard(Zone.BATTLEFIELD, playerB, "Swamp", 1);
        addCard(Zone.LIBRARY, playerA, "Lightning Bolt");
        addCard(Zone.LIBRARY, playerB, "Forest");
        addCard(Zone.LIBRARY, playerB, "Grizzly Bears");

        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Vulcan Mind-Meld", playerB);
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        checkExileCount("after", 1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", 1);
        checkPlayableAbility("not the card the other player exiled", 1, PhaseStep.PRECOMBAT_MAIN, playerA, "Cast Lightning Bolt", false);
        // blue mana for a green card, and the other player's land
        playLand(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Forest");
        castSpell(1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Grizzly Bears");
        // black mana for a red card, on a later turn
        castSpell(2, PhaseStep.PRECOMBAT_MAIN, playerB, "Lightning Bolt", playerA);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.BEGIN_COMBAT);
        execute();

        assertPermanentCount(playerA, "Forest", 1);
        assertPermanentCount(playerA, "Grizzly Bears", 1);
        assertLife(playerA, 20 - 3);
        assertGraveyardCount(playerA, "Lightning Bolt", 1); // its owner
    }
}
