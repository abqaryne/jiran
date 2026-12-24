package com.jiran.app.data;

import com.jiran.app.domain.match.MatchAnswers;

/** FR3.1: the signed-in student's own {@code matchProfiles/{uid}}. Owner-only in the Security Rules. */
public interface MatchProfileRepository {
    enum Problem { SIGN_IN_REQUIRED, NETWORK, DENIED }

    interface Callback<T> {
        void success(T value);
        void failure(Problem problem);
    }

    /** Saved answers (may be partial: a draft), or null when the student never started. */
    final class Loaded {
        public final MatchAnswers answers;
        public final boolean exists;
        /** Monthly Room budget from profile setup (E1.3), used as the budget default; null when not set. */
        public final Long profileBudgetMinSen;
        public final Long profileBudgetMaxSen;

        public Loaded(MatchAnswers answers, boolean exists, Long profileBudgetMinSen, Long profileBudgetMaxSen) {
            this.answers = answers;
            this.exists = exists;
            this.profileBudgetMinSen = profileBudgetMinSen;
            this.profileBudgetMaxSen = profileBudgetMaxSen;
        }
    }

    void load(Callback<Loaded> callback);

    /** Replaces the whole answers map, so a retake never keeps an old answer. */
    void save(MatchAnswers answers, Callback<Void> callback);

    /** All seven answers are saved and the student leaves the questions: the scores need an update (E6.2). */
    default void answersFinished() { }
}
