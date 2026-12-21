package com.jiran.app.data;

/**
 * E4.3: the signed-in student's own request about one Listing, at
 * {@code listingRequests/{listingId}_{requesterUid}}. The deterministic ID allows one request per Listing.
 */
public interface SendRequestRepository {
    enum Problem { SIGN_IN_REQUIRED, NETWORK, NOT_ACCEPTING, DENIED }

    interface Callback<T> {
        void success(T value);
        void failure(Problem problem);
    }

    /** The current request status ("pending", "accepted", "rejected", "cancelled"), or null when none was sent. */
    void load(String listingId, Callback<String> callback);

    void send(String listingId, String hostUid, String message, Callback<Void> callback);

    void cancel(String listingId, Callback<Void> callback);
}
