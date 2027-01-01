package com.jiran.app.ui.unit;

import com.jiran.app.data.Chore;
import com.jiran.app.data.ChoreStore;
import com.jiran.app.data.Household;
import com.jiran.app.domain.chore.ChoreRotation;
import com.jiran.app.domain.household.HouseRules;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Chores and House rules of the sample app (T3.1), in memory. The turns and the acceptance come from the real
 * {@link ChoreRotation} and {@link HouseRules}; only the store is replaced. Members and tasks are fictional.
 */
public final class SampleHousehold {
    public static final SampleHousehold INSTANCE = new SampleHousehold();
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);
    private static final Map<String, String> INITIALS = new HashMap<>();

    static {
        INITIALS.put("occupant_master", "A.R.");
        INITIALS.put("occupant_medium", "L.K.");
    }

    private final List<Chore> chores = new ArrayList<>();
    String me;
    Household home;
    HouseRules rules;

    private SampleHousehold() { }

    public void reset() {
        home = null;
        rules = null;
        chores.clear();
    }

    /** A Household made in the app: no chore or rule yet. */
    public void start(Household household, String currentUid) {
        reset();
        home = household;
        me = currentUid;
        rules = new HouseRules(household.memberUids, Collections.emptyList());
    }

    /** The Unit after the move-in: four chores and three rules, one of them waiting for the student. */
    public void moveIn(Household household, String currentUid) {
        start(household, currentUid);
        String master = "occupant_master";
        String medium = "occupant_medium";
        LocalDate today = LocalDate.now(ChoreStore.ZONE);
        add("Take out the rubbish", "weekly", Arrays.asList(me, master, medium), today);
        add("Clean the bathroom", "weekly", Arrays.asList(master, medium, me), today.plusDays(2));
        add("Wipe the kitchen", "weekly", Arrays.asList(medium, me, master), today.plusDays(4));
        add("Mop the living room", "biweekly", Arrays.asList(me, medium, master), today.plusDays(9));
        rules = new HouseRules(household.memberUids, Arrays.asList(
                rule("Quiet hours 11 pm to 7 am", master, medium),
                rule("No smoking in the unit", me, master, medium),
                rule("Tell the others before a guest stays over", me, master, medium)));
    }

    private static Map<String, Object> rule(String text, String... acceptedBy) {
        Map<String, Object> stored = new HashMap<>();
        stored.put("text", text);
        stored.put("acceptedBy", Arrays.asList(acceptedBy));
        return stored;
    }

    static String initials(String uid) { return INITIALS.getOrDefault(uid, ""); }

    List<Chore> chores() {
        List<Chore> sorted = new ArrayList<>(chores);
        sorted.sort(Comparator.comparing(Chore::displayDate));
        return sorted;
    }

    void add(String task, String frequency, List<String> order, LocalDate due) {
        Chore chore = new Chore();
        chore.choreId = "sample-chore-" + chores.size();
        chore.householdId = home.householdId;
        chore.task = task;
        chore.frequency = frequency;
        chore.rotation = new ArrayList<>(order);
        chore.currentUid = order.get(0);
        chore.dueDate = date(due);
        chores.add(chore);
    }

    void complete(Chore chore) {
        LocalDate today = LocalDate.now(ChoreStore.ZONE);
        ChoreRotation next = ChoreStore.schedule(chore).refresh(home.memberUids, today).complete(me, today);
        chore.rotation = next.rotation;
        chore.currentUid = next.currentUid;
        chore.dueDate = date(next.dueDate);
        chore.done = true;
    }

    private static Date date(LocalDate day) { return Date.from(day.atStartOfDay(ChoreStore.ZONE).toInstant()); }

    /** The next open chore and the rule that waits for the student, so the Unit tab agrees with the two screens. */
    public UnitExtras extras(long rentSen, String rentDetail) {
        String task = "";
        String turn = "";
        String due = "";
        for (Chore chore : chores()) {
            if (chore.done) { continue; }
            LocalDate day = ChoreStore.schedule(chore).dueDate;
            due = day.equals(LocalDate.now(ChoreStore.ZONE)) ? "Today" : DATE.format(day);
            task = chore.task;
            turn = (chore.currentUid.equals(me) ? "Your turn" : initials(chore.currentUid) + "'s turn") + " · due "
                    + (due.equals("Today") ? "today" : due);
            break;
        }
        HouseRules.Rule shown = null;
        for (HouseRules.Rule rule : rules.rules) {
            if (shown == null || !shown.waitingFor.contains(me) && rule.waitingFor.contains(me)) { shown = rule; }
        }
        return new UnitExtras(rentSen, rentDetail, task, turn, due, shown == null ? "" : shown.text,
                shown == null ? "" : "Rule · " + shown.acceptedBy.size() + " of " + home.memberUids.size()
                        + " accepted");
    }
}
