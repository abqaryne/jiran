package com.jiran.app.ui.gallery;

import com.jiran.app.data.AiReportRepository;
import com.jiran.app.data.RoomsRepository;
import com.jiran.app.data.SearchRequestRepository;
import com.jiran.app.ui.rooms.PlainSearchFragment;

/** E3.5 offline preview: the AI search with a fixed answer. */
public final class SamplePlainSearchFragment extends PlainSearchFragment {
    @Override protected SearchRequestRepository createRepository() { return SampleSearch.INSTANCE; }

    @Override protected RoomsRepository createRoomsRepository() { return SampleSearch.INSTANCE; }

    @Override protected AiReportRepository createReportRepository() { return SampleAiReportRepository.INSTANCE; }

    @Override protected void closeSearch() { getParentFragmentManager().popBackStack(); }
}
