package com.jiran.app.domain.rooms;

/**
 * E4.1 Report listing reasons (Figma "Report listing"). {@link #stored} is the value written to
 * {@code reports.reason} and checked by the Security Rules.
 */
public enum ReportReason {
    NOT_REAL("not_real"),
    MONEY_BEFORE_VIEWING("money_before_viewing"),
    NOT_A_ROOM("not_a_room"),
    OTHER("other");

    /** Longest optional note, also checked by the Rules. */
    public static final int NOTE_MAX = 500;

    public final String stored;

    ReportReason(String stored) { this.stored = stored; }

    /** The note to store: trimmed, or null when blank. Throws when it is longer than {@link #NOTE_MAX}. */
    public static String cleanNote(String note) {
        if (note == null) { return null; }
        String trimmed = note.trim();
        if (trimmed.isEmpty()) { return null; }
        if (trimmed.length() > NOTE_MAX) { throw new IllegalArgumentException("Note is too long"); }
        return trimmed;
    }
}
