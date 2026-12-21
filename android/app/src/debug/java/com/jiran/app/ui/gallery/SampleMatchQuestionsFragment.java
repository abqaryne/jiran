package com.jiran.app.ui.gallery;

import com.jiran.app.data.MatchProfileRepository;
import com.jiran.app.ui.match.MatchQuestionsFragment;

/** The seven questions with in-memory answers; no Firebase calls. */
public final class SampleMatchQuestionsFragment extends MatchQuestionsFragment {
    @Override protected MatchProfileRepository createRepository() { return SampleMatchProfileRepository.INSTANCE; }

    @Override protected void closeScreen() { getParentFragmentManager().popBackStack(); }
}
