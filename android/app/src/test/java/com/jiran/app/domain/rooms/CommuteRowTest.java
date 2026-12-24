package com.jiran.app.domain.rooms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.jiran.app.data.CommuteSummary;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public final class CommuteRowTest {
    private static Map<String, Object> mode(String mode, int seconds, Integer fareSen) {
        Map<String, Object> option = new HashMap<>();
        option.put("mode", mode);
        option.put("status", "available");
        option.put("durationSeconds", seconds);
        option.put("distanceMetres", 4000);
        option.put("fareStatus", fareSen == null ? "unavailable" : "known");
        option.put("perTripCostSen", fareSen);
        return option;
    }

    private static Map<String, Object> missing(String mode, String reason) {
        return new HashMap<>(Map.of("mode", mode, "status", "unavailable", "reason", reason));
    }

    private static List<CommuteRow> rows(String selected, boolean limited, Map<?, ?>... options) {
        Map<String, Object> raw = new HashMap<>();
        raw.put("dataSource", "fixture");
        raw.put("scenarioId", "per-trip");
        raw.put("assumptionVersion", "fixture-v1");
        raw.put("isEstimate", true);
        raw.put("status", selected == null ? "no_known_fare" : "ok");
        raw.put("selectedMode", selected);
        raw.put("comparisonLimited", limited);
        raw.put("options", Arrays.asList(options));
        return CommuteRow.rows(CommuteSummary.from(raw));
    }

    @Test public void freeWalkingIsCheapestAndTransitIsOnlyTheCheapestPaid() {
        List<CommuteRow> rows = rows("walking", false, mode("walking", 2880, 0), mode("transit", 2001, 115),
                mode("e_hailing", 1020, 1300), missing("driving", "vehicle_unavailable"));
        assertEquals(3, rows.size());
        assertEquals("transit", rows.get(0).option.mode);
        assertEquals(CommuteRow.Label.CHEAPEST_PAID, rows.get(0).label);
        assertFalse(rows.get(0).highlighted);
        assertEquals(34, rows.get(0).minutes());
        assertEquals(CommuteRow.Label.NONE, rows.get(1).label);
        assertEquals("walking", rows.get(2).option.mode);
        assertEquals(CommuteRow.Label.CHEAPEST, rows.get(2).label);
        assertTrue(rows.get(2).highlighted);
    }

    @Test public void anUnknownFareLimitsEveryClaim() {
        List<CommuteRow> paid = rows("transit", true, missing("walking", "missing_route"), mode("transit", 2000, 115),
                mode("e_hailing", 1020, null), mode("driving", 900, 700));
        assertEquals(CommuteRow.Label.CHEAPEST_KNOWN, paid.get(0).label);
        assertNull(paid.get(1).option.perTripCostSen);
        List<CommuteRow> free = rows("walking", true, mode("walking", 2880, 0), mode("transit", 2000, null),
                mode("e_hailing", 1020, 1300), missing("driving", "vehicle_unavailable"));
        assertEquals(CommuteRow.Label.NONE, free.get(1).label);
    }

    @Test public void missingModesStayWithAReasonAndNothingIsHighlightedWithoutFares() {
        List<CommuteRow> rows = rows(null, false, missing("walking", "missing_route"),
                missing("transit", "missing_schedule"), mode("e_hailing", 1020, null),
                missing("driving", "provider_unavailable"));
        assertEquals(4, rows.size());
        for (CommuteRow row : rows) {
            assertFalse(row.highlighted);
            assertEquals(CommuteRow.Label.NONE, row.label);
        }
    }

    @Test public void equalPaidFaresPreferTheShorterTrip() {
        List<CommuteRow> rows = rows("walking", false, mode("walking", 2880, 0), mode("transit", 2000, 500),
                mode("e_hailing", 1020, 500), missing("driving", "vehicle_unavailable"));
        assertEquals(CommuteRow.Label.NONE, rows.get(0).label);
        assertEquals(CommuteRow.Label.CHEAPEST_PAID, rows.get(1).label);
    }
}
