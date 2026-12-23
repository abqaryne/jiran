package com.jiran.app.domain.rooms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public final class VacantRoomCardTest {

    private static VacantRoomCard card(String roomId, long priceSen, long listedAtMillis,
            String faculty, Integer durationMin, Integer distanceMeters) {
        return new VacantRoomCard(
                roomId,
                "listing-1",
                "small",
                priceSen,
                "Fictional Sample Home 01",
                "pantai_dalam",
                "Pantai Dalam",
                null,
                true,
                listedAtMillis,
                false,
                faculty,
                durationMin,
                distanceMeters);
    }

    @Test
    public void formatRinggitUsesCommaGroupingAndSenWhenNonZero() {
        assertEquals("RM 450", VacantRoomCard.formatRinggit(45000L));
        assertEquals("RM 1,500", VacantRoomCard.formatRinggit(150000L));
        assertEquals("RM 450.50", VacantRoomCard.formatRinggit(45050L));
    }

    @Test
    public void daysSinceListedComputesWholeDaysAndClampsNegative() {
        long day = 86_400_000L;
        long now = 10 * day;
        assertEquals(0L, VacantRoomCard.daysSinceListed(now, now));
        assertEquals(3L, VacantRoomCard.daysSinceListed(now - 3 * day, now));
        assertEquals(0L, VacantRoomCard.daysSinceListed(now + day, now));
        assertEquals(0L, VacantRoomCard.daysSinceListed(0L, now));
    }

    @Test
    public void formatDistanceSwitchesBetweenMetersAndKilometers() {
        assertEquals("500 m", VacantRoomCard.formatDistance(500));
        assertEquals("1.2 km", VacantRoomCard.formatDistance(1200));
    }

    @Test
    public void sortNewestFirstAndByRentAscAreDeterministic() {
        VacantRoomCard olderCheap = card("r-1", 35000L, 1000L, null, null, null);
        VacantRoomCard newerExpensive = card("r-2", 65000L, 3000L, null, null, null);
        VacantRoomCard middle = card("r-3", 50000L, 2000L, null, null, null);

        List<VacantRoomCard> newest = VacantRoomCard.sortNewestFirst(
                Arrays.asList(olderCheap, newerExpensive, middle));
        assertEquals("r-2", newest.get(0).roomId);
        assertEquals("r-3", newest.get(1).roomId);
        assertEquals("r-1", newest.get(2).roomId);

        List<VacantRoomCard> byRent = VacantRoomCard.sortByRentAsc(
                Arrays.asList(newerExpensive, olderCheap, middle));
        assertEquals("r-1", byRent.get(0).roomId);
        assertEquals("r-3", byRent.get(1).roomId);
        assertEquals("r-2", byRent.get(2).roomId);
    }

    @Test
    public void hasCommuteEstimateRequiresFacultyDurationAndDistance() {
        assertFalse(card("r-1", 45000L, 1000L, null, 12, 500).hasCommuteEstimate());
        assertFalse(card("r-1", 45000L, 1000L, "FSKTM", null, 500).hasCommuteEstimate());
        assertFalse(card("r-1", 45000L, 1000L, "FSKTM", 12, null).hasCommuteEstimate());
        assertTrue(card("r-1", 45000L, 1000L, "FSKTM", 12, 500).hasCommuteEstimate());
    }
}
