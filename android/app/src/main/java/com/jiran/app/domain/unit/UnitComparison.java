package com.jiran.app.domain.unit;

import com.jiran.app.domain.group.GroupRules;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.TargetUnit;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * E9.3 (FR3.3): facts of two or three Units side by side. It marks the lowest value of one row and never adds rows
 * together, so there is no best Unit.
 */
public final class UnitComparison {
    public static final int MIN_UNITS = 2;
    public static final int MAX_UNITS = 3;

    private UnitComparison() { }

    /** Positions of the lowest value. Empty when fewer than two values are known or all known values are equal. */
    public static Set<Integer> lowest(List<Long> values) {
        long best = Long.MAX_VALUE;
        int known = 0;
        for (Long value : values) {
            if (value == null) { continue; }
            known++;
            best = Math.min(best, value);
        }
        Set<Integer> positions = new HashSet<>();
        for (int i = 0; i < values.size(); i++) {
            if (values.get(i) != null && values.get(i) == best) { positions.add(i); }
        }
        return known < 2 || positions.size() == known ? Collections.emptySet() : positions;
    }

    /** What this member would pay: their picked room in an Evaluation, so it equals the result screen; else null. */
    public static Long price(UnitEvaluation unit, String uid) {
        UnitEvaluation.Room room = unit.roomOf(uid);
        return room == null ? null : room.priceSen;
    }

    /** In a Listing: the agreed price when it is the Group's Target Unit, else the default split for this Group. */
    public static Long price(TargetUnit listing, RentGroup group, String uid) {
        if (group == null || group.member(uid) == null) { return null; }
        boolean agreed = group.target != null && group.target.id.equals(listing.id);
        return (agreed ? group : GroupRules.target(group, listing)).member(uid).priceSen;
    }
}
