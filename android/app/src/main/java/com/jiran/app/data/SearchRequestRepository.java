package com.jiran.app.data;

import com.jiran.app.domain.rooms.SearchReading;

/**
 * E3.5 plain-language search (FR6.1): sends a typed request to the Worker, which asks the AI for filters. It never
 * loads rooms; the student confirms the filters first. Callbacks arrive on the main thread.
 */
public interface SearchRequestRepository {

    /** UNAVAILABLE covers no connection, no Worker address, a busy AI and an unusable answer: the way out is the same. */
    enum Problem { UNAVAILABLE, SIGN_IN }

    interface Callback {
        void understood(SearchReading reading);

        void failed(Problem problem);
    }

    /** @param language "en" or "ms" */
    void read(String text, String language, Callback callback);
}
