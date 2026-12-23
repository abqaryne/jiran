package com.jiran.app.data;

import com.jiran.app.domain.group.RentGroup.Person;
import com.jiran.app.domain.group.TargetUnit;
import com.jiran.app.domain.unit.UnitEvaluation;
import java.util.List;
import java.util.Map;

/**
 * E9.1: the student's Evaluations, private to them and their Group. The Firestore side (Gathan) and the commute
 * endpoint (Aaron) are not ready, so {@link UnitEvaluationSource} gives debug builds sample data and release builds
 * {@link Unavailable}. Every callback returns on the main thread.
 */
public interface UnitEvaluationRepository {
    enum Problem { NETWORK, UNAVAILABLE }

    final class Loaded {
        public final String myUid;
        /** The student first, then the other members of their Group. */
        public final List<Person> people;
        public final List<UnitEvaluation> evaluations;
        /** Estimated commute per Unit ID and then per member. A missing entry means there is no estimate. */
        public final Map<String, Map<String, CommuteSummary>> commutes;

        /** E9.3: Unit IDs side by side, at most three, in the order they were added. */
        public final List<String> comparison;
        /** The Listings among them; Evaluations are in {@link #evaluations}. */
        public final List<TargetUnit> listings;

        public Loaded(String myUid, List<Person> people, List<UnitEvaluation> evaluations,
                Map<String, Map<String, CommuteSummary>> commutes, List<String> comparison, List<TargetUnit> listings) {
            this.myUid = myUid;
            this.people = people;
            this.evaluations = evaluations;
            this.commutes = commutes;
            this.comparison = comparison;
            this.listings = listings;
        }

        public TargetUnit listing(String id) {
            for (TargetUnit unit : listings) {
                if (unit.id.equals(id)) { return unit; }
            }
            return null;
        }

        public UnitEvaluation evaluation(String id) {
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
    /** Saves a new Evaluation and returns its ID. */
    void create(UnitEvaluation unit, Callback<String> callback);
    void save(UnitEvaluation unit, Callback<Loaded> callback);
    /** Adds a Unit to the comparison or takes it out. {@code listing} is null for an Evaluation. Deletes nothing. */
    void compare(String id, TargetUnit listing, boolean add, Callback<Loaded> callback);

    final class Unavailable implements UnitEvaluationRepository {
        @Override public AreaSource areas() { return new FirestoreAreaSource(); }
        @Override public void load(Callback<Loaded> callback) { callback.failure(Problem.UNAVAILABLE); }
        @Override public void create(UnitEvaluation unit, Callback<String> callback) {
            callback.failure(Problem.UNAVAILABLE);
        }
        @Override public void save(UnitEvaluation unit, Callback<Loaded> callback) { load(callback); }
        @Override public void compare(String id, TargetUnit listing, boolean add, Callback<Loaded> callback) {
            load(callback);
        }
    }
}
