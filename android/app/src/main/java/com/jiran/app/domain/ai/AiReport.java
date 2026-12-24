package com.jiran.app.domain.ai;

/**
 * One "Report a wrong result" (FR6.3), stored in {@code aiReports}. It never holds who sent it. Only a contract check
 * keeps its output ID: a match ID is two UIDs joined, and search filters are not stored (E8.4 <i>Constraints</i>).
 */
public final class AiReport {
    /** Longest note, also checked by the Rules. */
    public static final int NOTE_MAX = 500;

    public final AiFeature feature;
    /** The student's own {@code checkId}, or null. */
    public final String outputId;
    public final String reason;

    /** Throws when the note is blank or too long; {@link #validNote} says so first. */
    public AiReport(AiFeature feature, String outputId, String note) {
        if (feature == null || !validNote(note)) { throw new IllegalArgumentException("Report needs a feature and a note"); }
        this.feature = feature;
        this.outputId = feature == AiFeature.CONTRACT_CHECK && outputId != null
                && outputId.matches("[A-Za-z0-9_-]{1,128}") ? outputId : null;
        this.reason = note.trim();
    }

    /** 1 to {@link #NOTE_MAX} characters after trimming. */
    public static boolean validNote(String note) {
        if (note == null) { return false; }
        int length = note.trim().length();
        return length > 0 && length <= NOTE_MAX;
    }
}
