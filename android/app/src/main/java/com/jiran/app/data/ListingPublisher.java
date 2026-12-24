package com.jiran.app.data;

/** E2.2: makes a saved draft public. Only the server can do this, because Rules cannot add up the Rooms. */
public interface ListingPublisher {
    /** INCOMPLETE: the stored draft does not meet the publication rules. NOT_AVAILABLE: this build has no server address. */
    enum Problem { INCOMPLETE, NOT_AVAILABLE, AUTH, FAILED }

    /** Called on the main thread. */
    interface Callback {
        void published();

        void failed(Problem problem);
    }

    void publish(String listingId, Callback callback);
}
