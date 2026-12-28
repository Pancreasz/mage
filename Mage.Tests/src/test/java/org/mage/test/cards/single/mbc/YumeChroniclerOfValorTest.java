package org.mage.test.cards.single.mbc;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBaseWithAIHelps;

/**
 * The first spell you cast during each of your turns has assist. When you cast that spell, if another player spent
 * mana to cast it, you and that player each draw a card.
 *
 * @author Pancreasz
 */
public class YumeChroniclerOfValorTest extends CardTestPlayerBaseWithAIHelps {

    private static final String yume = "Yume, Chronicler of Valor";

    @Test
    public void testHelpedSpellDrawsForBothAndOnlyTheFirstHasAssist() {
        addCard(Zone.BATTLEFIELD, playerA, yume);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 1);
        addCard(Zone.BATTLEFIELD, playerB, "Forest", 3);
        addCard(Zone.HAND, playerA, "Grizzly Bears", 2); // {1}{G}

        disableManaAutoPayment(playerA);
        activateManaAbility(1, PhaseStep.PRECOMBAT_MAIN, playerA, "{T}: Add {G}", 1);
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Grizzly Bears");
        setChoice(playerA, "Green");
        setChoice(playerA, "Assist");
        addTarget(playerA, playerB);
        setChoice(playerB, "X=1");
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.BEGIN_COMBAT);
        execute();

        assertPermanentCount(playerA, "Grizzly Bears", 1);
        assertHandCount(playerA, 1 + 1);
        assertHandCount(playerB, 1);
        assertTappedCount("Forest", true, 2);
    }

    @Test
    public void testSecondSpellHasNoAssist() {
        addCard(Zone.BATTLEFIELD, playerA, yume);
        addCard(Zone.BATTLEFIELD, playerA, "Forest", 1);
        addCard(Zone.BATTLEFIELD, playerB, "Forest", 3);
        addCard(Zone.HAND, playerA, "Memnite"); // {0}
        addCard(Zone.HAND, playerA, "Grizzly Bears");

        checkPlayableAbility("first", 1, PhaseStep.PRECOMBAT_MAIN, playerA, "Cast Grizzly Bears", true);
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Memnite");
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);
        checkPlayableAbility("second", 1, PhaseStep.PRECOMBAT_MAIN, playerA, "Cast Grizzly Bears", false);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.BEGIN_COMBAT);
        execute();

        assertHandCount(playerA, 1); // nobody helped: no draw
        assertHandCount(playerB, 0);
    }

    @Test
    public void testNoAssistInAnotherPlayersTurn() {
        addCard(Zone.BATTLEFIELD, playerA, yume);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 1);
        addCard(Zone.BATTLEFIELD, playerB, "Forest", 3);
        addCard(Zone.HAND, playerA, "Remove Soul"); // {1}{U}
        addCard(Zone.HAND, playerB, "Grizzly Bears");

        castSpell(2, PhaseStep.PRECOMBAT_MAIN, playerB, "Grizzly Bears");
        checkPlayableAbility("not my turn", 2, PhaseStep.PRECOMBAT_MAIN, playerA, "Cast Remove Soul", false);

        setStrictChooseMode(true);
        setStopAt(2, PhaseStep.BEGIN_COMBAT);
        execute();
    }
}
