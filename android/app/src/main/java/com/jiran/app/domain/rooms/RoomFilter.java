package com.jiran.app.domain.rooms;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * E3.2: Immutable filter model shared by the manual Filters sheet, client-side filtering,
 * and future plain-language AI search (E3.5).
 *
 * <p>Budget filters monthly Room rent in integer sen only (never a combined housing/transport total).
 * All active criteria combine with AND logic.
 */
public final class RoomFilter {

    /** Gender preference filter; default ANY hides nothing. */
    public enum GenderFilter { ANY, MALE, FEMALE }

    public final Long minBudgetSen;
    public final Long maxBudgetSen;
    public final Set<String> roomTypes;
    public final Set<String> areaIds;
    public final GenderFilter genderFilter;
    public final Set<String> amenities;
    public final Integer maxTravelMinutes;

    private RoomFilter(Builder builder) {
        this.minBudgetSen = builder.minBudgetSen;
        this.maxBudgetSen = builder.maxBudgetSen;
        this.roomTypes = Collections.unmodifiableSet(new LinkedHashSet<>(builder.roomTypes));
        this.areaIds = Collections.unmodifiableSet(new LinkedHashSet<>(builder.areaIds));
        this.genderFilter = builder.genderFilter == null ? GenderFilter.ANY : builder.genderFilter;
        this.amenities = Collections.unmodifiableSet(new LinkedHashSet<>(builder.amenities));
        this.maxTravelMinutes = builder.maxTravelMinutes;
    }

    public static RoomFilter empty() {
        return new Builder().build();
    }

    public boolean isEmpty() {
        return activeCount() == 0;
    }

    public int activeCount() {
        int count = 0;
        if (minBudgetSen != null || maxBudgetSen != null) {
            count++;
        }
        if (!roomTypes.isEmpty()) {
            count++;
        }
        if (!areaIds.isEmpty()) {
            count++;
        }
        if (genderFilter != GenderFilter.ANY) {
            count++;
        }
        if (!amenities.isEmpty()) {
            count++;
        }
        if (maxTravelMinutes != null) {
            count++;
        }
        return count;
    }

    public boolean matches(VacantRoomCard card, Integer resolvedTravelMinutes) {
        if (card == null) {
            return false;
        }
        if (minBudgetSen != null && card.priceSen < minBudgetSen) {
            return false;
        }
        if (maxBudgetSen != null && card.priceSen > maxBudgetSen) {
            return false;
        }
        if (!roomTypes.isEmpty() && !roomTypes.contains(card.roomType)) {
            return false;
        }
        if (!areaIds.isEmpty() && !areaIds.contains(card.areaId)) {
            return false;
        }
        if (!matchesGender(card.genderPref)) {
            return false;
        }
        if (!amenities.isEmpty() && !card.amenities.containsAll(amenities)) {
            return false;
        }
        if (maxTravelMinutes != null) {
            if (resolvedTravelMinutes == null || resolvedTravelMinutes < 0
                    || resolvedTravelMinutes > maxTravelMinutes) {
                return false;
            }
        }
        return true;
    }

    private boolean matchesGender(String listingGenderPref) {
        if (genderFilter == GenderFilter.ANY) {
            return true;
        }
        String normalized = listingGenderPref == null ? "any" : listingGenderPref;
        if ("any".equals(normalized)) {
            return true;
        }
        if (genderFilter == GenderFilter.MALE) {
            return "male_only".equals(normalized);
        }
        return "female_only".equals(normalized);
    }

    public List<VacantRoomCard> apply(List<VacantRoomCard> cards, Map<String, Integer> listingTravelMinutes) {
        if (cards == null) {
            return Collections.emptyList();
        }
        if (isEmpty()) {
            return Collections.unmodifiableList(new ArrayList<>(cards));
        }
        List<VacantRoomCard> filtered = new ArrayList<>();
        for (VacantRoomCard card : cards) {
            Integer minutes = listingTravelMinutes != null
                    ? listingTravelMinutes.get(card.listingId)
                    : card.commuteDurationMin;
            if (matches(card, minutes)) {
                filtered.add(card);
            }
        }
        return Collections.unmodifiableList(filtered);
    }

    public Builder toBuilder() {
        return new Builder()
                .minBudgetSen(minBudgetSen)
                .maxBudgetSen(maxBudgetSen)
                .roomTypes(roomTypes)
                .areaIds(areaIds)
                .genderFilter(genderFilter)
                .amenities(amenities)
                .maxTravelMinutes(maxTravelMinutes);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof RoomFilter)) {
            return false;
        }
        RoomFilter that = (RoomFilter) other;
        return Objects.equals(minBudgetSen, that.minBudgetSen)
                && Objects.equals(maxBudgetSen, that.maxBudgetSen)
                && roomTypes.equals(that.roomTypes)
                && areaIds.equals(that.areaIds)
                && genderFilter == that.genderFilter
                && amenities.equals(that.amenities)
                && Objects.equals(maxTravelMinutes, that.maxTravelMinutes);
    }

    @Override
    public int hashCode() {
        return Objects.hash(minBudgetSen, maxBudgetSen, roomTypes, areaIds,
                genderFilter, amenities, maxTravelMinutes);
    }

    public static final class Builder {
        private Long minBudgetSen;
        private Long maxBudgetSen;
        private Set<String> roomTypes = new LinkedHashSet<>();
        private Set<String> areaIds = new LinkedHashSet<>();
        private GenderFilter genderFilter = GenderFilter.ANY;
        private Set<String> amenities = new LinkedHashSet<>();
        private Integer maxTravelMinutes;

        public Builder minBudgetSen(Long value) {
            this.minBudgetSen = value != null && value >= 0 ? value : null;
            return this;
        }

        public Builder maxBudgetSen(Long value) {
            this.maxBudgetSen = value != null && value >= 0 ? value : null;
            return this;
        }

        public Builder roomTypes(Set<String> values) {
            this.roomTypes = values == null ? new LinkedHashSet<>() : new LinkedHashSet<>(values);
            return this;
        }

        public Builder areaIds(Set<String> values) {
            this.areaIds = values == null ? new LinkedHashSet<>() : new LinkedHashSet<>(values);
            return this;
        }

        public Builder genderFilter(GenderFilter value) {
            this.genderFilter = value == null ? GenderFilter.ANY : value;
            return this;
        }

        public Builder amenities(Set<String> values) {
            this.amenities = values == null ? new LinkedHashSet<>() : new LinkedHashSet<>(values);
            return this;
        }

        public Builder maxTravelMinutes(Integer value) {
            this.maxTravelMinutes = value != null && value > 0 ? value : null;
            return this;
        }

        public RoomFilter build() {
            return new RoomFilter(this);
        }
    }
}
