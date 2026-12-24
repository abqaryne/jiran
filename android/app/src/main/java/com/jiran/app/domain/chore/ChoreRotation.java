package com.jiran.app.domain.chore;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** One Household chore. Callers supply calendar dates in the Household's time zone. */
public final class ChoreRotation {
    public final List<String> rotation;
    public final String currentUid;
    public final LocalDate dueDate;
    public final boolean done;
    private final int interval;
    private final String frequency;

    public ChoreRotation(List<String> rotation, String currentUid, String frequency,
            LocalDate dueDate, boolean done) {
        validate(rotation);
        if (!rotation.contains(currentUid)) {
            throw new IllegalArgumentException("Assignee must belong to the rotation");
        }
        this.frequency = frequency;
        switch (frequency) {
            case "daily":
                interval = 1;
                break;
            case "weekly":
                interval = 7;
                break;
            case "biweekly":
                interval = 14;
                break;
            default: throw new IllegalArgumentException("Unknown frequency");
        }
        this.rotation = Collections.unmodifiableList(new ArrayList<>(rotation));
        this.currentUid = currentUid;
        this.dueDate = Objects.requireNonNull(dueDate);
        this.done = done;
    }

    private static void validate(List<String> members) {
        if (members.isEmpty() || members.size() > 8 || new HashSet<>(members).size() != members.size()) {
            throw new IllegalArgumentException("Expected one to eight distinct members");
        }
        for (String uid : members) {
            if (uid == null || uid.trim().isEmpty()) {
                throw new IllegalArgumentException("Missing member");
            }
        }
    }

    private ChoreRotation turn(List<String> order, int index, LocalDate date, boolean completed) {
        return new ChoreRotation(order, order.get(index % order.size()), frequency, date, completed);
    }

    /** Preserve the chosen order. A leaver's next remaining neighbour takes over immediately. */
    public ChoreRotation refresh(List<String> members, LocalDate today) {
        validate(members);
        List<String> order = new ArrayList<>(rotation);
        order.retainAll(members);
        for (String uid : members) {
            if (!order.contains(uid)) {
                order.add(uid);
            }
        }
        int index = rotation.indexOf(currentUid);
        int next = 0;
        for (int offset = 0; offset < rotation.size(); offset++) {
            String candidate = rotation.get((index + offset) % rotation.size());
            if (members.contains(candidate)) {
                next = order.indexOf(candidate);
                break;
            }
        }
        // A due day remains actionable until midnight. Skip missed dates in one calculation.
        long elapsed = ChronoUnit.DAYS.between(dueDate, today);
        long missed = elapsed > 0 ? 1 + (elapsed - 1) / interval : 0;
        // Replacing a departed assignee already advances one turn. Do not skip their successor.
        long advances = missed > 0 && !order.contains(currentUid) ? missed - 1 : missed;
        return turn(order, next + (int) (advances % order.size()), dueDate.plusDays(missed * interval),
                done && elapsed < 0);
    }

    /** Advance once on completion. The next turn stays marked done until its due day. */
    public ChoreRotation complete(String actor, LocalDate today) {
        if (!currentUid.equals(actor) || today.isAfter(dueDate) || (done && today.isBefore(dueDate))) {
            throw new IllegalStateException("Turn is not available");
        }
        return turn(rotation, rotation.indexOf(currentUid) + 1, today.plusDays(interval), true);
    }

    public boolean shouldRemind(String uid, LocalDate today) {
        return currentUid.equals(uid) && dueDate.equals(today);
    }
}
