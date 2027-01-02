package com.jiran.app.data;

import com.jiran.app.domain.group.RentGroup.Person;
import com.jiran.app.domain.group.TargetUnit;
import com.jiran.app.domain.unit.UnitEvaluation;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * E9.1: the student's Evaluations, private to them and their Group. {@link UnitEvaluationSource} gives debug builds
 * sample data and the other builds {@link FirestoreUnitEvaluationRepository}. Every callback returns on the main thread.
 */
public interface UnitEvaluationRepository {
    enum Problem { NETWORK, UNAVAILABLE }

    final class Loaded {
        public final String myUid;
        /** The student first, then the other members of their Group. */
        public final List<Person> people;
        public final List<UnitEvaluation> evaluations;
        /**
         * The Target Unit of the Group when it is an Evaluation, whoever made it, with the rooms and prices that the
         * Group agrees on; otherwise null. Those change in the Group, not here.
         */
        public final UnitEvaluation shared;
        /** Estimated commute per Unit ID and then per member. A missing entry means there is no estimate. */
        public final Map<String, Map<String, CommuteSummary>> commutes;

        /** E9.3: Unit IDs side by side, at most three, in the order they were added. */
        public final List<String> comparison;
        /** The Listings among them; Evaluations are in {@link #evaluations}. */
        public final List<TargetUnit> listings;

        public Loaded(String myUid, List<Person> people, List<UnitEvaluation> evaluations,
                Map<String, Map<String, CommuteSummary>> commutes, List<String> comparison, List<TargetUnit> listings) {
            this(myUid, people, evaluations, null, commutes, comparison, listings);
        }

        public Loaded(String myUid, List<Person> people, List<UnitEvaluation> evaluations, UnitEvaluation shared,
                Map<String, Map<String, CommuteSummary>> commutes, List<String> comparison, List<TargetUnit> listings) {
            this.myUid = myUid;
            this.shared = shared;
            this.people = people;
            this.evaluations = evaluations;
            this.commutes = commutes;
            this.comparison = comparison;
            this.listings = listings;
        }

        /** The same data with the student's own estimates, by Unit ID, added to {@link #commutes}. */
        public Loaded withMine(Map<String, CommuteSummary> mine) {
            Map<String, Map<String, CommuteSummary>> all = new HashMap<>(commutes);
            for (Map.Entry<String, CommuteSummary> entry : mine.entrySet()) {
                Map<String, CommuteSummary> unit = new HashMap<>(all.getOrDefault(entry.getKey(), new HashMap<>()));
                unit.put(myUid, entry.getValue());
                all.put(entry.getKey(), unit);
            }
            return new Loaded(myUid, people, evaluations, shared, all, comparison, listings);
        }

        public TargetUnit listing(String id) {
            for (TargetUnit unit : listings) {
                if (unit.id.equals(id)) { return unit; }
            }
            return null;
        }

        public boolean isShared(String id) { return shared != null && shared.id.equals(id); }

        /** The student's own Evaluations and the one of the Group, each once. */
        public List<UnitEvaluation> all() {
            List<UnitEvaluation> all = new ArrayList<>();
            boolean found = shared == null;
            for (UnitEvaluation unit : evaluations) {
                found |= isShared(unit.id);
                all.add(isShared(unit.id) ? shared : unit);
            }
            if (!found) { all.add(shared); }
            return all;
        }

        public UnitEvaluation evaluation(String id) {
            if (isShared(id)) { return shared; }
            for (UnitEvaluation unit : evaluations) {
                if (unit.id.equals(id)) { return unit; }
            }
            return null;
        }

        public CommuteSummary commute(String unitId, String uid) {
            Map<String, CommuteSummary> unit = commutes.get(unitId);
            return unit == null ? null : unit.get(uid);
        }
    }

    interface Callback<T> {
        void success(T value);
        void failure(Problem problem);
    }

    /** Areas for the building picker. */
    AreaSource areas();
    void load(Callback<Loaded> callback);
    /** The student's own commute from an Evaluation. It is slow, so a screen asks only for the Units it shows. */
    void commute(String evaluationId, Callback<CommuteSummary> callback);
    /** Saves a new Evaluation and returns its ID. */
    void create(UnitEvaluation unit, Callback<String> callback);
    /** Saves changed prices or picks. Prices that do not add up yet may stay on this phone until they do. */
    void save(UnitEvaluation unit, Callback<Loaded> callback);
    /** Adds a Unit to the comparison or takes it out. {@code listing} is null for an Evaluation. Deletes nothing. */
    void compare(String id, TargetUnit listing, boolean add, Callback<Loaded> callback);
}
