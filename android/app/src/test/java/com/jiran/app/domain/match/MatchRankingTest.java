package com.jiran.app.domain.match;

import static org.junit.Assert.assertEquals;

import com.jiran.app.domain.match.MatchCandidate.Side;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public final class MatchRankingTest {
    private static List<String> uids(List<MatchCandidate> matches) {
        List<String> ids = new ArrayList<>();
        for (MatchCandidate match : matches) { ids.add(match.otherUid); }
        return ids;
    }

    private static MatchCandidate match(String uid, Integer score) {
        return MatchCandidateTest.match(uid, score, Side.NONE, Side.NONE);
    }

    @Test public void ordersByScoreThenIdAndPutsNoScoreLast() {
        List<MatchCandidate> all = Arrays.asList(match("d", null), match("c", 7800), match("b", 8600),
                match("a", 7800), match("e", 0));
        assertEquals(Arrays.asList("b", "a", "c", "e", "d"),
                uids(MatchRanking.visible(all, MatchRanking.Filter.ALL, "")));
    }

    @Test public void hidesClosedMatchesAndShowsAtMostTwenty() {
        List<MatchCandidate> all = new ArrayList<>();
        for (int i = 0; i < 25; i++) { all.add(match(String.format("u%02d", i), 5000 + i)); }
        all.add(MatchCandidateTest.match("passed", 9999, Side.REJECTED, Side.NONE));
        List<MatchCandidate> shown = MatchRanking.visible(all, MatchRanking.Filter.ALL, "");
        assertEquals(MatchRanking.LIMIT, shown.size());
        assertEquals("u24", shown.get(0).otherUid);
        assertEquals(-1, uids(shown).indexOf("passed"));
    }

    @Test public void filtersBySameFacultyAndSimilarBudgetCode() {
        MatchCandidate sameFaculty = new MatchCandidate("m1", "a", "SA", "fsktm", 2, null, 8000, null,
                Collections.singletonList(new MatchCandidate.Reason("budget", "different")), Side.NONE, Side.NONE,
                null, 0);
        MatchCandidate similarBudget = new MatchCandidate("m2", "b", "NK", "Business", 3, null, 7000, null,
                Collections.singletonList(new MatchCandidate.Reason("budget", "similar")), Side.NONE, Side.NONE,
                null, 0);
        List<MatchCandidate> all = Arrays.asList(sameFaculty, similarBudget);
        assertEquals(Collections.singletonList("a"),
                uids(MatchRanking.visible(all, MatchRanking.Filter.SAME_FACULTY, "FSKTM")));
        assertEquals(Collections.emptyList(), uids(MatchRanking.visible(all, MatchRanking.Filter.SAME_FACULTY, "")));
        assertEquals(Collections.singletonList("b"),
                uids(MatchRanking.visible(all, MatchRanking.Filter.SIMILAR_BUDGET, "FSKTM")));
    }
}
