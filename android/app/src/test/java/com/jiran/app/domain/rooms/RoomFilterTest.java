package com.jiran.app.domain.rooms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.jiran.app.domain.rooms.RoomFilter.GenderFilter;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public final class RoomFilterTest {

    private static VacantRoomCard card(String roomId, String listingId, String type, long priceSen,
            String areaId, String genderPref, List<String> amenities) {
        return new VacantRoomCard(
                roomId,
                listingId,
                type,
                priceSen,
                "Fictional Sample Home",
                areaId,
                areaId,
                null,
                true,
                1000L,
                false,
                genderPref,
                amenities,
                "FSKTM",
                null,
                null);
    }

    private static Set<String> setOf(String... items) {
        return new HashSet<>(Arrays.asList(items));
    }

    @Test
    public void emptyFilterMatchesEverythingAndHasZeroCount() {
        RoomFilter empty = RoomFilter.empty();
        assertTrue(empty.isEmpty());
        assertEquals(0, empty.activeCount());

        VacantRoomCard sample = card("r-1", "l-1", "small", 40000L, "pantai_dalam",
                "female_only", Collections.singletonList("wifi"));
        assertTrue(empty.matches(sample, null));
    }

    @Test
    public void budgetFilterUsesMonthlyRoomRentInSen() {
        VacantRoomCard cheap = card("r-1", "l-1", "small", 35000L, "pantai_dalam", "any", Collections.emptyList());
        VacantRoomCard mid = card("r-2", "l-2", "medium", 50000L, "pantai_dalam", "any", Collections.emptyList());
        VacantRoomCard high = card("r-3", "l-3", "master", 75000L, "pantai_dalam", "any", Collections.emptyList());

        RoomFilter budget = new RoomFilter.Builder()
                .minBudgetSen(40000L)
                .maxBudgetSen(60000L)
                .build();
        assertEquals(1, budget.activeCount());
        List<VacantRoomCard> result = budget.apply(Arrays.asList(cheap, mid, high), null);
        assertEquals(1, result.size());
        assertEquals("r-2", result.get(0).roomId);
    }

    @Test
    public void roomTypeAndAreaFiltersNarrowResults() {
        VacantRoomCard a = card("r-1", "l-1", "small", 40000L, "pantai_dalam", "any", Collections.emptyList());
        VacantRoomCard b = card("r-2", "l-2", "master", 65000L, "kerinchi", "any", Collections.emptyList());

        RoomFilter byType = new RoomFilter.Builder().roomTypes(setOf("master")).build();
        assertEquals(1, byType.apply(Arrays.asList(a, b), null).size());
        assertEquals("r-2", byType.apply(Arrays.asList(a, b), null).get(0).roomId);

        RoomFilter byArea = new RoomFilter.Builder().areaIds(setOf("pantai_dalam")).build();
        assertEquals(1, byArea.apply(Arrays.asList(a, b), null).size());
        assertEquals("r-1", byArea.apply(Arrays.asList(a, b), null).get(0).roomId);
    }

    @Test
    public void genderFilterShowsMatchingAndAnyListings() {
        VacantRoomCard maleOnly = card("r-m", "l-1", "small", 40000L, "kerinchi", "male_only", Collections.emptyList());
        VacantRoomCard femaleOnly = card("r-f", "l-2", "small", 40000L, "kerinchi", "female_only",
                Collections.emptyList());
        VacantRoomCard anyGender = card("r-a", "l-3", "small", 40000L, "kerinchi", "any", Collections.emptyList());
        List<VacantRoomCard> all = Arrays.asList(maleOnly, femaleOnly, anyGender);

        assertEquals(3, RoomFilter.empty().apply(all, null).size());

        List<VacantRoomCard> maleResults = new RoomFilter.Builder()
                .genderFilter(GenderFilter.MALE).build().apply(all, null);
        assertEquals(2, maleResults.size());
        assertFalse(maleResults.contains(femaleOnly));

        List<VacantRoomCard> femaleResults = new RoomFilter.Builder()
                .genderFilter(GenderFilter.FEMALE).build().apply(all, null);
        assertEquals(2, femaleResults.size());
        assertFalse(femaleResults.contains(maleOnly));
    }

    @Test
    public void amenitiesRequireAllSelectedWithAndLogic() {
        VacantRoomCard wifiOnly = card("r-1", "l-1", "small", 40000L, "kerinchi", "any",
                Collections.singletonList("wifi"));
        VacantRoomCard both = card("r-2", "l-2", "small", 40000L, "kerinchi", "any",
                Arrays.asList("wifi", "aircon", "parking"));

        RoomFilter filter = new RoomFilter.Builder()
                .amenities(setOf("wifi", "aircon"))
                .build();
        List<VacantRoomCard> result = filter.apply(Arrays.asList(wifiOnly, both), null);
        assertEquals(1, result.size());
        assertEquals("r-2", result.get(0).roomId);
    }

    @Test
    public void travelTimeAndCombinedFiltersUseAndLogicAndActiveCount() {
        VacantRoomCard nearGood = card("r-1", "l-1", "medium", 50000L, "kerinchi", "any",
                Arrays.asList("wifi", "aircon"));
        VacantRoomCard farGood = card("r-2", "l-2", "medium", 50000L, "kerinchi", "any",
                Arrays.asList("wifi", "aircon"));

        Map<String, Integer> minutes = new HashMap<>();
        minutes.put("l-1", 15);
        minutes.put("l-2", 35);

        RoomFilter combined = new RoomFilter.Builder()
                .minBudgetSen(40000L)
                .maxBudgetSen(60000L)
                .roomTypes(setOf("medium"))
                .areaIds(setOf("kerinchi"))
                .genderFilter(GenderFilter.FEMALE)
                .amenities(setOf("wifi"))
                .maxTravelMinutes(25)
                .build();

        assertEquals(6, combined.activeCount());
        List<VacantRoomCard> result = combined.apply(Arrays.asList(nearGood, farGood), minutes);
        assertEquals(1, result.size());
        assertEquals("r-1", result.get(0).roomId);
    }
}
