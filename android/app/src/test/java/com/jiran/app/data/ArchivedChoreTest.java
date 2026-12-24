package com.jiran.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Date;
import org.junit.Test;

public class ArchivedChoreTest {
    @Test public void retiredReminderKeepsTheOriginalMalaysianDate() {
        Chore chore = new Chore();
        chore.frequency = "weekly";
        chore.rotation = Collections.singletonList("A");
        chore.currentUid = "A";
        chore.dueDate = Date.from(Instant.parse("2026-04-01T16:00:00Z"));
        LocalDate original = ChoreStore.schedule(chore).dueDate;
        assertEquals(LocalDate.of(2026, 4, 2), original);
        chore.closedDueDate = chore.dueDate;
        chore.dueDate = null;
        assertEquals(original, ChoreStore.schedule(chore).dueDate);
        assertNull(chore.dueDate);
    }
}
