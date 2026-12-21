package com.jiran.app.domain.request;

import com.jiran.app.domain.match.MatchCandidate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * FR3.3: one Connection request as the Messages screen shows it. The same model serves a request to a Host
 * (listingRequests, E4.3) and a request from a Match (matches, E6.4), so both use one accept and decline path.
 * Only Match-stage fields are carried (PRD "What another person can see, by stage"): initials, faculty, year,
 * lifestyle tags, score and the message. Never a name, photo, phone, address or budget.
 */
public final class ConnectionRequest {
    /** An unanswered request expires 14 days after it was sent, checked on read (E5.1 constraint). */
    public static final long EXPIRY_MILLIS = 14L * 24 * 60 * 60 * 1000;

    public enum Source { LISTING, MATCH }
    public enum Direction { RECEIVED, SENT }
    public enum Status { PENDING, ACCEPTED, DECLINED, CANCELLED, EXPIRED }

    public final String id;
    public final Source source;
    public final Direction direction;
    public final String otherUid;
    public final String initials;
    public final String faculty;
    /** 0 when unknown. */
    public final int year;
    public final List<String> lifestyleTags;
    /** Match score in basis points (0 to 10000) from the server, or null when there is none yet. */
    public final Integer scoreBasisPoints;
    /** "master", "medium" or "small" for a request about one Room, otherwise null. */
    public final String roomType;
    /** Public place shown on a sent request (Building or area name), or null. */
    public final String place;
    public final String message;
    private final Status storedStatus;
    public final long createdAtMillis;

    public ConnectionRequest(String id, Source source, Direction direction, String otherUid, String initials,
            String faculty, int year, List<String> lifestyleTags, Integer scoreBasisPoints, String roomType,
            String place, String message, Status storedStatus, long createdAtMillis) {
        if (id == null || id.isEmpty() || source == null || direction == null || otherUid == null || otherUid.isEmpty()
                || storedStatus == null || storedStatus == Status.EXPIRED || message == null
                || (scoreBasisPoints != null && (scoreBasisPoints < 0 || scoreBasisPoints > 10000))) {
            throw new IllegalArgumentException("Invalid request");
        }
        this.id = id;
        this.source = source;
        this.direction = direction;
        this.otherUid = otherUid;
        this.initials = initials == null || initials.isEmpty() ? "?" : initials;
        this.faculty = faculty == null ? "" : faculty;
        this.year = year;
        this.lifestyleTags = Collections.unmodifiableList(new ArrayList<>(lifestyleTags == null
                ? Collections.<String>emptyList() : lifestyleTags));
        this.scoreBasisPoints = scoreBasisPoints;
        this.roomType = roomType;
        this.place = place;
        this.message = message;
        this.storedStatus = storedStatus;
        this.createdAtMillis = createdAtMillis;
    }

    /** What the screen shows: a pending request older than 14 days reads as expired. */
    public Status status(long nowMillis) {
        if (storedStatus == Status.PENDING && nowMillis - createdAtMillis >= EXPIRY_MILLIS) {
            return Status.EXPIRED;
        }
        return storedStatus;
    }

    /** Only the receiver of a live pending request may accept or decline it. */
    public boolean canDecide(long nowMillis) {
        return direction == Direction.RECEIVED && status(nowMillis) == Status.PENDING;
    }

    /** Whole-percent score for the label ("86% match"), or null. */
    public Integer scorePercent() {
        return scoreBasisPoints == null ? null : Math.round(scoreBasisPoints / 100f);
    }

    /**
     * A request from a Match (E6.4) as the inbox shows it, or null when neither side has asked. The sender's
     * side is "requested"; the receiver's side "accepted" connects and "rejected" declines.
     */
    public static ConnectionRequest fromMatch(MatchCandidate match) {
        boolean received = match.theirs == MatchCandidate.Side.REQUESTED;
        if (!received && match.mine != MatchCandidate.Side.REQUESTED) { return null; }
        MatchCandidate.Side answer = received ? match.mine : match.theirs;
        Status status = answer == MatchCandidate.Side.ACCEPTED ? Status.ACCEPTED
                : answer == MatchCandidate.Side.REJECTED ? Status.DECLINED : Status.PENDING;
        return new ConnectionRequest(match.matchId, Source.MATCH, received ? Direction.RECEIVED : Direction.SENT,
                match.otherUid, match.initials, match.faculty, match.year, match.lifestyleTags,
                match.scoreBasisPoints, null, null, received ? match.theirMessage : "", status,
                match.updatedAtMillis);
    }

    /** Stored status names: listingRequests uses "rejected" for a decline. */
    public static Status fromStored(String value) {
        if ("pending".equals(value)) { return Status.PENDING; }
        if ("accepted".equals(value)) { return Status.ACCEPTED; }
        if ("rejected".equals(value)) { return Status.DECLINED; }
        if ("cancelled".equals(value)) { return Status.CANCELLED; }
        throw new IllegalArgumentException("Unknown request status");
    }
}
