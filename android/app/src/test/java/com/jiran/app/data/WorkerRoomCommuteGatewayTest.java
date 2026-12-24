package com.jiran.app.data;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class WorkerRoomCommuteGatewayTest {
    @Test
    public void tryAgainIsOfferedOnlyWhenItCanHelp() {
        assertTrue(WorkerRoomCommuteGateway.canRetry(WorkerApi.Problem.NETWORK));
        assertTrue(WorkerRoomCommuteGateway.canRetry(WorkerApi.Problem.LIMIT));
        assertTrue(WorkerRoomCommuteGateway.canRetry(WorkerApi.Problem.UNAVAILABLE));
        assertTrue(WorkerRoomCommuteGateway.canRetry(WorkerApi.Problem.AUTH));
        assertFalse(WorkerRoomCommuteGateway.canRetry(WorkerApi.Problem.NOT_CONFIGURED));
        assertFalse(WorkerRoomCommuteGateway.canRetry(WorkerApi.Problem.DENIED));
        assertFalse(WorkerRoomCommuteGateway.canRetry(WorkerApi.Problem.CONFLICT));
    }
}
