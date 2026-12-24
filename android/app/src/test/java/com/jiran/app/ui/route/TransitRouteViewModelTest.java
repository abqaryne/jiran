package com.jiran.app.ui.route;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.TransitRouteGateway;
import com.jiran.app.domain.rooms.TransitRoute;
import com.jiran.app.domain.rooms.TransitRouteTest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

/** E4.4: every state of the route page. */
public class TransitRouteViewModelTest {
    @Rule public final InstantTaskExecutorRule instant = new InstantTaskExecutorRule();
    private final List<TransitRouteGateway.Callback> calls = new ArrayList<>();
    private TransitRouteViewModel model;

    @Before public void open() {
        model = new TransitRouteViewModel((listingId, roomId, callback) -> calls.add(callback), "l1", "r1");
    }

    @Test public void loadsOnceWhenThePageOpens() {
        assertEquals(TransitRouteViewModel.State.LOADING, model.state());
        assertEquals(1, calls.size());
        calls.get(0).success(TransitRoute.from(TransitRouteTest.trip()));
        assertEquals(TransitRouteViewModel.State.READY, model.state());
        assertNotNull(model.route());
    }

    @Test public void noTripAndNotAvailableAreNotErrors() {
        Map<String, Object> raw = TransitRouteTest.trip();
        raw.put("status", "unavailable");
        raw.put("reason", "missing_route");
        raw.put("steps", Collections.emptyList());
        calls.get(0).success(TransitRoute.from(raw));
        assertEquals(TransitRouteViewModel.State.NO_TRIP, model.state());
        model.load();
        calls.get(1).unavailable();
        assertEquals(TransitRouteViewModel.State.UNAVAILABLE, model.state());
    }

    @Test public void tryAgainIgnoresTheLateAnswer() {
        calls.get(0).failure();
        assertEquals(TransitRouteViewModel.State.ERROR, model.state());
        model.load();
        model.load();
        calls.get(1).success(TransitRoute.from(TransitRouteTest.trip()));
        assertEquals(TransitRouteViewModel.State.LOADING, model.state());
        assertNull(model.route());
    }
}
