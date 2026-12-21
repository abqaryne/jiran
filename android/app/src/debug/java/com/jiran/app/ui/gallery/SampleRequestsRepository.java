package com.jiran.app.ui.gallery;

import com.jiran.app.data.RequestsRepository;
import com.jiran.app.domain.request.ConnectionRequest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Fictional requests for the offline Messages preview; decisions stay in memory. */
final class SampleRequestsRepository implements RequestsRepository {
    static final SampleRequestsRepository INSTANCE = new SampleRequestsRepository();
    private static final long DAY = 24L * 60 * 60 * 1000;
    private final List<ConnectionRequest> received = new ArrayList<>();
    private final List<ConnectionRequest> sent = new ArrayList<>();

    private SampleRequestsRepository() { reset(); }

    void reset() {
        long now = System.currentTimeMillis();
        received.clear();
        sent.clear();
        received.add(new ConnectionRequest("sample-match-sa", ConnectionRequest.Source.MATCH,
                ConnectionRequest.Direction.RECEIVED, "sample-sa", "SA", "FSKTM", 2,
                Arrays.asList("Sleeps early", "Tidy", "Non-smoker"), 8600, null, null,
                "Hi! We both sleep early and our budgets match.", ConnectionRequest.Status.PENDING, now - 3600_000L));
        received.add(new ConnectionRequest("sample-listing-ml", ConnectionRequest.Source.LISTING,
                ConnectionRequest.Direction.RECEIVED, "sample-ml", "ML", "FSKTM", 2,
                Arrays.asList("Sleeps early", "Tidy", "Cooks often", "Non-smoker", "No pets"), null, "small", null,
                "Hi, is this room still available? I can view this weekend.", ConnectionRequest.Status.PENDING,
                now - 2 * 3600_000L));
        sent.add(new ConnectionRequest("sample-sent-ar", ConnectionRequest.Source.LISTING,
                ConnectionRequest.Direction.SENT, "sample-ar", "AR", "", 0, null, null, "small",
                "Fictional Sample Home 01", "Hello, is the Small room free?", ConnectionRequest.Status.PENDING,
                now - 2 * 3600_000L));
        sent.add(new ConnectionRequest("sample-sent-nk", ConnectionRequest.Source.LISTING,
                ConnectionRequest.Direction.SENT, "sample-nk", "NK", "", 0, null, null, "medium",
                "Fictional Sample Home 07", "Hello, can I view the Medium room?", ConnectionRequest.Status.PENDING,
                now - DAY));
        sent.add(new ConnectionRequest("sample-sent-hz", ConnectionRequest.Source.LISTING,
                ConnectionRequest.Direction.SENT, "sample-hz", "HZ", "", 0, null, null, "master",
                "Fictional Sample Home 04", "Hi, is the Master room free?", ConnectionRequest.Status.DECLINED,
                now - 3 * DAY));
        sent.add(new ConnectionRequest("sample-sent-old", ConnectionRequest.Source.LISTING,
                ConnectionRequest.Direction.SENT, "sample-old", "FA", "", 0, null, null, "small",
                "Fictional Sample Home 10", "Hello!", ConnectionRequest.Status.PENDING, now - 15 * DAY));
    }

    @Override public void load(Callback<Inbox> callback) { callback.success(new Inbox(received, sent)); }

    @Override public void decide(ConnectionRequest request, boolean accept, Callback<Void> callback) {
        for (int i = 0; i < received.size(); i++) {
            ConnectionRequest old = received.get(i);
            if (old.id.equals(request.id)) {
                received.set(i, new ConnectionRequest(old.id, old.source, old.direction, old.otherUid, old.initials,
                        old.faculty, old.year, old.lifestyleTags, old.scoreBasisPoints, old.roomType, old.place,
                        old.message, accept ? ConnectionRequest.Status.ACCEPTED : ConnectionRequest.Status.DECLINED,
                        old.createdAtMillis));
            }
        }
        callback.success(null);
    }
}
