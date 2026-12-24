package com.jiran.app.ui.rooms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.RoomCommuteGateway;
import org.junit.Rule;
import org.junit.Test;

public final class RoomCommuteViewModelTest {
    @Rule public InstantTaskExecutorRule instant = new InstantTaskExecutorRule();
    private RoomCommuteGateway.Callback pending;
    private int loads;

    private RoomCommuteViewModel model() {
        return new RoomCommuteViewModel((listing, room, callback) -> {
            loads++;
            pending = callback;
        });
    }

    @Test public void loadsOnceAndRetriesOnlyAfterAFailure() {
        RoomCommuteViewModel model = model();
        assertEquals(RoomCommuteViewModel.State.IDLE, model.state());
        model.start("listing", "room");
        model.start("listing", "room");
        model.retry();
        assertEquals(1, loads);
        RoomCommuteGateway.Callback first = pending;
        first.failure();
        assertEquals(RoomCommuteViewModel.State.ERROR, model.state());
        model.start("listing", "room");
        assertEquals(1, loads);
        model.retry();
        assertEquals(2, loads);
        first.unavailable();
        assertEquals(RoomCommuteViewModel.State.LOADING, model.state());
    }

    @Test public void theAppHasNoEstimatesUntilTheEndpointExists() {
        RoomCommuteViewModel model = new RoomCommuteViewModel(new RoomCommuteGateway.Unavailable());
        model.start("listing", "room");
        assertEquals(RoomCommuteViewModel.State.UNAVAILABLE, model.state());
        assertNull(model.summary());
    }
}
