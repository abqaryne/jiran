package com.jiran.app.domain.rooms;

import com.jiran.app.domain.rooms.RoomFilter.GenderFilter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * E3.5 (FR6.1): what the AI understood from a typed request, read from the {@code parseSearchRequest} answer
 * (docs/engineering/api-contracts.md). It is only a proposal: the student checks it before any search runs.
 *
 * <p>Needs human review (Ilham): {@link #parse} decides what may be shown. An answer with a wrong shape is refused
 * as a whole. A value the Filters sheet does not have is left out, because the student could not see or change it
 * and it would hide rooms silently.
 */
public final class SearchReading {
    /** The values of the Filters sheet (E3.2). */
    private static final List<String> ROOM_TYPES = Arrays.asList("master", "medium", "small");
    private static final List<String> AREAS = Arrays.asList("pantai_dalam", "kerinchi", "bangsar_south", "section_17_pj");
    private static final List<String> AMENITIES =
            Arrays.asList("wifi", "aircon", "washing_machine", "cooking_allowed", "parking");
    /** The largest whole number that JSON and JavaScript keep exact. */
    private static final double MAX_EXACT = 9007199254740991d;

    public final RoomFilter filter;
    /** Words of the request that fit no filter. */
    public final List<String> unmatched;

    public SearchReading(RoomFilter filter, List<String> unmatched) {
        this.filter = filter;
        this.unmatched = Collections.unmodifiableList(new ArrayList<>(unmatched));
    }

    /** @return the reading, or null when the answer is a failure or does not have the agreed shape */
    public static SearchReading parse(Map<String, ?> answer) {
        if (answer == null || !isTrue(answer, "ok") || !isTrue(answer, "requiresConfirmation")
                || !isTrue(answer, "aiGenerated") || !(answer.get("filters") instanceof Map)) {
            return null;
        }
        Map<?, ?> filters = (Map<?, ?>) answer.get("filters");
        try {
            Long min = positive(filters.get("minBudgetSen"));
            Long max = positive(filters.get("maxBudgetSen"));
            if (min != null && max != null && min > max) {
                min = null;
                max = null;
            }
            Long minutes = positive(filters.get("maxTravelMinutes"));
            RoomFilter filter = new RoomFilter.Builder()
                    .minBudgetSen(min)
                    .maxBudgetSen(max)
                    .roomTypes(known(filters.get("roomTypes"), ROOM_TYPES))
                    .areaIds(known(filters.get("areaIds"), AREAS))
                    .genderFilter(gender(filters.get("genderFilter")))
                    .amenities(known(filters.get("amenities"), AMENITIES))
                    .maxTravelMinutes(minutes == null ? null : Math.toIntExact(minutes))
                    .build();
            return new SearchReading(filter, words(answer.get("unmatched")));
        } catch (IllegalArgumentException | ArithmeticException wrongShape) {
            return null;
        }
    }

    private static boolean isTrue(Map<String, ?> answer, String key) {
        return Boolean.TRUE.equals(answer.get(key));
    }

    /** Null means "not set". Anything else must be a positive whole number. */
    private static Long positive(Object value) {
        if (value == null) {
            return null;
        }
        if (!(value instanceof Number)) {
            throw new IllegalArgumentException("number");
        }
        double number = ((Number) value).doubleValue();
        if (number < 1 || number > MAX_EXACT || number != Math.rint(number)) {
            throw new IllegalArgumentException("number");
        }
        return (long) number;
    }

    private static Set<String> known(Object value, List<String> allowed) {
        Set<String> kept = new LinkedHashSet<>();
        for (String item : words(value)) {
            if (allowed.contains(item)) {
                kept.add(item);
            }
        }
        return kept;
    }

    private static GenderFilter gender(Object value) {
        if ("any".equals(value)) {
            return GenderFilter.ANY;
        }
        if ("male".equals(value)) {
            return GenderFilter.MALE;
        }
        if ("female".equals(value)) {
            return GenderFilter.FEMALE;
        }
        throw new IllegalArgumentException("gender");
    }

    private static List<String> words(Object value) {
        if (!(value instanceof List)) {
            throw new IllegalArgumentException("list");
        }
        List<String> words = new ArrayList<>();
        for (Object item : (List<?>) value) {
            if (!(item instanceof String)) {
                throw new IllegalArgumentException("text");
            }
            words.add((String) item);
        }
        return words;
    }
}
