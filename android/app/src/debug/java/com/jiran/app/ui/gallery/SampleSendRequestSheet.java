package com.jiran.app.ui.gallery;

import com.jiran.app.data.SendRequestRepository;
import com.jiran.app.ui.request.SendRequestSheet;

/** Send request with an in-memory request; no Firebase calls. */
public final class SampleSendRequestSheet extends SendRequestSheet {
    @Override protected SendRequestRepository createRepository() { return SampleSendRequestRepository.INSTANCE; }
}
