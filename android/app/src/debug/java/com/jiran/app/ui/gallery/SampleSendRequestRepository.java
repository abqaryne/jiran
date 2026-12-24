package com.jiran.app.ui.gallery;

import com.jiran.app.data.SendRequestRepository;
import java.util.HashMap;
import java.util.Map;

/** In-memory request for the offline Send request preview. */
final class SampleSendRequestRepository implements SendRequestRepository {
    static final SampleSendRequestRepository INSTANCE = new SampleSendRequestRepository();
    private final Map<String, String> statuses = new HashMap<>();

    void reset() { statuses.clear(); }

    @Override public void load(String listingId, Callback<String> callback) { callback.success(statuses.get(listingId)); }

    @Override public void send(String listingId, String hostUid, String message, Callback<Void> callback) {
        statuses.put(listingId, "pending");
        SampleRequestsRepository.INSTANCE.addSent(listingId, message);
        callback.success(null);
    }

    @Override public void cancel(String listingId, Callback<Void> callback) {
        statuses.put(listingId, "cancelled");
        SampleRequestsRepository.INSTANCE.removeSent(listingId);
        callback.success(null);
    }
}
