package com.jiran.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public final class CommuteCardsTest {
    private Map<String, Object> card(Object seconds, Object fareSen) {
        Map<String, Object> card = new HashMap<>();
        card.put("listingId", "l-1");
        card.put("status", "available");
        card.put("mode", "walking");
        card.put("durationSeconds", seconds);
        card.put("distanceMetres", 1900);
        card.put("perTripCostSen", fareSen);
        return card;
    }

    private Map<String, Object> response(Map<?, ?>... cards) {
        Map<String, Object> raw = new HashMap<>();
        raw.put("dataSource", "estimate");
        raw.put("isEstimate", true);
        raw.put("cards", Arrays.asList(cards));
        return raw;
    }

    @Test
    public void readsModeTimeDistanceAndFareAndRoundsTheTimeUp() {
        CommuteLookup.Estimate estimate = CommuteCards.from(response(card(1501, 0))).get("l-1");
        assertEquals("walking", estimate.mode);
        assertEquals(26, estimate.minutes);
        assertEquals(1900, estimate.distanceMetres);
        assertEquals(Long.valueOf(0), estimate.perTripCostSen);
    }

    @Test
    public void anUnknownFareStaysUnknown() {
        assertNull(CommuteCards.from(response(card(60, null))).get("l-1").perTripCostSen);
    }

    @Test
    public void aListingWithoutARouteHasNoEstimate() {
        Map<String, Object> none = new HashMap<>();
        none.put("listingId", "l-1");
        none.put("status", "unavailable");
        none.put("reason", "missing_route");
        assertFalse(CommuteCards.from(response(none)).containsKey("l-1"));
    }

    @Test
    public void rejectsMalformedResponses() {
        for (Object seconds : new Object[]{null, -1, 1.5, "60", Double.NaN, 1.0e12}) {
            assertThrows(IllegalArgumentException.class, () -> CommuteCards.from(response(card(seconds, 0))));
        }
        Map<String, Object> unlabelled = response(card(60, 0));
        unlabelled.put("isEstimate", false);
        assertThrows(IllegalArgumentException.class, () -> CommuteCards.from(unlabelled));
        Map<String, Object> mode = card(60, 0);
        mode.put("mode", "rocket");
        assertThrows(IllegalArgumentException.class, () -> CommuteCards.from(response(mode)));
        assertThrows(IllegalArgumentException.class, () -> CommuteCards.from(null));
    }

    @Test
    public void asksForEachListingOnceInGroupsTheServerAccepts() {
        String[] ids = new String[62];
        for (int i = 0; i < 61; i++) {
            ids[i] = "l-" + i;
        }
        ids[61] = "l-0";
        List<List<String>> groups = CommuteCards.groups(Arrays.asList(ids));
        assertEquals(3, groups.size());
        assertEquals(30, groups.get(0).size());
        assertEquals(1, groups.get(2).size());
    }
}
