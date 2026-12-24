package com.jiran.app.domain.match;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * FR3.2 and FR3.3: one Match as the Housemates list and the Match profile show it (E6.4). Only Match-stage fields
 * (PRD "What another person can see, by stage"): initials, faculty, year, lifestyle tags, score and reasons.
 * Never a name, photo, phone, address, budget or the other student's raw answers. The score comes from the server
 * (E6.2); this class never computes it.
 */
public final class MatchCandidate {
    /** One side of {@code matches/{uidA_uidB}}: statusA or statusB. */
    public enum Side { NONE, REQUESTED, ACCEPTED, REJECTED }

    /** What the student can do with this Match now. */
    public enum State {
        /** Neither side acted: Connect or Pass. */
        OPEN,
        /** I sent a request and wait for an answer. */
        REQUESTED,
        /** The other student sent me a request: answer it in Messages (E5.1). */
        INCOMING,
        /** One side requested and the other accepted. */
        CONNECTED,
        /** I passed or declined, or the other side did: hidden from the list. */
        CLOSED
    }

    /** A factor and how close the two answers are, from the server breakdown. */
    public static final class Factor {
        public final String name;
        /** Always null for stored Matches (E6.2): it would show how the other student answered. */
        public final Integer similarityBasisPoints;

        public Factor(String name, Integer similarityBasisPoints) {
            if (name == null || name.isEmpty()
                    || (similarityBasisPoints != null && (similarityBasisPoints < 0 || similarityBasisPoints > 10000))) {
                throw new IllegalArgumentException("Invalid factor");
            }
            this.name = name;
            this.similarityBasisPoints = similarityBasisPoints;
        }
    }

    /** The level of one factor: "similar", "partial_overlap", "different", or null when an answer is missing. */
    public String level(String factor) {
        for (Reason reason : reasons) {
            if (reason.factor.equals(factor)) { return reason.code; }
        }
        return null;
    }

    /** A rule reason code for one factor: "similar", "partial_overlap" or "different" (E6.2). */
    public static final class Reason {
        public final String factor;
        public final String code;

        public Reason(String factor, String code) {
            if (factor == null || !("similar".equals(code) || "partial_overlap".equals(code)
                    || "different".equals(code))) {
                throw new IllegalArgumentException("Invalid reason");
            }
            this.factor = factor;
            this.code = code;
        }
    }

    public final String matchId;
    public final String otherUid;
    public final String initials;
    public final String faculty;
    /** 0 when unknown. */
    public final int year;
    public final List<String> lifestyleTags;
    /** 0 to 10000 from the server, or null: "not enough data", never 0. */
    public final Integer scoreBasisPoints;
    public final List<Factor> factors;
    public final List<Reason> reasons;
    public final MatchReasons aiReasons;
    public final Side mine;
    public final Side theirs;
    /** The other student's request message when they connected first, else empty. */
    public final String theirMessage;
    /** When either side last changed the Match (server time), 0 when unknown; a request expires 14 days later. */
    public final long updatedAtMillis;

    public MatchCandidate(String matchId, String otherUid, String initials, String faculty, int year,
            List<String> lifestyleTags, Integer scoreBasisPoints, List<Factor> factors, List<Reason> reasons,
            Side mine, Side theirs, String theirMessage, long updatedAtMillis) {
        this(matchId, otherUid, initials, faculty, year, lifestyleTags, scoreBasisPoints, factors, reasons,
                mine, theirs, theirMessage, updatedAtMillis, MatchReasons.RULES);
    }

    public MatchCandidate(String matchId, String otherUid, String initials, String faculty, int year,
            List<String> lifestyleTags, Integer scoreBasisPoints, List<Factor> factors, List<Reason> reasons,
            Side mine, Side theirs, String theirMessage, long updatedAtMillis, MatchReasons aiReasons) {
        if (matchId == null || matchId.isEmpty() || otherUid == null || otherUid.isEmpty() || mine == null
                || theirs == null || (scoreBasisPoints != null && (scoreBasisPoints < 0 || scoreBasisPoints > 10000))) {
            throw new IllegalArgumentException("Invalid match");
        }
        this.matchId = matchId;
        this.otherUid = otherUid;
        this.initials = initials == null || initials.isEmpty() ? "?" : initials;
        this.faculty = faculty == null ? "" : faculty;
        this.year = year;
        this.lifestyleTags = copy(lifestyleTags);
        this.scoreBasisPoints = scoreBasisPoints;
        this.factors = copy(factors);
        this.reasons = copy(reasons);
        this.aiReasons = scored() && !this.reasons.isEmpty() ? aiReasons : MatchReasons.RULES;
        this.mine = mine;
        this.theirs = theirs;
        this.theirMessage = theirMessage == null ? "" : theirMessage;
        this.updatedAtMillis = updatedAtMillis;
    }

    private static <T> List<T> copy(List<T> values) {
        return Collections.unmodifiableList(new ArrayList<>(values == null ? Collections.<T>emptyList() : values));
    }

    public boolean scored() { return scoreBasisPoints != null; }

    /** Whole-percent score ("86% match"), or null for "not enough data". */
    public Integer scorePercent() {
        return scoreBasisPoints == null ? null : Math.round(scoreBasisPoints / 100f);
    }

    public State state() {
        if (mine == Side.REJECTED || theirs == Side.REJECTED) { return State.CLOSED; }
        if ((mine == Side.REQUESTED && theirs == Side.ACCEPTED) || (mine == Side.ACCEPTED && theirs == Side.REQUESTED)) {
            return State.CONNECTED;
        }
        if (mine == Side.REQUESTED) { return State.REQUESTED; }
        if (theirs == Side.REQUESTED) { return State.INCOMING; }
        return State.OPEN;
    }

    /** Connect is offered only on an open Match. */
    public boolean canConnect() { return state() == State.OPEN; }

    /** Pass hides an open Match; a sent request is withdrawn the same way. */
    public boolean canPass() { return state() == State.OPEN || state() == State.REQUESTED; }

    /** The reason for one factor, or null. */
    public Reason reason(String factor) {
        for (Reason reason : reasons) {
            if (reason.factor.equals(factor)) { return reason; }
        }
        return null;
    }

    public MatchCandidate withMine(Side side) {
        return new MatchCandidate(matchId, otherUid, initials, faculty, year, lifestyleTags, scoreBasisPoints,
                factors, reasons, side, theirs, theirMessage, updatedAtMillis, aiReasons);
    }

    public static Side side(String stored) {
        if (stored == null || "none".equals(stored)) { return Side.NONE; }
        if ("requested".equals(stored)) { return Side.REQUESTED; }
        if ("accepted".equals(stored)) { return Side.ACCEPTED; }
        if ("rejected".equals(stored)) { return Side.REJECTED; }
        throw new IllegalArgumentException("Unknown match status");
    }

    public static String stored(Side side) {
        switch (side) {
            case REQUESTED: return "requested";
            case ACCEPTED: return "accepted";
            case REJECTED: return "rejected";
            default: return "none";
        }
    }
}
