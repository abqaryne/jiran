package com.jiran.app.domain.rooms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/** E4.4: the answer of POST /transit-route, as in docs/engineering/api-contracts.md. */
public class TransitRouteTest {
    private static final Instant LEAVE = Instant.parse("2026-12-24T00:00:00Z");

    @Test public void readsATripAndGivesWalksTheirTimes() {
        TransitRoute route = TransitRoute.from(trip());
        assertTrue(route.available());
        assertEquals(Long.valueOf(100), route.fareSen);
        assertEquals(3, route.steps.size());
        assertEquals(LEAVE.toEpochMilli(), route.steps.get(0).departAtMillis);
        assertEquals(LEAVE.plusSeconds(1500).toEpochMilli(), route.steps.get(2).departAtMillis);
        assertEquals("T000", route.steps.get(1).line);
        assertEquals(1, route.steps.get(1).passed().size());
        assertTrue(route.areaCentre);
        assertFalse(route.sample);
    }

    @Test public void joinsWalksToTheStopsAroundThem() {
        TransitRoute route = TransitRoute.from(trip());
        List<List<TransitRoute.Point>> walks = route.lines(true);
        assertEquals(2, walks.size());
        assertEquals(route.origin, walks.get(0).get(0));
        assertEquals("Stop A", walks.get(0).get(1).name);
        assertEquals("Stop B", walks.get(1).get(0).name);
        assertEquals(route.destination, walks.get(1).get(1));
        assertEquals(1, route.lines(false).size());
    }

    @Test public void anUnknownFareIsNotFree() {
        Map<String, Object> raw = trip();
        raw.put("fareStatus", "unavailable");
        raw.put("perTripCostSen", null);
        assertNull(TransitRoute.from(raw).fareSen);
        raw.put("perTripCostSen", 0);
        assertThrows(IllegalArgumentException.class, () -> TransitRoute.from(raw));
    }

    @Test public void noTripKeepsItsReason() {
        Map<String, Object> raw = trip();
        raw.put("status", "unavailable");
        raw.put("reason", "missing_schedule");
        raw.put("steps", Collections.emptyList());
        TransitRoute route = TransitRoute.from(raw);
        assertFalse(route.available());
        assertEquals("missing_schedule", route.reason);
    }

    @Test public void refusesAMalformedAnswer() {
        assertThrows(IllegalArgumentException.class, () -> TransitRoute.from(null));
        Map<String, Object> notEstimate = trip();
        notEstimate.put("isEstimate", false);
        assertThrows(IllegalArgumentException.class, () -> TransitRoute.from(notEstimate));
        Map<String, Object> badTime = trip();
        badTime.put("arriveTime", "soon");
        assertThrows(IllegalArgumentException.class, () -> TransitRoute.from(badTime));
        Map<String, Object> noSteps = trip();
        noSteps.put("steps", Collections.emptyList());
        assertThrows(IllegalArgumentException.class, () -> TransitRoute.from(noSteps));
        Map<String, Object> unknownType = trip();
        unknownType.put("steps", Collections.singletonList(Collections.singletonMap("type", "boat")));
        assertThrows(IllegalArgumentException.class, () -> TransitRoute.from(unknownType));
    }

    /** The documented example, with one stop on the way. */
    public static Map<String, Object> trip() {
        Map<String, Object> raw = new HashMap<>();
        raw.put("dataSource", "estimate");
        raw.put("isEstimate", true);
        raw.put("status", "available");
        raw.put("originPrecision", "area_center");
        raw.put("departTime", "2026-12-24T00:00:00.000Z");
        raw.put("arriveTime", "2026-12-24T00:30:00.000Z");
        raw.put("durationSeconds", 1800);
        raw.put("distanceMetres", 3100);
        raw.put("perTripCostSen", 100);
        raw.put("fareStatus", "known");
        raw.put("transferCount", 0);
        raw.put("warnings", Collections.emptyList());
        raw.put("origin", point(null, 3.1));
        raw.put("destination", point(null, 3.12));
        Map<String, Object> bus = step("bus", "Stop A", "Stop B", 900);
        bus.put("line", "T000");
        bus.put("departTime", "2026-12-24T00:10:00.000Z");
        bus.put("arriveTime", "2026-12-24T00:25:00.000Z");
        bus.put("waitSeconds", 300);
        bus.put("isEstimated", false);
        bus.put("stops", Arrays.asList(point("Stop A", 3.1), point("Stop M", 3.11), point("Stop B", 3.12)));
        raw.put("steps", Arrays.asList(step("walk", null, "Stop A", 300), bus, step("walk", "Stop B", null, 300)));
        return raw;
    }

    private static Map<String, Object> step(String type, String from, String to, int seconds) {
        Map<String, Object> step = new HashMap<>();
        step.put("type", type);
        step.put("from", from);
        step.put("to", to);
        step.put("durationSeconds", seconds);
        step.put("distanceMetres", 350);
        return step;
    }

    private static Map<String, Object> point(String name, double latitude) {
        Map<String, Object> point = new HashMap<>();
        point.put("name", name);
        point.put("latitude", latitude);
        point.put("longitude", 101.6);
        return point;
    }
}
