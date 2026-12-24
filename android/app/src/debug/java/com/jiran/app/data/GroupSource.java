package com.jiran.app.data;

/** Debug builds: fictional Group data in memory, labelled "Sample data" on every Group screen. */
public final class GroupSource {
    private static final GroupRepository SAMPLE = new SampleGroupRepository(System::currentTimeMillis);

    private GroupSource() { }

    public static GroupRepository repository() { return SAMPLE; }
}
