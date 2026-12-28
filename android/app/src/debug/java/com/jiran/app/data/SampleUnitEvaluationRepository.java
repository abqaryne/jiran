package com.jiran.app.data;

import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.RentGroup.Person;
import com.jiran.app.domain.group.TargetUnit;
import com.jiran.app.domain.unit.EvaluationRules;
import com.jiran.app.domain.unit.UnitComparison;
import com.jiran.app.domain.unit.UnitEvaluation;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Fictional Evaluations in memory. After the student picks a room, the other members pick the rooms still free. */
public final class SampleUnitEvaluationRepository implements UnitEvaluationRepository {
    private static final int[] MINUTES = {34, 40, 22, 28, 31, 45, 24, 36};
    private final GroupRepository groups;
    private final List<UnitEvaluation> evaluations = new ArrayList<>();
    private final List<String> comparison = new ArrayList<>();
    private final List<TargetUnit> listings = new ArrayList<>();
    private int created;

    public SampleUnitEvaluationRepository(GroupRepository groups) { this.groups = groups; }

    @Override public AreaSource areas() {
        return callback -> callback.onLoaded(Arrays.asList(new AreaOption("sample_pantai", "Pantai Dalam (sample)", 0, 0),
                new AreaOption("sample_bangsar", "Bangsar (sample)", 1, 1),
                new AreaOption("sample_kerinchi", "Kerinchi (sample)", 2, 2)));
    }

    @Override public void load(Callback<Loaded> callback) { people((people, shared) -> callback.success(loaded(people, shared))); }

    private void people(java.util.function.BiConsumer<List<Person>, UnitEvaluation> then) {
        groups.load(new GroupRepository.Callback<GroupRepository.Loaded>() {
            @Override public void success(GroupRepository.Loaded data) {
                List<Person> people = new ArrayList<>();
                people.add(new Person(data.myUid, "You", ""));
                if (data.group != null) {
                    for (RentGroup.Member member : data.group.members) {
                        if (!member.person.uid.equals(data.myUid)) { people.add(member.person); }
                    }
                }
                then.accept(people, EvaluationRules.shared(data.group));
            }
            @Override public void failure(GroupRepository.Problem problem) {
                then.accept(new ArrayList<>(Arrays.asList(new Person(SampleGroupRepository.ME, "You", ""))), null);
            }
        });
    }

    private Loaded loaded(List<Person> people, UnitEvaluation shared) {
        Map<String, Map<String, CommuteSummary>> commutes = new HashMap<>();
        for (int unit = 0; unit < evaluations.size(); unit++) {
            commutes.put(evaluations.get(unit).id, commutes(people, unit * 3));
        }
        for (TargetUnit listing : listings) {
            commutes.put(listing.id, commutes(people, listing.id.endsWith("bangsar") ? 1 : 2));
        }
        return new Loaded(people.get(0).uid, people, new ArrayList<>(evaluations), shared, commutes, new ArrayList<>(comparison),
                new ArrayList<>(listings));
    }

    private static Map<String, CommuteSummary> commutes(List<Person> people, int unit) {
        Map<String, CommuteSummary> commutes = new HashMap<>();
        for (int i = 0; i < people.size(); i++) {
            commutes.put(people.get(i).uid, SampleCommutes.summary(MINUTES[(unit * 3 + i) % MINUTES.length]));
        }
        return commutes;
    }

    /** The sample estimates come with {@link #load}. */
    @Override public void commute(String evaluationId, Callback<CommuteSummary> callback) {
        callback.failure(Problem.UNAVAILABLE);
    }

    @Override public void create(UnitEvaluation unit, Callback<String> callback) {
        UnitEvaluation saved = unit.withId("sample-evaluation-" + ++created);
        evaluations.add(saved);
        // A new Evaluation joins the comparison while there is room.
        if (comparison.size() < UnitComparison.MAX_UNITS) { comparison.add(saved.id); }
        callback.success(saved.id);
    }

    @Override public void compare(String id, TargetUnit listing, boolean add, Callback<Loaded> callback) {
        if (!add) {
            comparison.remove(id);
            listings.removeIf(unit -> unit.id.equals(id));
        } else if (!comparison.contains(id) && comparison.size() < UnitComparison.MAX_UNITS) {
            comparison.add(id);
            if (listing != null) { listings.add(listing); }
        }
        load(callback);
    }

    @Override public void save(UnitEvaluation unit, Callback<Loaded> callback) {
        people((people, shared) -> {
            UnitEvaluation next = unit;
            if (next.roomOf(people.get(0).uid) != null) {
                for (Person person : people) { next = pickFree(next, person.uid); }
            }
            for (int i = 0; i < evaluations.size(); i++) {
                if (evaluations.get(i).id.equals(next.id)) { evaluations.set(i, next); }
            }
            callback.success(loaded(people, shared));
        });
    }

    private static UnitEvaluation pickFree(UnitEvaluation unit, String uid) {
        if (unit.roomOf(uid) != null) { return unit; }
        for (int i = 0; i < unit.rooms.size(); i++) {
            if (unit.rooms.get(i).assignedUid == null) { return EvaluationRules.pick(unit, i, uid); }
        }
        return unit;
    }
}
