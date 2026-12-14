package com.jiran.app.domain.request;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.jiran.app.domain.match.MatchCandidate;
import com.jiran.app.domain.match.MatchCandidate.Side;
import org.junit.Test;

public final class ConnectionRequestTest {
    private static ConnectionRequest request(ConnectionRequest.Direction direction, ConnectionRequest.Status status,
            long created) {
        return new ConnectionRequest("r1", ConnectionRequest.Source.LISTING, direction, "other", "SA", "FSKTM", 2,
                null, null, "small", null, "Hi", status, created);
    }

    @Test public void pendingRequestExpiresFourteenDaysAfterItWasSent() {
        ConnectionRequest pending = request(ConnectionRequest.Direction.RECEIVED, ConnectionRequest.Status.PENDING, 0);
        assertEquals(ConnectionRequest.Status.PENDING, pending.status(ConnectionRequest.EXPIRY_MILLIS - 1));
        assertTrue(pending.canDecide(ConnectionRequest.EXPIRY_MILLIS - 1));
        assertEquals(ConnectionRequest.Status.EXPIRED, pending.status(ConnectionRequest.EXPIRY_MILLIS));
        assertFalse(pending.canDecide(ConnectionRequest.EXPIRY_MILLIS));
        ConnectionRequest declined = request(ConnectionRequest.Direction.RECEIVED, ConnectionRequest.Status.DECLINED, 0);
        assertEquals(ConnectionRequest.Status.DECLINED, declined.status(ConnectionRequest.EXPIRY_MILLIS * 2));
    }

    @Test public void onlyTheReceiverDecidesAPendingRequest() {
        assertFalse(request(ConnectionRequest.Direction.SENT, ConnectionRequest.Status.PENDING, 0).canDecide(1));
        assertFalse(request(ConnectionRequest.Direction.RECEIVED, ConnectionRequest.Status.ACCEPTED, 0).canDecide(1));
    }

    @Test public void storedStatusNamesMapAndUnknownOnesAreRejected() {
        assertEquals(ConnectionRequest.Status.DECLINED, ConnectionRequest.fromStored("rejected"));
        assertEquals(ConnectionRequest.Status.CANCELLED, ConnectionRequest.fromStored("cancelled"));
        try {
            ConnectionRequest.fromStored("maybe");
            throw new AssertionError("expected rejection");
        } catch (IllegalArgumentException expected) {
            // ok
        }
    }

    @Test public void scoreIsShownAsWholePercentAndMissingFieldsStayEmpty() {
        ConnectionRequest match = new ConnectionRequest("m", ConnectionRequest.Source.MATCH,
                ConnectionRequest.Direction.RECEIVED, "o", null, null, 0, null, 8649, null, null, "Hi",
                ConnectionRequest.Status.PENDING, 0);
        assertEquals(Integer.valueOf(86), match.scorePercent());
        assertEquals("?", match.initials);
        assertEquals("", match.faculty);
        assertTrue(match.lifestyleTags.isEmpty());
        assertNull(request(ConnectionRequest.Direction.SENT, ConnectionRequest.Status.PENDING, 0).scorePercent());
    }

    private static MatchCandidate match(Side mine, Side theirs) {
        return new MatchCandidate("a_b", "b", "NK", "Business", 3, null, 7800, null, null, mine, theirs,
                "Hi from the Match", 1000L);
    }

    @Test public void matchRequestsJoinTheInboxWithTheirDirectionAndStatus() {
        assertNull(ConnectionRequest.fromMatch(match(Side.NONE, Side.NONE)));
        assertNull(ConnectionRequest.fromMatch(match(Side.REJECTED, Side.NONE)));
        ConnectionRequest received = ConnectionRequest.fromMatch(match(Side.NONE, Side.REQUESTED));
        assertEquals(ConnectionRequest.Source.MATCH, received.source);
        assertEquals(ConnectionRequest.Direction.RECEIVED, received.direction);
        assertEquals(ConnectionRequest.Status.PENDING, received.status(1000L));
        assertEquals("Hi from the Match", received.message);
        assertEquals(Integer.valueOf(78), received.scorePercent());
        assertTrue(received.canDecide(1000L));
        ConnectionRequest sent = ConnectionRequest.fromMatch(match(Side.REQUESTED, Side.NONE));
        assertEquals(ConnectionRequest.Direction.SENT, sent.direction);
        assertEquals("", sent.message);
        assertEquals(ConnectionRequest.Status.ACCEPTED,
                ConnectionRequest.fromMatch(match(Side.REQUESTED, Side.ACCEPTED)).status(1000L));
        assertEquals(ConnectionRequest.Status.DECLINED,
                ConnectionRequest.fromMatch(match(Side.REJECTED, Side.REQUESTED)).status(1000L));
        assertFalse(ConnectionRequest.fromMatch(match(Side.REJECTED, Side.REQUESTED)).canDecide(1000L));
    }
}
