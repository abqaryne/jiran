package com.jiran.app.domain.rooms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.jiran.app.domain.rooms.RoomFilter.GenderFilter;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import org.junit.Test;

public final class SearchReadingTest {
    private final Map<String, Object> filters = new HashMap<>();
    private final Map<String, Object> answer = new HashMap<>();

    /** The empty answer of parseSearchRequest; each test changes one part. */
    public SearchReadingTest() {
        filters.put("minBudgetSen", null);
        filters.put("maxBudgetSen", null);
        filters.put("roomTypes", Collections.emptyList());
        filters.put("areaIds", Collections.emptyList());
        filters.put("genderFilter", "any");
        filters.put("amenities", Collections.emptyList());
        filters.put("maxTravelMinutes", null);
        answer.put("ok", true);
        answer.put("filters", filters);
        answer.put("unmatched", Collections.emptyList());
        answer.put("requiresConfirmation", true);
        answer.put("aiGenerated", true);
    }

    @Test public void readsEveryField() {
        filters.put("minBudgetSen", 40000);
        filters.put("maxBudgetSen", 55000L);
        filters.put("roomTypes", Arrays.asList("small", "medium"));
        filters.put("areaIds", Collections.singletonList("kerinchi"));
        filters.put("genderFilter", "female");
        filters.put("amenities", Arrays.asList("wifi", "parking"));
        filters.put("maxTravelMinutes", 30);
        answer.put("unmatched", Arrays.asList("quiet", "near UM"));

        SearchReading reading = SearchReading.parse(answer);

        assertEquals(new RoomFilter.Builder().minBudgetSen(40000L).maxBudgetSen(55000L)
                .roomTypes(new LinkedHashSet<>(Arrays.asList("small", "medium")))
                .areaIds(Collections.singleton("kerinchi")).genderFilter(GenderFilter.FEMALE)
                .amenities(new LinkedHashSet<>(Arrays.asList("wifi", "parking"))).maxTravelMinutes(30).build(),
                reading.filter);
        assertEquals(Arrays.asList("quiet", "near UM"), reading.unmatched);
    }

    @Test public void anAnswerWithoutFiltersIsEmptyNotAnError() {
        assertTrue(SearchReading.parse(answer).filter.isEmpty());
    }

    @Test public void valuesTheFiltersSheetDoesNotHaveAreLeftOut() {
        filters.put("areaIds", Arrays.asList("setapak", "kerinchi"));
        filters.put("roomTypes", Collections.singletonList("studio"));
        filters.put("amenities", Collections.singletonList("pool"));
        RoomFilter filter = SearchReading.parse(answer).filter;
        assertEquals(Collections.singleton("kerinchi"), filter.areaIds);
        assertTrue(filter.roomTypes.isEmpty());
        assertTrue(filter.amenities.isEmpty());
    }

    @Test public void aMinimumAboveTheMaximumDropsBoth() {
        filters.put("minBudgetSen", 90000);
        filters.put("maxBudgetSen", 50000);
        RoomFilter filter = SearchReading.parse(answer).filter;
        assertNull(filter.minBudgetSen);
        assertNull(filter.maxBudgetSen);
    }

    @Test public void equalMinimumAndMaximumAreKeptForTheStudentToCheck() {
        filters.put("minBudgetSen", 70000);
        filters.put("maxBudgetSen", 70000);
        assertEquals(Long.valueOf(70000), SearchReading.parse(answer).filter.minBudgetSen);
    }

    @Test public void aFailureOrAnAnswerWithoutTheAiFlagsIsRefused() {
        assertNull(SearchReading.parse(null));
        for (String key : new String[]{"ok", "requiresConfirmation", "aiGenerated"}) {
            answer.put(key, false);
            assertNull(key, SearchReading.parse(answer));
            answer.put(key, true);
        }
        assertNotNull(SearchReading.parse(answer));
    }

    @Test public void aWrongShapeIsRefusedAsAWhole() {
        Map<String, Object> wrong = new HashMap<>();
        wrong.put("minBudgetSen", "40000");
        wrong.put("maxBudgetSen", 550.5);
        wrong.put("maxTravelMinutes", 5000000000L);
        wrong.put("roomTypes", "small");
        wrong.put("areaIds", null);
        wrong.put("amenities", Collections.singletonList(1));
        wrong.put("genderFilter", "male_only");
        for (Map.Entry<String, Object> entry : wrong.entrySet()) {
            Object good = filters.put(entry.getKey(), entry.getValue());
            assertNull(entry.getKey(), SearchReading.parse(answer));
            filters.put(entry.getKey(), good);
        }
        answer.put("unmatched", "quiet");
        assertNull(SearchReading.parse(answer));
    }
}
