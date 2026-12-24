package com.jiran.app.domain.chore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class ChoreRotationTest {
    private final LocalDate day = LocalDate.of(2028, 2, 28);
    private final List<String> members = Arrays.asList("a", "b", "c");
    private final ChoreRotation weekly = new ChoreRotation(members, "a", "weekly", day, false);

    @Test public void everyoneGetsOneTurnBeforeRepeating() {
        ChoreRotation turn = weekly;
        for (String actor : members) {
            LocalDate date = turn.dueDate;
            turn = turn.refresh(members, date);
            assertFalse(turn.done);
            assertTrue(turn.shouldRemind(actor, date));
            turn = turn.complete(actor, date);
            assertTrue(turn.done);
            assertEquals(date.plusWeeks(1), turn.dueDate);
            assertFalse(turn.shouldRemind(turn.currentUid, date));
        }
        assertEquals("a", turn.currentUid);
    }

    @Test public void duplicateAndStaleCompletionsAreRejected() {
        assertThrows(IllegalStateException.class, () -> weekly.complete("b", day));
        assertThrows(IllegalStateException.class, () -> weekly.complete("a", day.plusDays(1)));
        ChoreRotation next = weekly.complete("a", day);
        assertThrows(IllegalStateException.class, () -> next.complete("b", day));
    }

    @Test public void missedTurnsAdvanceOnlyOncePerExpiredDate() {
        assertEquals("a", weekly.refresh(members, day).currentUid);
        ChoreRotation next = weekly.refresh(members, day.plusDays(1));
        assertEquals("b", next.currentUid);
        assertEquals("b", next.refresh(members, day.plusWeeks(1)).currentUid);
        ChoreRotation late = weekly.refresh(members, day.plusDays(22));
        assertEquals("b", late.currentUid);
        assertEquals(day.plusWeeks(4), late.dueDate);
    }

    @Test public void joinerWaitsAndLeaverCannotReceiveReminder() {
        ChoreRotation changed = weekly.refresh(Arrays.asList("d", "c", "b"), day);
        assertEquals(Arrays.asList("b", "c", "d"), changed.rotation);
        assertEquals("b", changed.currentUid);
        assertFalse(changed.shouldRemind("a", day));
        assertTrue(changed.shouldRemind("b", day));
        assertEquals("c", changed.complete("b", day).currentUid);
    }

    @Test public void singleMemberHandlesLeapDayAndBiweeklyDates() {
        List<String> solo = Collections.singletonList("a");
        ChoreRotation daily = new ChoreRotation(solo, "a", "daily", day, false);
        assertEquals(LocalDate.of(2028, 2, 29), daily.complete("a", day).dueDate);
        ChoreRotation fortnight = new ChoreRotation(solo, "a", "biweekly", day, false);
        assertEquals(day.plusDays(14), fortnight.complete("a", day).dueDate);
    }

    @Test public void departedAndOverdueDoesNotSkipTheNextMember() {
        ChoreRotation next = weekly.refresh(Arrays.asList("b", "c"), day.plusDays(1));
        assertEquals("b", next.currentUid);
        assertEquals(day.plusWeeks(1), next.dueDate);
    }

    @Test public void joinerDoesNotDisplaceTheCurrentMember() {
        ChoreRotation updated = weekly.refresh(Arrays.asList("d", "a", "b", "c"), day);
        assertEquals("a", updated.currentUid);
        assertEquals(Arrays.asList("a", "b", "c", "d"), updated.rotation);
    }

    @Test public void invalidRosterOrFrequencyIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> weekly.refresh(Collections.emptyList(), day));
        assertThrows(IllegalArgumentException.class, () -> weekly.refresh(Arrays.asList("a", "a"), day));
        assertThrows(IllegalArgumentException.class, () -> new ChoreRotation(members, "a", "monthly", day, false));
    }
}
