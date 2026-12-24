package com.jiran.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.Map;
import org.junit.Test;

public final class WorkerListingPublisherTest {
    @Test
    public void acceptsOnlyAnActiveListing() {
        assertEquals(true, WorkerListingPublisher.active(Map.of("listingId", "l1", "status", "active")));
        assertThrows(IllegalArgumentException.class, () -> WorkerListingPublisher.active(Map.of("status", "draft")));
        assertThrows(IllegalArgumentException.class, () -> WorkerListingPublisher.active(null));
    }

    @Test
    public void tellsTheHostWhatCanBeDone() {
        assertEquals(ListingPublisher.Problem.INCOMPLETE, WorkerListingPublisher.problem(WorkerApi.Problem.CONFLICT));
        assertEquals(ListingPublisher.Problem.AUTH, WorkerListingPublisher.problem(WorkerApi.Problem.AUTH));
        assertEquals(ListingPublisher.Problem.NOT_AVAILABLE, WorkerListingPublisher.problem(WorkerApi.Problem.NOT_CONFIGURED));
        assertEquals(ListingPublisher.Problem.FAILED, WorkerListingPublisher.problem(WorkerApi.Problem.NETWORK));
        assertEquals(ListingPublisher.Problem.FAILED, WorkerListingPublisher.problem(WorkerApi.Problem.DENIED));
    }
}
