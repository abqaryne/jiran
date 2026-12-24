package com.jiran.app.data;

/** Release builds: no Group data until the server side of E9.2 exists. */
public final class GroupSource {
    private GroupSource() { }

    public static GroupRepository repository() { return new GroupRepository.Unavailable(); }
}
