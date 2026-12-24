package com.jiran.app.data;

/** Release builds never show sample data. */
public final class UnitEvaluationSource {
    private UnitEvaluationSource() { }

    public static UnitEvaluationRepository repository() { return new UnitEvaluationRepository.Unavailable(); }
}
