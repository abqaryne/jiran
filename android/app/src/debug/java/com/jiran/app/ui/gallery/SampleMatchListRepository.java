package com.jiran.app.ui.gallery;

import com.jiran.app.data.MatchListRepository;
import com.jiran.app.domain.match.MatchCandidate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Fictional Matches with fake scores for the offline Housemates preview (E6.4 uses fake scores until the E6.2
 * server writes {@code matches}). Connect and Pass stay in memory. No real student data.
 */
final class SampleMatchListRepository implements MatchListRepository {
    // FACTORS first: INSTANCE's constructor uses it.
    private static final List<String> FACTORS = Arrays.asList(
            "sleep", "cleanliness", "noise", "cooking", "smoking", "pets", "budget");
    static final SampleMatchListRepository INSTANCE = new SampleMatchListRepository();
    private final List<MatchCandidate> matches = new ArrayList<>();

    private SampleMatchListRepository() { reset(); }

    void reset() {
        long now = System.currentTimeMillis();
        matches.clear();
        matches.add(match("sample-match-sa", "sample-sa", "SA", "FSKTM", 2,
                Arrays.asList("sleeps_early", "tidy", "cooks_often", "non_smoker", "no_pets"), 8600,
                new Integer[] {9500, 9000, 8000, 7000, 10000, 10000, 8500}, MatchCandidate.Side.NONE,
                MatchCandidate.Side.NONE, null, now));
        matches.add(match("sample-match-nk", "sample-nk", "NK", "Business", 3,
                Arrays.asList("cooks_often", "social", "non_smoker"), 7800,
                new Integer[] {6000, 7500, 2000, 9000, 10000, 10000, 7000}, MatchCandidate.Side.NONE,
                MatchCandidate.Side.NONE, null, now));
        matches.add(match("sample-match-hz", "sample-hz", "HZ", "Engineering", 1,
                Arrays.asList("night_owl", "quiet"), 7200,
                new Integer[] {5000, 8000, 9000, 5000, 10000, 0, 9000}, MatchCandidate.Side.NONE,
                MatchCandidate.Side.REQUESTED, "Hi! Our budgets are close. Want to chat?", now - 3600_000L));
        matches.add(match("sample-match-ar", "sample-ar", "AR", "FSKTM", 3,
                Arrays.asList("tidy", "quiet"), 6900,
                new Integer[] {8000, 9500, 7000, 4000, 10000, 10000, 3000}, MatchCandidate.Side.REQUESTED,
                MatchCandidate.Side.NONE, null, now - 7200_000L));
        matches.add(match("sample-match-fa", "sample-fa", "FA", "Science", 2,
                Arrays.asList("rarely_cooks"), null,
                new Integer[] {7000, null, 6000, 8000, 10000, 10000, 5000}, MatchCandidate.Side.NONE,
                MatchCandidate.Side.NONE, null, now));
    }

    private static MatchCandidate match(String id, String uid, String initials, String faculty, int year,
            List<String> tags, Integer score, Integer[] similarity, MatchCandidate.Side mine,
            MatchCandidate.Side theirs, String message, long updated) {
        List<MatchCandidate.Factor> factors = new ArrayList<>();
        List<MatchCandidate.Reason> reasons = new ArrayList<>();
        for (int i = 0; i < FACTORS.size(); i++) {
            factors.add(new MatchCandidate.Factor(FACTORS.get(i), similarity[i]));
            if (similarity[i] == null) { continue; }
            // Same thresholds as E6.2: similar >= 7500, different <= 2500.
            String code = similarity[i] >= 7500 ? "similar" : similarity[i] <= 2500 ? "different" : "partial_overlap";
            reasons.add(new MatchCandidate.Reason(FACTORS.get(i), code));
        }
        return new MatchCandidate(id, uid, initials, faculty, year, tags, score, factors, reasons, mine, theirs,
                message, updated);
    }

    @Override public void load(Callback<Loaded> callback) { callback.success(new Loaded("FSKTM", matches)); }

    @Override public void connect(MatchCandidate match, String message, Callback<Void> callback) {
        set(match, MatchCandidate.Side.REQUESTED);
        SampleRequestsRepository.INSTANCE.addSent(match, message);
        callback.success(null);
    }

    @Override public void pass(MatchCandidate match, Callback<Void> callback) {
        set(match, MatchCandidate.Side.REJECTED);
        callback.success(null);
    }

    private void set(MatchCandidate match, MatchCandidate.Side side) {
        for (int i = 0; i < matches.size(); i++) {
            if (matches.get(i).matchId.equals(match.matchId)) { matches.set(i, matches.get(i).withMine(side)); }
        }
    }
}
