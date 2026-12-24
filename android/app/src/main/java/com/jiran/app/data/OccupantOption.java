package com.jiran.app.data;

/** A person the Host can name for a Room (E5.3). Public profile fields only: initials, faculty and year. */
public final class OccupantOption {
    public final String uid;
    public final String initials;
    public final String faculty;
    public final int year;
    /** When the Connection (or, until the Worker creates it, the accepted request) started. */
    public final long sinceMillis;
    public final boolean connected;

    public OccupantOption(String uid, String initials, String faculty, int year, long sinceMillis, boolean connected) {
        if (uid == null || uid.isEmpty() || uid.contains("/")) { throw new IllegalArgumentException("Invalid person"); }
        this.uid = uid;
        this.initials = initials == null || initials.isEmpty() ? "?" : initials;
        this.faculty = faculty == null ? "" : faculty;
        this.year = year;
        this.sinceMillis = sinceMillis;
        this.connected = connected;
    }
}
