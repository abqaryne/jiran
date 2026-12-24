package com.jiran.app.domain.rooms;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * E4.4 (FR4.3): one public transport trip, leaving now, from {@code POST /transit-route} (docs/engineering/
 * api-contracts.md). A malformed answer is refused as a whole, so the page never shows half a route.
 */
public final class TransitRoute {
    public enum Type { WALK, BUS, RAIL, SHUTTLE }

    public static final class Point {
        /** "" for the start and the end. */
        public final String name;
        public final double latitude;
        public final double longitude;

        Point(String name, double latitude, double longitude) {
            require(Math.abs(latitude) <= 90 && Math.abs(longitude) <= 180);
            this.name = name;
            this.latitude = latitude;
            this.longitude = longitude;
        }
    }

    public static final class Step {
        public final Type type;
        /** Line name of a ride; null for a walk. */
        public final String line;
        /** Null at the start of the trip. */
        public final String from;
        /** Null at the end of the trip. */
        public final String to;
        /** A walk has no scheduled time; its times follow from the steps around it. */
        public final long departAtMillis;
        public final long arriveAtMillis;
        public final long waitSeconds;
        public final long durationSeconds;
        public final long distanceMetres;
        /** The timetable gives no exact time for this ride. */
        public final boolean estimated;
        /** Board at the first, alight at the last; empty for a walk. */
        public final List<Point> stops;

        private Step(Map<?, ?> raw, long cursor) {
            type = type(raw.get("type"));
            from = optionalText(raw.get("from"));
            to = optionalText(raw.get("to"));
            durationSeconds = whole(raw.get("durationSeconds"));
            distanceMetres = whole(raw.get("distanceMetres"));
            if (type == Type.WALK) {
                line = null;
                waitSeconds = 0;
                estimated = false;
                stops = Collections.emptyList();
                departAtMillis = cursor;
                arriveAtMillis = cursor + durationSeconds * 1000;
                return;
            }
            line = text(raw.get("line"));
            require(from != null && to != null);
            waitSeconds = raw.get("waitSeconds") == null ? 0 : whole(raw.get("waitSeconds"));
            estimated = Boolean.TRUE.equals(raw.get("isEstimated"));
            departAtMillis = time(raw.get("departTime"));
            arriveAtMillis = time(raw.get("arriveTime"));
            require(arriveAtMillis >= departAtMillis);
            List<Point> parsed = new ArrayList<>();
            for (Object stop : list(raw.get("stops"))) {
                Map<?, ?> each = map(stop);
                parsed.add(new Point(text(each.get("name")), decimal(each.get("latitude")),
                        decimal(each.get("longitude"))));
            }
            require(parsed.size() >= 2);
            stops = Collections.unmodifiableList(parsed);
        }

        /** Stops between boarding and alighting. */
        public List<Point> passed() { return stops.size() < 3 ? Collections.emptyList() : stops.subList(1, stops.size() - 1); }

        /** Whole minutes, rounded up so a step never looks shorter than it is. */
        public long minutes() { return TransitRoute.minutes(durationSeconds); }
    }

    /** Why there is no trip, or null when there is one. */
    public final String reason;
    /** Fictional data of the sample app; the page says so. */
    public final boolean sample;
    /** The start is the centre of the area, not the Building. */
    public final boolean areaCentre;
    public final Point origin;
    public final Point destination;
    public final long departAtMillis;
    public final long arriveAtMillis;
    public final long durationSeconds;
    /** Null when a ride has no known fare. Never zero because it is unknown. */
    public final Long fareSen;
    public final int transfers;
    public final String costSource;
    public final String routeSource;
    public final List<String> warnings;
    public final List<Step> steps;

    private TransitRoute(Map<?, ?> raw) {
        require(Boolean.TRUE.equals(raw.get("isEstimate")));
        sample = "fixture".equals(raw.get("dataSource"));
        areaCentre = "area_center".equals(raw.get("originPrecision"));
        origin = place(raw.get("origin"));
        destination = place(raw.get("destination"));
        departAtMillis = time(raw.get("departTime"));
        if ("unavailable".equals(raw.get("status"))) {
            reason = text(raw.get("reason"));
            arriveAtMillis = departAtMillis;
            durationSeconds = 0;
            fareSen = null;
            transfers = 0;
            costSource = null;
            routeSource = null;
            warnings = Collections.emptyList();
            steps = Collections.emptyList();
            return;
        }
        require("available".equals(raw.get("status")));
        reason = null;
        arriveAtMillis = time(raw.get("arriveTime"));
        require(arriveAtMillis >= departAtMillis);
        durationSeconds = whole(raw.get("durationSeconds"));
        boolean known = "known".equals(raw.get("fareStatus"));
        require(known == (raw.get("perTripCostSen") != null));
        fareSen = known ? whole(raw.get("perTripCostSen")) : null;
        transfers = (int) whole(raw.get("transferCount"));
        costSource = optionalText(raw.get("costSource"));
        routeSource = optionalText(raw.get("routeSource"));
        List<String> notes = new ArrayList<>();
        if (raw.get("warnings") != null) {
            for (Object warning : list(raw.get("warnings"))) { notes.add(text(warning)); }
        }
        warnings = Collections.unmodifiableList(notes);
        List<Step> parsed = new ArrayList<>();
        long cursor = departAtMillis;
        for (Object step : list(raw.get("steps"))) {
            Step next = new Step(map(step), cursor);
            parsed.add(next);
            cursor = next.arriveAtMillis;
        }
        require(!parsed.isEmpty());
        steps = Collections.unmodifiableList(parsed);
    }

    public static TransitRoute from(Object payload) {
        try {
            return new TransitRoute(map(payload));
        } catch (RuntimeException error) {
            throw new IllegalArgumentException("Invalid route response", error);
        }
    }

    public boolean available() { return reason == null; }

    /** Every point of the trip in order, for the map. Two lists: walking parts and rides. */
    public List<List<Point>> lines(boolean walking) {
        List<List<Point>> lines = new ArrayList<>();
        Point at = origin;
        for (int i = 0; i < steps.size(); i++) {
            Step step = steps.get(i);
            if (step.type != Type.WALK) {
                if (!walking) { lines.add(step.stops); }
                at = step.stops.get(step.stops.size() - 1);
                continue;
            }
            Point next = i + 1 < steps.size() && !steps.get(i + 1).stops.isEmpty() ? steps.get(i + 1).stops.get(0)
                    : i + 1 == steps.size() ? destination : at;
            if (walking) { lines.add(Arrays.asList(at, next)); }
            at = next;
        }
        return lines;
    }

    public static long minutes(long seconds) { return (seconds + 59) / 60; }

    private static Type type(Object value) {
        switch (text(value)) {
            case "walk": return Type.WALK;
            case "bus": return Type.BUS;
            case "rail": return Type.RAIL;
            case "shuttle": return Type.SHUTTLE;
            default: throw new IllegalArgumentException("Unknown step");
        }
    }

    private static Point place(Object value) {
        Map<?, ?> raw = map(value);
        return new Point("", decimal(raw.get("latitude")), decimal(raw.get("longitude")));
    }

    private static void require(boolean condition) {
        if (!condition) { throw new IllegalArgumentException("Invalid route response"); }
    }

    private static Map<?, ?> map(Object value) {
        require(value instanceof Map);
        return (Map<?, ?>) value;
    }

    private static List<?> list(Object value) {
        require(value instanceof List);
        return (List<?>) value;
    }

    private static String text(Object value) {
        require(value instanceof String && !((String) value).trim().isEmpty());
        return ((String) value).trim();
    }

    private static String optionalText(Object value) { return value == null ? null : text(value); }

    private static double decimal(Object value) {
        require(value instanceof Number);
        double number = ((Number) value).doubleValue();
        require(!Double.isNaN(number) && !Double.isInfinite(number));
        return number;
    }

    private static long whole(Object value) {
        double number = decimal(value);
        require(number >= 0 && number == Math.rint(number) && number < 1e12);
        return (long) number;
    }

    private static long time(Object value) {
        try {
            return Instant.parse(text(value)).toEpochMilli();
        } catch (DateTimeParseException malformed) {
            throw new IllegalArgumentException("Invalid time", malformed);
        }
    }
}
