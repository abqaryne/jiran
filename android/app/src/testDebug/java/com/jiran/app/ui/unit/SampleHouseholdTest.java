package com.jiran.app.ui.unit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.jiran.app.data.Chore;
import com.jiran.app.data.Household;
import java.util.Arrays;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** T3.1: one person can show a chore turn and a rule acceptance in the sample app. */
public class SampleHouseholdTest {
    private static final String ME = "me";
    private final SampleHousehold sample = SampleHousehold.INSTANCE;

    @Before public void moveIn() {
        Household home = new Household();
        home.householdId = "sample-household";
        home.memberUids = Arrays.asList(ME, "occupant_master", "occupant_medium");
        home.status = "active";
        sample.moveIn(home, ME);
    }

    @After public void reset() { sample.reset(); }

    @Test public void completingMyChorePassesTheTurnAndTheUnitTabShowsTheNextOne() {
        assertEquals("Take out the rubbish", sample.extras(0, "").chore);
        assertEquals("Your turn · due today", sample.extras(0, "").choreDetail);
        Chore rubbish = sample.chores().get(0);
        sample.complete(rubbish);
        assertTrue(rubbish.done);
        assertEquals("occupant_master", rubbish.currentUid);
        assertEquals("Clean the bathroom", sample.extras(0, "").chore);
        assertTrue(sample.extras(0, "").choreDetail.startsWith("A.R.'s turn"));
    }

    @Test public void acceptingTheWaitingRuleCompletesItAndAnEditAsksEverybodyAgain() {
        assertEquals("Rule · 2 of 3 accepted", sample.extras(0, "").ruleDetail);
        sample.rules = sample.rules.accept(0, ME);
        assertTrue(sample.rules.rules.get(0).waitingFor.isEmpty());
        assertEquals("Rule · 3 of 3 accepted", sample.extras(0, "").ruleDetail);
        sample.rules = sample.rules.edit(0, "Quiet hours 10 pm to 7 am");
        assertEquals("Rule · 0 of 3 accepted", sample.extras(0, "").ruleDetail);
    }

    @Test public void aHouseholdMadeInTheAppStartsEmpty() {
        sample.start(sample.home, ME);
        assertTrue(sample.chores().isEmpty());
        assertTrue(sample.rules.rules.isEmpty());
        assertFalse(sample.home.memberUids.isEmpty());
    }
}
