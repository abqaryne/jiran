package com.jiran.app.ui.gallery;

import android.content.Intent;
import com.jiran.app.data.MatchListRepository;
import com.jiran.app.data.MatchProfileRepository;
import com.jiran.app.ui.match.MatchConnectSheet;
import com.jiran.app.ui.match.MatchFragment;
import com.jiran.app.ui.match.MatchProfileFragment;

/** Housemates start and Match list with in-memory answers and fictional Matches; no Firebase calls. */
public final class SampleMatchFragment extends MatchFragment {
    @Override protected MatchProfileRepository createRepository() { return SampleMatchProfileRepository.INSTANCE; }
    @Override protected MatchListRepository createListRepository() { return SampleMatchListRepository.INSTANCE; }

    @Override protected void openProfile(String matchId) {
        SampleMatchProfileFragment profile = new SampleMatchProfileFragment();
        profile.setArguments(MatchProfileFragment.args(matchId));
        getParentFragmentManager().beginTransaction().replace(android.R.id.content, profile)
                .addToBackStack(null).commit();
    }

    @Override protected void openConnect(String matchId) {
        SampleMatchConnectSheet sheet = new SampleMatchConnectSheet();
        sheet.setArguments(MatchConnectSheet.args(matchId));
        sheet.show(getChildFragmentManager(), "connect");
    }

    @Override protected void openGroupScreen(int destination) {
        startActivity(GroupPreviewActivity.intent(requireContext(), destination));
    }

    @Override protected void openRequests() { startActivity(new Intent(requireContext(), MessagesPreviewActivity.class)); }

    @Override protected void openQuestions() {
        getParentFragmentManager().beginTransaction()
                .replace(android.R.id.content, new SampleMatchQuestionsFragment())
                .addToBackStack(null).commit();
    }
}
