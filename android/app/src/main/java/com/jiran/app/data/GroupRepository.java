package com.jiran.app.data;

import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.TargetUnit;
import java.util.List;

/**
 * E9.2: the student's one Group. The {@code groups} fields, Rules and the server check of a code are not ready
 * (Gathan, and the function owner), so debug builds use {@code SampleGroupRepository} and release builds
 * {@link Unavailable}. {@link GroupSource} picks one. Every callback returns on the main thread.
 */
public interface GroupRepository {
    enum Problem { AUTH, NETWORK, UNAVAILABLE, WRONG_CODE, EXPIRED_CODE, FULL, ALREADY_IN_GROUP }

    /** Everything the Group screens show. {@code group} is null when the student has none. */
    final class Loaded {
        public final String myUid;
        public final RentGroup group;
        /** Name of the creator who has the student's open join request, or null. */
        public final String waitingFor;
        /** Connections who are not in the Group. */
        public final List<RentGroup.Person> connections;
        public final List<String> invitedUids;

        public Loaded(String myUid, RentGroup group, String waitingFor, List<RentGroup.Person> connections,
                List<String> invitedUids) {
            this.myUid = myUid;
            this.group = group;
            this.waitingFor = waitingFor;
            this.connections = connections;
            this.invitedUids = invitedUids;
        }
    }

    interface Callback<T> {
        void success(T value);
        void failure(Problem problem);
    }

    /** True when nothing is saved on the server; every Group screen then says so. */
    boolean sample();
    void load(Callback<Loaded> callback);
    void create(String name, int maxMembers, Callback<Loaded> callback);
    void newCode(Callback<Loaded> callback);
    void requestToJoin(String code, Callback<Loaded> callback);
    void invite(String uid, Callback<Loaded> callback);
    void answer(String uid, boolean accept, Callback<Loaded> callback);
    void leave(Callback<Loaded> callback);
    /** Saves a change made with GroupRules: the split, an answer, the Target Unit, the checklist or the signer. */
    void save(RentGroup group, Callback<Loaded> callback);
    /** Whole Units posted on Jiran that a Group can choose. */
    void units(Callback<List<TargetUnit>> callback);

    /** Until the server side exists: the screens say Groups are not available yet. */
    final class Unavailable implements GroupRepository {
        @Override public boolean sample() { return false; }
        @Override public void load(Callback<Loaded> callback) { callback.failure(Problem.UNAVAILABLE); }
        @Override public void create(String name, int max, Callback<Loaded> callback) { load(callback); }
        @Override public void newCode(Callback<Loaded> callback) { load(callback); }
        @Override public void requestToJoin(String code, Callback<Loaded> callback) { load(callback); }
        @Override public void invite(String uid, Callback<Loaded> callback) { load(callback); }
        @Override public void answer(String uid, boolean accept, Callback<Loaded> callback) { load(callback); }
        @Override public void leave(Callback<Loaded> callback) { load(callback); }
        @Override public void save(RentGroup group, Callback<Loaded> callback) { load(callback); }
        @Override public void units(Callback<List<TargetUnit>> callback) { callback.failure(Problem.UNAVAILABLE); }
    }
}
