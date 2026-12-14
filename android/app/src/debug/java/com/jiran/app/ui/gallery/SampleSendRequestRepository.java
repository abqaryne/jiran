package com.jiran.app.ui.gallery;

import com.jiran.app.data.SendRequestRepository;

/** In-memory request for the offline Send request preview. */
final class SampleSendRequestRepository implements SendRequestRepository {
    static final SampleSendRequestRepository INSTANCE = new SampleSendRequestRepository();
    String status;

    @Override public void load(String listingId, Callback<String> callback) { callback.success(status); }

    @Override public void send(String listingId, String hostUid, String message, Callback<Void> callback) {
        status = "pending";
        callback.success(null);
    }

    @Override public void cancel(String listingId, Callback<Void> callback) {
        status = "cancelled";
        callback.success(null);
    }
}
