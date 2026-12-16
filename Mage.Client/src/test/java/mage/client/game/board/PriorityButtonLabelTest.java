package mage.client.game.board;

import mage.constants.PhaseStep;
import org.junit.Assert;
import org.junit.Test;

public class PriorityButtonLabelTest {

    @Test
    public void test_PriorityWithStackIsResolve() {
        Assert.assertEquals("Resolve", PriorityButtonLabel.of("Play instants and activated abilities", 1, PhaseStep.BEGIN_COMBAT));
        Assert.assertEquals("Resolve", PriorityButtonLabel.of("Play spells and abilities", 3, PhaseStep.PRECOMBAT_MAIN));
    }

    @Test
    public void test_PriorityWithEmptyStackEndsTheStep() {
        Assert.assertEquals("End Main 1", PriorityButtonLabel.of("Play spells and abilities", 0, PhaseStep.PRECOMBAT_MAIN));
        Assert.assertEquals("End Begin Combat", PriorityButtonLabel.of("Play instants and activated abilities", 0, PhaseStep.BEGIN_COMBAT));
        Assert.assertEquals("End Upkeep", PriorityButtonLabel.of("Play instants and activated abilities", 0, PhaseStep.UPKEEP));
        Assert.assertEquals("End Main 2", PriorityButtonLabel.of("Play spells and abilities", 0, PhaseStep.POSTCOMBAT_MAIN));
        Assert.assertEquals("End Turn", PriorityButtonLabel.of("Play instants and activated abilities", 0, PhaseStep.END_TURN));
    }

    @Test
    public void test_ControllingPlayerHintStillPriority() {
        Assert.assertEquals("End Draw", PriorityButtonLabel.of("Play instants and activated abilities (as Bob)", 0, PhaseStep.DRAW));
    }

    @Test
    public void test_OtherSelectPromptsStayDone() {
        Assert.assertEquals("Done", PriorityButtonLabel.of("Select attackers", 0, PhaseStep.DECLARE_ATTACKERS));
        Assert.assertEquals("Done", PriorityButtonLabel.of("Select blockers", 1, PhaseStep.DECLARE_BLOCKERS));
        Assert.assertEquals("Done", PriorityButtonLabel.of(null, 0, PhaseStep.UPKEEP));
    }

    @Test
    public void test_UnknownStepFallsBackToDone() {
        Assert.assertEquals("Done", PriorityButtonLabel.of("Play spells and abilities", 0, null));
        Assert.assertEquals("Done", PriorityButtonLabel.of("Play spells and abilities", 0, PhaseStep.UNTAP));
    }
}
