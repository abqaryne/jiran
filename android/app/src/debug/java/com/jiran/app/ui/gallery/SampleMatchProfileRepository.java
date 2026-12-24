package com.jiran.app.ui.gallery;

import com.jiran.app.data.MatchProfileRepository;
import com.jiran.app.domain.match.MatchAnswers;

/** In-memory answers for the offline Housemates preview. Fictional profile budget RM400 to RM600. */
final class SampleMatchProfileRepository implements MatchProfileRepository {
    static final SampleMatchProfileRepository INSTANCE = new SampleMatchProfileRepository();
    private MatchAnswers saved;

    /** A new student: no question answered yet. */
    void reset() { saved = null; }

    /** Fictional complete answers, so the preview opens on the Match list. */
    void fillSample() {
        MatchAnswers answers = new MatchAnswers();
        answers.sleep = MatchAnswers.Sleep.BEFORE_11PM.minutes;
        answers.cleanliness = 3;
        answers.noise = 3;
        answers.cooking = 2;
        answers.smoking = false;
        answers.pets = false;
        answers.budgetMinSen = 40000L;
        answers.budgetMaxSen = 55000L;
        saved = answers;
    }

    @Override public void load(Callback<Loaded> callback) {
        callback.success(new Loaded(saved == null ? new MatchAnswers() : saved.copy(), saved != null, 40000L, 60000L));
    }

    @Override public void save(MatchAnswers answers, Callback<Void> callback) {
        saved = answers.copy();
        callback.success(null);
    }
}
