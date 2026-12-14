package com.jiran.app.ui.gallery;

import com.jiran.app.data.MatchProfileRepository;
import com.jiran.app.ui.match.MatchFragment;

/** Housemates start with in-memory answers; no Firebase calls. */
public final class SampleMatchFragment extends MatchFragment {
    @Override protected MatchProfileRepository createRepository() { return SampleMatchProfileRepository.INSTANCE; }

    @Override protected void openQuestions() {
        getParentFragmentManager().beginTransaction()
                .replace(android.R.id.content, new SampleMatchQuestionsFragment())
                .addToBackStack(null).commit();
    }
}
