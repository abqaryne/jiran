package com.jiran.app.ui.gallery;

import com.jiran.app.data.MatchListRepository;
import com.jiran.app.ui.match.MatchConnectSheet;

/** Connect sheet with fictional data; no Firebase calls. */
public final class SampleMatchConnectSheet extends MatchConnectSheet {
    @Override protected MatchListRepository createRepository() { return SampleMatchListRepository.INSTANCE; }
}
