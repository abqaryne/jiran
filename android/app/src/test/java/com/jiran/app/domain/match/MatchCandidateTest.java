package com.jiran.app.domain.match;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.jiran.app.domain.match.MatchCandidate.Side;
import com.jiran.app.domain.match.MatchCandidate.State;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public final class MatchCandidateTest {
    static MatchCandidate match(String uid, Integer score, Side mine, Side theirs) {
        return new MatchCandidate("m-" + uid, uid, "SA", "FSKTM", 2, null, score, null, null, mine, theirs, null, 0);
    }

    @Test public void noScoreIsNotEnoughDataNotZero() {
        MatchCandidate none = match("a", null, Side.NONE, Side.NONE);
        assertFalse(none.scored());
        assertNull(none.scorePercent());
        assertEquals(Integer.valueOf(86), match("b", 8550, Side.NONE, Side.NONE).scorePercent());
        assertEquals(Integer.valueOf(0), match("c", 0, Side.NONE, Side.NONE).scorePercent());
    }

    @Test public void aFactorShowsItsLevelAndAMissingAnswerHasNone() {
        MatchCandidate match = new MatchCandidate("m", "a", "SA", "FSKTM", 2, null, 8500, null,
                List.of(new MatchCandidate.Reason("smoking", "different")), Side.NONE, Side.NONE, null, 0);
        assertEquals("different", match.level("smoking"));
        assertNull(match.level("pets"));
    }

    @Test public void stateFollowsBothSides() {
        assertEquals(State.OPEN, match("a", 1, Side.NONE, Side.NONE).state());
        assertEquals(State.REQUESTED, match("a", 1, Side.REQUESTED, Side.NONE).state());
        assertEquals(State.INCOMING, match("a", 1, Side.NONE, Side.REQUESTED).state());
        assertEquals(State.CONNECTED, match("a", 1, Side.REQUESTED, Side.ACCEPTED).state());
        assertEquals(State.CONNECTED, match("a", 1, Side.ACCEPTED, Side.REQUESTED).state());
        assertEquals(State.CLOSED, match("a", 1, Side.REJECTED, Side.NONE).state());
        assertEquals(State.CLOSED, match("a", 1, Side.REQUESTED, Side.REJECTED).state());
    }

    @Test public void onlyAnOpenMatchCanConnect() {
        assertTrue(match("a", 1, Side.NONE, Side.NONE).canConnect());
        assertFalse(match("a", 1, Side.REQUESTED, Side.NONE).canConnect());
        assertFalse(match("a", 1, Side.NONE, Side.REQUESTED).canConnect());
        assertTrue(match("a", 1, Side.REQUESTED, Side.NONE).canPass());
        assertFalse(match("a", 1, Side.REQUESTED, Side.ACCEPTED).canPass());
    }

    @Test public void storedSidesRoundTripAndRejectUnknown() {
        for (Side side : Side.values()) { assertEquals(side, MatchCandidate.side(MatchCandidate.stored(side))); }
        assertEquals(Side.NONE, MatchCandidate.side(null));
        assertThrows(IllegalArgumentException.class, () -> MatchCandidate.side("connected"));
        assertThrows(IllegalArgumentException.class, () -> match("a", 10001, Side.NONE, Side.NONE));
        assertThrows(IllegalArgumentException.class, () -> new MatchCandidate.Reason("sleep", "great"));
        assertEquals(Collections.emptyList(), match("a", 1, Side.NONE, Side.NONE).lifestyleTags);
    }
}
