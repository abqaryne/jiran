package com.jiran.app.data;

/** Debug builds keep fictional Evaluations in memory until the app closes. */
public final class UnitEvaluationSource {
    private static final UnitEvaluationRepository SAMPLE = new SampleUnitEvaluationRepository(GroupSource.repository());

    private UnitEvaluationSource() { }

    public static UnitEvaluationRepository repository() { return SAMPLE; }
}
