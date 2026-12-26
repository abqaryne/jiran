package com.jiran.app.data;

/** Release builds never show sample data. One repository, so prices that do not add up yet survive a change of screen. */
public final class UnitEvaluationSource {
    private static UnitEvaluationRepository live;

    private UnitEvaluationSource() { }

    public static synchronized UnitEvaluationRepository repository() {
        if (live == null) { live = new FirestoreUnitEvaluationRepository(GroupSource.repository()); }
        return live;
    }
}
