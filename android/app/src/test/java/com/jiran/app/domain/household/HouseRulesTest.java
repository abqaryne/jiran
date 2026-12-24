package com.jiran.app.domain.household;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public final class HouseRulesTest {
    private final List<String> members = Arrays.asList("a", "b");
    private final HouseRules empty = new HouseRules(members, Collections.emptyList());
    private final HouseRules quiet = empty.add("Quiet hours from 11 pm to 7 am");

    @Test public void limitCountsUnicodeCodePointsOnAddAndEdit() {
        String limit = String.join("", Collections.nCopies(200, "😀"));
        assertEquals(limit, empty.add(limit).rules.get(0).text);
        assertEquals(limit, quiet.edit(0, limit).rules.get(0).text);
        assertThrows(IllegalArgumentException.class, () -> empty.add(limit + "a"));
        assertThrows(IllegalArgumentException.class, () -> quiet.edit(0, limit + "a"));
    }

    @Test public void everyoneStartsWaitingIncludingAuthor() {
        assertTrue(quiet.rules.get(0).acceptedBy.isEmpty());
        assertEquals(members, quiet.rules.get(0).waitingFor);
    }

    @Test public void acceptingTwiceDoesNotIncreaseCount() {
        HouseRules once = quiet.accept(0, "b");
        assertSame(once, once.accept(0, "b"));
        assertEquals(Collections.singletonList("a"), once.rules.get(0).waitingFor);
        assertTrue(once.accept(0, "a").rules.get(0).waitingFor.isEmpty());
    }

    @Test public void editingResetsOnlyChangedRuleAndPreservesOriginalSnapshot() {
        HouseRules before = quiet.add("Clean the kitchen").accept(0, "a").accept(0, "b").accept(1, "b");
        HouseRules after = before.edit(0, "Quiet after 10 pm");
        assertEquals(members, before.rules.get(0).acceptedBy);
        assertTrue(after.rules.get(0).acceptedBy.isEmpty());
        assertEquals(members, after.rules.get(0).waitingFor);
        assertEquals(Collections.singletonList("b"), after.rules.get(1).acceptedBy);
    }

    @Test public void unchangedTextRetainsAcceptance() {
        HouseRules before = quiet.accept(0, "a");
        assertSame(before, before.edit(0, "  Quiet hours from 11 pm to 7 am  "));
    }

    @Test public void departureRemovesVoteAndJoinerMustAccept() {
        HouseRules before = quiet.accept(0, "a").accept(0, "b");
        HouseRules after = new HouseRules(Arrays.asList("b", "c"), before.documents());
        assertEquals(Collections.singletonList("b"), after.rules.get(0).acceptedBy);
        assertEquals(Collections.singletonList("c"), after.rules.get(0).waitingFor);
        assertThrows(SecurityException.class, () -> after.accept(0, "a"));
    }

    @Test public void removingOneRulePreservesOtherVotesThroughRoundTrip() {
        HouseRules changed = quiet.add("Ask before inviting guests").accept(1, "a").remove(0);
        HouseRules restored = new HouseRules(members, changed.documents());
        assertEquals(1, restored.rules.size());
        assertEquals("Ask before inviting guests", restored.rules.get(0).text);
        assertEquals(Collections.singletonList("a"), restored.rules.get(0).acceptedBy);
    }

    @Test public void blankRulesAndOverCapacityAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> empty.add("  "));
        assertThrows(IllegalArgumentException.class, () -> quiet.edit(0, ""));
        HouseRules many = empty;
        for (int i = 0; i < HouseRules.MAX_RULES; i++) {
            many = many.add("Rule " + i);
        }
        HouseRules full = many;
        assertThrows(IllegalStateException.class, () -> full.add("One more"));
    }
}
