package org.mage.test.AI.basic;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBaseAI;

/**
 * Known combos must be found and repeated until the win
 */
public class ComboAITest extends CardTestPlayerBaseAI {

    private void mustWinThisTurn() {
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant", 3); // no simple attacks
        setStopAt(1, PhaseStep.CLEANUP);
        execute();
        assertWonTheGame(playerA);
    }

    @Test
    public void test_Triggers_ExquisiteBlood() {
        // you gain life -> opponent loses life -> you gain life
        addCard(Zone.BATTLEFIELD, playerA, "Sanguine Bond");
        addCard(Zone.HAND, playerA, "Exquisite Blood"); // {4}{B}
        addCard(Zone.HAND, playerA, "Healing Salve"); // {W}, gain 3 life
        addCard(Zone.BATTLEFIELD, playerA, "Swamp", 5);
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 1);
        mustWinThisTurn();
    }

    @Test
    public void test_Copies_KikiJiki() {
        // {T}: copy, its trigger untaps Kiki-Jiki
        addCard(Zone.BATTLEFIELD, playerA, "Kiki-Jiki, Mirror Breaker");
        addCard(Zone.HAND, playerA, "Zealous Conscripts"); // {4}{R}
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 5);
        mustWinThisTurn();
    }

    @Test
    public void test_Copies_SplinterTwin() {
        addCard(Zone.BATTLEFIELD, playerA, "Deceiver Exarch");
        addCard(Zone.HAND, playerA, "Splinter Twin"); // {2}{R}{R}
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 4);
        mustWinThisTurn();
    }

    @Test
    public void test_Copies_SplinterTwin_SameName() {
        // the copy must untap the first one
        addCard(Zone.BATTLEFIELD, playerA, "Zealous Conscripts");
        addCard(Zone.HAND, playerA, "Splinter Twin"); // {2}{R}{R}
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 4);
        mustWinThisTurn();
    }

    @Test
    public void test_Counters_WalkingBallista() {
        // remove a counter: 1 damage, lifelink, Heliod puts the counter back
        addCard(Zone.BATTLEFIELD, playerA, "Heliod, Sun-Crowned");
        addCard(Zone.BATTLEFIELD, playerA, "Glorious Anthem"); // +1/+1, or 0/0 dies
        addCard(Zone.BATTLEFIELD, playerA, "Walking Ballista");
        addCounters(1, PhaseStep.UPKEEP, playerA, "Walking Ballista", CounterType.P1P1, 2);
        addCard(Zone.BATTLEFIELD, playerA, "Plains", 2);
        mustWinThisTurn();
    }

    @Test
    public void test_Draws_NivMizzet() {
        removeAllCardsFromLibrary(playerA);
        addCard(Zone.LIBRARY, playerA, "Island", 60);
        addCard(Zone.BATTLEFIELD, playerA, "Niv-Mizzet, Parun");
        addCard(Zone.HAND, playerA, "Curiosity"); // {U}
        addCard(Zone.HAND, playerA, "Opt"); // {U}, draw
        addCard(Zone.BATTLEFIELD, playerA, "Island", 2);
        mustWinThisTurn();
    }

    @Test
    public void test_Draws_AuraOnPartner() {
        removeAllCardsFromLibrary(playerA);
        addCard(Zone.LIBRARY, playerA, "Island", 60);
        addCard(Zone.BATTLEFIELD, playerA, "Niv-Mizzet, Parun");
        addCard(Zone.BATTLEFIELD, playerA, "Colossal Dreadmaw"); // 6/6 trample
        addCard(Zone.HAND, playerA, "Curiosity"); // {U}
        addCard(Zone.BATTLEFIELD, playerA, "Island", 1);
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant", 3);
        setStopAt(3, PhaseStep.PRECOMBAT_MAIN); // must win in own draw step
        execute();
        assertWonTheGame(playerA);
    }

    @Test
    public void test_Draws_PairWithPartner() {
        removeAllCardsFromLibrary(playerA);
        addCard(Zone.LIBRARY, playerA, "Island", 60);
        addCard(Zone.BATTLEFIELD, playerA, "Niv-Mizzet, Parun");
        addCard(Zone.BATTLEFIELD, playerA, "Colossal Dreadmaw"); // 6/6 trample
        addCard(Zone.HAND, playerA, "Tandem Lookout"); // {2}{U}, soulbond
        addCard(Zone.BATTLEFIELD, playerA, "Island", 3);
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant", 3);
        setStopAt(3, PhaseStep.PRECOMBAT_MAIN); // must win in own draw step
        execute();
        assertWonTheGame(playerA);
    }

    @Test
    public void test_EmptyLibrary_ThassasOracle() {
        addCard(Zone.HAND, playerA, "Thassa's Oracle"); // {U}{U}
        addCard(Zone.HAND, playerA, "Demonic Consultation"); // {B}
        addCard(Zone.BATTLEFIELD, playerA, "Island", 2);
        addCard(Zone.BATTLEFIELD, playerA, "Swamp", 1);
        mustWinThisTurn();
    }

    @Test
    public void test_Tutor_TakesMissingPiece() {
        removeAllCardsFromLibrary(playerA);
        addCard(Zone.LIBRARY, playerA, "Swamp", 10);
        addCard(Zone.LIBRARY, playerA, "Exquisite Blood");
        addCard(Zone.LIBRARY, playerA, "Colossal Dreadmaw", 10); // 6/6
        addCard(Zone.BATTLEFIELD, playerA, "Sanguine Bond");
        addCard(Zone.HAND, playerA, "Demonic Tutor"); // {1}{B}
        addCard(Zone.BATTLEFIELD, playerA, "Swamp", 2);
        setStopAt(1, PhaseStep.END_TURN);
        execute();
        assertHandCount(playerA, "Exquisite Blood", 1);
    }
}
