package com.jiran.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public final class MatchScoresTest {
    private final List<MatchScores.Listener> sent = new ArrayList<>();
    private final List<String> events = new ArrayList<>();
    private final MatchScores scores = new MatchScores(sent::add);

    @Test public void theListWaitsForARunningUpdate() {
        scores.whenIdle(() -> events.add("read"));
        assertEquals(List.of("read"), events);
        scores.update(null);
        scores.whenIdle(() -> events.add("read again"));
        assertEquals(1, events.size());
        sent.get(0).done(MatchScores.Outcome.FAILED);
        assertEquals(List.of("read", "read again"), events);
    }

    @Test public void answersSavedDuringAnUpdateAreScoredAfterIt() {
        scores.update(null);
        scores.update(null);
        scores.whenIdle(() -> events.add("read"));
        assertEquals(1, sent.size());
        sent.get(0).done(MatchScores.Outcome.UPDATED);
        assertEquals(2, sent.size());
        assertTrue(events.isEmpty());
        sent.get(1).done(MatchScores.Outcome.UPDATED);
        assertEquals(List.of("read"), events);
        assertEquals(2, sent.size());
    }

    @Test public void anEmptyListAsksOnceAndLearnsTheOutcome() {
        scores.update(outcome -> events.add(outcome.name()));
        scores.update(outcome -> events.add(outcome.name()));
        assertEquals(1, sent.size());
        sent.get(0).done(MatchScores.Outcome.UNAVAILABLE);
        assertEquals(List.of("UNAVAILABLE", "UNAVAILABLE"), events);
    }

    @Test public void onlyChangedAnswersReloadAnOpenListAndOnlyOnce() {
        scores.update(outcome -> { });
        assertFalse(scores.take());
        scores.update(null);
        assertTrue(scores.take());
        assertFalse(scores.take());
    }
}
