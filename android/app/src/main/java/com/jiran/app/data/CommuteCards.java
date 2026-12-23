package com.jiran.app.data;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/** Validates the answer of {@code POST /commute/cards}. Has no Android imports so it runs on the JVM. */
final class CommuteCards {
    /** The server refuses more Listings than this in one request. */
    static final int MAX_LISTINGS = 30;
    private static final List<String> MODES = Arrays.asList("walking", "transit", "e_hailing", "driving");

    private CommuteCards() { }

    static List<List<String>> groups(Collection<String> listingIds) {
        List<String> distinct = new ArrayList<>(new LinkedHashSet<>(listingIds));
        List<List<String>> groups = new ArrayList<>();
        for (int start = 0; start < distinct.size(); start += MAX_LISTINGS) {
            groups.add(new ArrayList<>(distinct.subList(start, Math.min(start + MAX_LISTINGS, distinct.size()))));
        }
        return groups;
    }

    /** Listings without a route are left out, so the card says that the estimate is unavailable. */
    static Map<String, CommuteLookup.Estimate> from(Object payload) {
        Map<?, ?> raw = map(payload);
        require("estimate".equals(raw.get("dataSource")) && Boolean.TRUE.equals(raw.get("isEstimate"))
                && raw.get("cards") instanceof List);
        Map<String, CommuteLookup.Estimate> result = new HashMap<>();
        for (Object entry : (List<?>) raw.get("cards")) {
            Map<?, ?> card = map(entry);
            require(card.get("listingId") instanceof String);
            if ("unavailable".equals(card.get("status"))) {
                continue;
            }
            require("available".equals(card.get("status")) && MODES.contains(card.get("mode")));
            Object fare = card.get("perTripCostSen");
            result.put((String) card.get("listingId"), new CommuteLookup.Estimate((String) card.get("mode"),
                    (whole(card.get("durationSeconds")) + 59) / 60, whole(card.get("distanceMetres")),
                    fare == null ? null : (long) whole(fare)));
        }
        return result;
    }

    private static int whole(Object value) {
        require(value instanceof Number);
        double number = ((Number) value).doubleValue();
        require(number >= 0 && number <= 1_000_000 && Math.rint(number) == number);
        return (int) number;
    }

    private static Map<?, ?> map(Object value) {
        require(value instanceof Map);
        return (Map<?, ?>) value;
    }

    private static void require(boolean condition) {
        if (!condition) {
            throw new IllegalArgumentException("Invalid commute response");
        }
    }
}
