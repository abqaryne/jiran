package com.jiran.app.ui.gallery;

import android.content.Intent;
import com.jiran.app.data.MatchListRepository;
import com.jiran.app.ui.match.MatchConnectSheet;
import com.jiran.app.ui.match.MatchProfileFragment;

/** Match profile with fictional data; no Firebase calls. */
public final class SampleMatchProfileFragment extends MatchProfileFragment {
    @Override protected MatchListRepository createRepository() { return SampleMatchListRepository.INSTANCE; }
    @Override protected void closeScreen() { getParentFragmentManager().popBackStack(); }
    @Override protected void openConnect(String id) {
        SampleMatchConnectSheet sheet = new SampleMatchConnectSheet();
        sheet.setArguments(MatchConnectSheet.args(id));
        sheet.show(getChildFragmentManager(), "connect");
    }
    @Override protected void openRequests() { startActivity(new Intent(requireContext(), MessagesPreviewActivity.class)); }
}
