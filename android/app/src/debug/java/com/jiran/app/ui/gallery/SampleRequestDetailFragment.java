package com.jiran.app.ui.gallery;

import com.jiran.app.data.ConnectionGateway;
import com.jiran.app.data.RequestsRepository;
import com.jiran.app.ui.messages.RequestDetailFragment;

/** Request detail with fictional data; no Firebase calls. */
public final class SampleRequestDetailFragment extends RequestDetailFragment {
    @Override protected RequestsRepository createRepository() { return SampleRequestsRepository.INSTANCE; }
    @Override protected ConnectionGateway createGateway() { return new ConnectionGateway.Unavailable(); }
    @Override protected void closeScreen() { getParentFragmentManager().popBackStack(); }
}
