package org.mage.test.AI.basic;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.game.Game;
import mage.player.ai.ComputerPlayer6;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBaseAI;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Typical choices of a token deck: real games had bot that passed with Krenko untapped or lost him for nothing
 */
public class GoblinRulesAITest extends CardTestPlayerBaseAI {

    private static final String KRENKO = "Krenko, Mob Boss"; // {T}: create X 1/1 Goblins, X is the number of Goblins you control

    @Test
    public void test_Krenko_TapsEveryTurn() {
        addCard(Zone.BATTLEFIELD, playerA, KRENKO);
        addCard(Zone.BATTLEFIELD, playerA, "Raging Goblin", 2);
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant", 3);

        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, KRENKO, 1);
        assertPermanentCount(playerA, "Goblin Token", 3);
    }

    @Test
    public void test_Krenko_TapsAfterOtherGoblinsAndTriggers() {
        // Whenever a creature you control enters, Impact Tremors deals 1 damage to each opponent
        addCard(Zone.BATTLEFIELD, playerA, KRENKO);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 4);
        addCard(Zone.HAND, playerA, "Impact Tremors"); // {1}{R}
        addCard(Zone.HAND, playerA, "Mogg War Marshal"); // {1}{R}, creates a Goblin
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant", 3);

        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, "Goblin Token", 1 + 3);
        assertLife(playerB, 20 - 5);
    }

    @Test
    public void test_Skullclamp_NotOnKrenko() {
        addCard(Zone.BATTLEFIELD, playerA, KRENKO);
        addCard(Zone.BATTLEFIELD, playerA, "Skullclamp"); // +1/-1, equip {1}
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 1);

        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPowerToughness(playerA, KRENKO, 3, 3);
    }

    @Test
    public void test_Sacrifice_NotForNothing() {
        // Sacrifice a Goblin: Regenerate target creature
        addCard(Zone.BATTLEFIELD, playerA, KRENKO);
        addCard(Zone.BATTLEFIELD, playerA, "Goblin Chirurgeon");
        addCard(Zone.BATTLEFIELD, playerA, "Raging Goblin", 3);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 2);
        addCard(Zone.HAND, playerA, "Mogg War Marshal");
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant", 5);

        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertGraveyardCount(playerA, 0);
        assertPermanentCount(playerA, "Goblin Token", 1 + 7);
    }

    @Test
    public void test_Attack_ManySmallAgainstFewBig() {
        // no attacker is safe alone, but only two can be blocked
        addCard(Zone.BATTLEFIELD, playerA, "Raging Goblin", 12);
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant", 2);

        setStopAt(1, PhaseStep.END_TURN);
        execute();

        Assert.assertTrue("must attack with almost all, life " + playerB.getLife(), playerB.getLife() <= 20 - 10);
    }

    @Test
    public void test_Attack_KrenkoStaysHome() {
        addCard(Zone.BATTLEFIELD, playerA, KRENKO);
        addCard(Zone.BATTLEFIELD, playerA, "Raging Goblin", 12);
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant", 2);
        // can't use his ability before the attack
        addCard(Zone.BATTLEFIELD, playerB, "Cursed Totem"); // Activated abilities of creatures can't be activated

        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertTapped(KRENKO, false);
        Assert.assertTrue("goblins must attack, life " + playerB.getLife(), playerB.getLife() <= 20 - 10);
    }

    @Test
    public void test_Block_ToSurviveTogether() {
        // each attacker is not deadly alone and not worth a goblin, all together are
        setLife(playerA, 30);
        addCard(Zone.BATTLEFIELD, playerA, "Raging Goblin", 2); // 1/1
        addCard(Zone.BATTLEFIELD, playerB, "Hill Giant", 10); // 3/3

        for (int i = 0; i < 10; i++) {
            attack(2, playerB, "Hill Giant");
        }
        setStopAt(2, PhaseStep.END_TURN);
        execute();

        assertLife(playerA, 30 - 27);
        assertGraveyardCount(playerA, "Raging Goblin", 1);
    }

    @Test
    public void test_Library_NextDrawIsUnknown() {
        runCode("libraries", 1, PhaseStep.PRECOMBAT_MAIN, playerA, (info, player, game) -> {
            Set<UUID> tops = new HashSet<>();
            try {
                Method createSimulation = ComputerPlayer6.class.getDeclaredMethod("createSimulation", Game.class);
                createSimulation.setAccessible(true);
                for (int i = 0; i < 20; i++) {
                    Game sim = (Game) createSimulation.invoke(player.getRealPlayer(), game);
                    tops.add(sim.getPlayer(player.getId()).getLibrary().getFromTop(sim).getId());
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            Assert.assertTrue("top card must be random in simulation", tops.size() > 1);
        });
        setStopAt(1, PhaseStep.BEGIN_COMBAT);
        execute();
    }

    @Test
    public void test_Random_NotOnOwnLand() {
        // Chaos Warp: owner shuffles target permanent into library, then reveals the top card and puts a permanent onto the battlefield
        removeAllCardsFromLibrary(playerA);
        addCard(Zone.LIBRARY, playerA, "Colossal Dreadmaw", 5); // 6/6, lucky result
        addCard(Zone.LIBRARY, playerA, "Lightning Bolt", 35);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 3);
        addCard(Zone.HAND, playerA, "Chaos Warp"); // {2}{R}

        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, "Mountain", 3);
    }
}
