package com.jiran.app.domain.match;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * E6.4 list order: the server score (E6.2) from high to low, ties by the other student's ID, then Matches with
 * "not enough data" by ID. Passed, declined and closed Matches are hidden. At most {@link #LIMIT} are shown, no paging.
 */
public final class MatchRanking {
    public static final int LIMIT = 20;

    public enum Filter { ALL, SAME_FACULTY, SIMILAR_BUDGET }

    private MatchRanking() { }

    public static List<MatchCandidate> visible(List<MatchCandidate> all, Filter filter, String myFaculty) {
        List<MatchCandidate> kept = new ArrayList<>();
        for (MatchCandidate candidate : all) {
            if (candidate.state() != MatchCandidate.State.CLOSED && keeps(candidate, filter, myFaculty)) {
                kept.add(candidate);
            }
        }
        Collections.sort(kept, (left, right) -> {
            if (left.scored() != right.scored()) { return left.scored() ? -1 : 1; }
            if (left.scored() && !left.scoreBasisPoints.equals(right.scoreBasisPoints)) {
                return Integer.compare(right.scoreBasisPoints, left.scoreBasisPoints);
            }
            return left.otherUid.compareTo(right.otherUid);
        });
        return Collections.unmodifiableList(new ArrayList<>(kept.subList(0, Math.min(LIMIT, kept.size()))));
    }

    private static boolean keeps(MatchCandidate candidate, Filter filter, String myFaculty) {
        switch (filter) {
            case SAME_FACULTY:
                return myFaculty != null && !myFaculty.isEmpty() && myFaculty.equalsIgnoreCase(candidate.faculty);
            case SIMILAR_BUDGET:
                // Uses the rule reason code only; neither budget is shown (PRD: budget is hidden at the Match stage).
                MatchCandidate.Reason budget = candidate.reason("budget");
                return budget != null && "similar".equals(budget.code);
            default:
                return true;
        }
    }
}
