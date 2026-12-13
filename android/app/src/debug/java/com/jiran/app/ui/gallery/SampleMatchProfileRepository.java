package com.jiran.app.ui.gallery;

import com.jiran.app.data.MatchProfileRepository;
import com.jiran.app.domain.match.MatchAnswers;

/** In-memory answers for the offline Housemates preview. Fictional profile budget RM400 to RM600. */
final class SampleMatchProfileRepository implements MatchProfileRepository {
    static final SampleMatchProfileRepository INSTANCE = new SampleMatchProfileRepository();
    private MatchAnswers saved;

    @Override public void load(Callback<Loaded> callback) {
        callback.success(new Loaded(saved == null ? new MatchAnswers() : saved.copy(), saved != null, 40000L, 60000L));
    }

    @Override public void save(MatchAnswers answers, Callback<Void> callback) {
        saved = answers.copy();
        callback.success(null);
    }
}
