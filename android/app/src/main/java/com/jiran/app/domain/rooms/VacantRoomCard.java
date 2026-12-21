package com.jiran.app.domain.rooms;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * E3.1: One vacant Room joined to its active, unexpired Listing.
 * Keeps monthly Room rent separate from per-trip commute estimates; never carries street address,
 * fare, or CO2 (those belong on Room details).
 */
public final class VacantRoomCard {

    public final String roomId;
    public final String listingId;
    public final String roomType;
    public final long priceSen;
    public final String buildingName;
    public final String areaId;
    public final String areaName;
    public final String photoUrl;
    public final boolean isSample;
    public final long listedAtMillis;
    public final boolean saved;
    public final String genderPref;
    public final List<String> amenities;
    public final String faculty;
    public final Integer commuteDurationMin;
    public final Integer commuteDistanceMeters;

    public VacantRoomCard(
            String roomId,
            String listingId,
            String roomType,
            long priceSen,
            String buildingName,
            String areaId,
            String areaName,
            String photoUrl,
            boolean isSample,
            long listedAtMillis,
            boolean saved,
            String faculty,
            Integer commuteDurationMin,
            Integer commuteDistanceMeters) {
        this(roomId, listingId, roomType, priceSen, buildingName, areaId, areaName, photoUrl,
                isSample, listedAtMillis, saved, "any", Collections.emptyList(),
                faculty, commuteDurationMin, commuteDistanceMeters);
    }

    public VacantRoomCard(
            String roomId,
            String listingId,
            String roomType,
            long priceSen,
            String buildingName,
            String areaId,
            String areaName,
            String photoUrl,
            boolean isSample,
            long listedAtMillis,
            boolean saved,
            String genderPref,
            List<String> amenities,
            String faculty,
            Integer commuteDurationMin,
            Integer commuteDistanceMeters) {
        this.roomId = roomId;
        this.listingId = listingId;
        this.roomType = roomType;
        this.priceSen = priceSen;
        this.buildingName = buildingName;
        this.areaId = areaId;
        this.areaName = areaName;
        this.photoUrl = photoUrl;
        this.isSample = isSample;
        this.listedAtMillis = listedAtMillis;
        this.saved = saved;
        this.genderPref = genderPref == null ? "any" : genderPref;
        this.amenities = amenities == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(amenities));
        this.faculty = faculty;
        this.commuteDurationMin = commuteDurationMin;
        this.commuteDistanceMeters = commuteDistanceMeters;
    }

    public VacantRoomCard withSaved(boolean nextSaved) {
        return new VacantRoomCard(
                roomId,
                listingId,
                roomType,
                priceSen,
                buildingName,
                areaId,
                areaName,
                photoUrl,
                isSample,
                listedAtMillis,
                nextSaved,
                genderPref,
                amenities,
                faculty,
                commuteDurationMin,
                commuteDistanceMeters);
    }

    public VacantRoomCard withCommute(Integer durationMin, Integer distanceMeters) {
        return new VacantRoomCard(
                roomId,
                listingId,
                roomType,
                priceSen,
                buildingName,
                areaId,
                areaName,
                photoUrl,
                isSample,
                listedAtMillis,
                saved,
                genderPref,
                amenities,
                faculty,
                durationMin,
                distanceMeters);
    }

    public boolean hasCommuteEstimate() {
        return faculty != null && !faculty.trim().isEmpty()
                && commuteDurationMin != null && commuteDurationMin >= 0
                && commuteDistanceMeters != null && commuteDistanceMeters >= 0;
    }

    /** Formats integer sen as RM with comma grouping (e.g. "RM 1,500" or "RM 450.50"). */
    public static String formatRinggit(long sen) {
        long whole = sen / 100L;
        long cents = Math.abs(sen % 100L);
        NumberFormat format = NumberFormat.getIntegerInstance(Locale.US);
        if (cents == 0L) {
            return "RM " + format.format(whole);
        }
        return String.format(Locale.US, "RM %s.%02d", format.format(whole), cents);
    }

    /** Whole days elapsed since listedAtMillis (clamped at 0). */
    public static long daysSinceListed(long listedAtMillis, long nowMillis) {
        if (listedAtMillis <= 0L || nowMillis <= listedAtMillis) {
            return 0L;
        }
        return (nowMillis - listedAtMillis) / 86_400_000L;
    }

    /** Formats distance in meters (e.g. "500 m" or "1.2 km"). */
    public static String formatDistance(int meters) {
        if (meters < 1000) {
            return meters + " m";
        }
        return String.format(Locale.US, "%.1f km", meters / 1000.0);
    }

    /** Returns a new list sorted newest-first, tie-breaking deterministically by roomId. */
    public static List<VacantRoomCard> sortNewestFirst(List<VacantRoomCard> rooms) {
        List<VacantRoomCard> copy = new ArrayList<>(rooms);
        Collections.sort(copy, new Comparator<VacantRoomCard>() {
            @Override
            public int compare(VacantRoomCard a, VacantRoomCard b) {
                int timeOrder = Long.compare(b.listedAtMillis, a.listedAtMillis);
                if (timeOrder != 0) {
                    return timeOrder;
                }
                return a.roomId.compareTo(b.roomId);
            }
        });
        return Collections.unmodifiableList(copy);
    }

    /** Returns a new list sorted by Room rent ascending (never commute). */
    public static List<VacantRoomCard> sortByRentAsc(List<VacantRoomCard> rooms) {
        List<VacantRoomCard> copy = new ArrayList<>(rooms);
        Collections.sort(copy, new Comparator<VacantRoomCard>() {
            @Override
            public int compare(VacantRoomCard a, VacantRoomCard b) {
                int priceOrder = Long.compare(a.priceSen, b.priceSen);
                if (priceOrder != 0) {
                    return priceOrder;
                }
                return Long.compare(b.listedAtMillis, a.listedAtMillis);
            }
        });
        return Collections.unmodifiableList(copy);
    }
}
