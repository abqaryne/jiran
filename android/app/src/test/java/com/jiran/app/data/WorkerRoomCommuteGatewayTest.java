package com.jiran.app.data;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class WorkerRoomCommuteGatewayTest {
    @Test
    public void tryAgainIsOfferedOnlyWhenItCanHelp() {
        assertTrue(WorkerRoomCommuteGateway.canRetry(CommuteApi.Problem.NETWORK));
        assertTrue(WorkerRoomCommuteGateway.canRetry(CommuteApi.Problem.LIMIT));
        assertTrue(WorkerRoomCommuteGateway.canRetry(CommuteApi.Problem.UNAVAILABLE));
        assertTrue(WorkerRoomCommuteGateway.canRetry(CommuteApi.Problem.AUTH));
        assertFalse(WorkerRoomCommuteGateway.canRetry(CommuteApi.Problem.NOT_CONFIGURED));
        assertFalse(WorkerRoomCommuteGateway.canRetry(CommuteApi.Problem.DENIED));
        assertFalse(WorkerRoomCommuteGateway.canRetry(CommuteApi.Problem.FACULTY_REQUIRED));
    }
}
