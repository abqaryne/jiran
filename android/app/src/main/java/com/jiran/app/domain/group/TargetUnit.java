package com.jiran.app.domain.group;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The Unit a Group intends to rent, taken from a Listing or an Evaluation (GLOSSARY "Target Unit"). */
public final class TargetUnit {
    public enum Source { LISTING, EVALUATION }

    public final Source source;
    public final String id;
    public final String name;
    public final long rentSen;
    /** One entry per room: "master", "medium" or "small". */
    public final List<String> roomTypes;
    public final int vacantRooms;

    public TargetUnit(Source source, String id, String name, long rentSen, List<String> roomTypes, int vacantRooms) {
        if (rentSen <= 0 || roomTypes == null || roomTypes.isEmpty()) {
            throw new IllegalArgumentException("A Unit needs rent and at least one room");
        }
        this.source = source;
        this.id = id;
        this.name = name;
        this.rentSen = rentSen;
        this.roomTypes = Collections.unmodifiableList(new ArrayList<>(roomTypes));
        this.vacantRooms = vacantRooms;
    }
}
