package com.jiran.app.data;

import java.util.Collections;
import java.util.Map;

/** E2.2: live {@link ListingPublisher} on {@code POST /listings/{id}/publish} of the Worker. Safe to repeat. */
public final class WorkerListingPublisher implements ListingPublisher {
    @Override
    public void publish(String listingId, Callback callback) {
        WorkerApi.post("/listings/" + listingId + "/publish", Collections.emptyMap(), WorkerListingPublisher::active,
                new WorkerApi.Callback<Boolean>() {
                    @Override
                    public void success(Boolean ignored) {
                        callback.published();
                    }

                    @Override
                    public void failure(WorkerApi.Problem problem) {
                        callback.failed(problem(problem));
                    }
                });
    }

    static boolean active(Object payload) {
        if (!(payload instanceof Map) || !"active".equals(((Map<?, ?>) payload).get("status"))) {
            throw new IllegalArgumentException("Invalid publish response");
        }
        return true;
    }

    static Problem problem(WorkerApi.Problem problem) {
        switch (problem) {
            case CONFLICT: return Problem.INCOMPLETE;
            case AUTH: return Problem.AUTH;
            case NOT_CONFIGURED: return Problem.NOT_AVAILABLE;
            default: return Problem.FAILED;
        }
    }
}
