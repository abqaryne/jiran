package com.jiran.app.data;

/** Release and live builds use the server. One repository, because a change is checked against the Group last shown. */
public final class GroupSource {
    private static GroupRepository live;

    private GroupSource() { }

    public static synchronized GroupRepository repository() {
        if (live == null) { live = new FirestoreGroupRepository(); }
        return live;
    }
}
