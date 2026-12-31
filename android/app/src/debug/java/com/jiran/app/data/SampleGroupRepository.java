package com.jiran.app.data;

import com.jiran.app.domain.group.GroupRules;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.RentGroup.Member;
import com.jiran.app.domain.group.RentGroup.MemberStatus;
import com.jiran.app.domain.group.RentGroup.Person;
import com.jiran.app.domain.group.RentGroup.Status;
import com.jiran.app.domain.group.TargetUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.LongSupplier;

/**
 * Fictional Group kept in memory until the app closes. The other people answer by themselves so one phone can show the
 * whole flow: they accept a split after the student does, but a member who pays more than 40% of the rent asks for
 * changes. Codes for "Join with a code": K7M2QX works, OLD123 has expired and FULL88 is full.
 */
public final class SampleGroupRepository implements GroupRepository {
    static final String ME = "sample-me";
    private static boolean note = true;
    private static final Person AISYAH = new Person("sample-aisyah", "Aisyah", "FSKTM Year 2");
    private static final List<Person> CONNECTIONS = Arrays.asList(AISYAH,
            new Person("sample-sofea", "Sofea", "FSKTM Year 2"), new Person("sample-nadia", "Nadia", "Business Year 3"));
    private static final List<Person> REQUESTS = Arrays.asList(new Person("sample-rina", "R.M.", "FSKTM Year 2"),
            new Person("sample-hakim", "H.S.", "Law Year 1"));

    private final LongSupplier clock;
    private final List<String> invited = new ArrayList<>();
    private RentGroup group;
    private String waitingFor;
    private int codes;

    public SampleGroupRepository(LongSupplier clock) { this.clock = clock; }

    @Override public boolean sample() { return note; }

    /** The sample app hides the note on the Group screens, so they can be recorded for the video (T3.1). */
    public static void showNote(boolean show) { note = show; }

    @Override public void load(Callback<Loaded> callback) { callback.success(loaded()); }

    private Loaded loaded() {
        List<Person> free = new ArrayList<>();
        for (Person person : CONNECTIONS) {
            if (group == null || group.member(person.uid) == null) { free.add(person); }
        }
        return new Loaded(ME, group == null ? null : group.copy(), waitingFor, free, new ArrayList<>(invited));
    }

    @Override public void create(String name, int maxMembers, Callback<Loaded> callback) {
        if (group != null) {
            callback.failure(Problem.ALREADY_IN_GROUP);
            return;
        }
        group = GroupRules.create(new Person(ME, "You", "FSKTM Year 2"), name, maxMembers);
        group.joinRequests.addAll(REQUESTS);
        waitingFor = null;
        newCode(callback);
    }

    @Override public void newCode(Callback<Loaded> callback) {
        group.inviteCode = codes++ % 2 == 0 ? "K7M2QX" : "P4R9TW";
        group.inviteExpiresAt = clock.getAsLong() + GroupRules.CODE_VALID_MS;
        load(callback);
    }

    @Override public void requestToJoin(String code, Callback<Loaded> callback) {
        if (group != null) {
            callback.failure(Problem.ALREADY_IN_GROUP);
        } else if ("OLD123".equals(code)) {
            callback.failure(Problem.EXPIRED_CODE);
        } else if ("FULL88".equals(code)) {
            callback.failure(Problem.FULL);
        } else if (!"K7M2QX".equals(code)) {
            callback.failure(Problem.WRONG_CODE);
        } else {
            waitingFor = "A.R.";
            load(callback);
        }
    }

    @Override public void anotherCode(Callback<Loaded> callback) {
        waitingFor = null;
        load(callback);
    }

    /** An invited Connection answers at once and then waits for the creator, like anyone with the code. */
    @Override public void invite(String uid, Callback<Loaded> callback) {
        for (Person person : CONNECTIONS) {
            if (person.uid.equals(uid) && !invited.contains(uid) && group.member(uid) == null) {
                invited.add(uid);
                group.joinRequests.add(person);
            }
        }
        load(callback);
    }

    @Override public void answer(String uid, boolean accept, Callback<Loaded> callback) {
        if (accept && group.spotsLeft() == 0) {
            callback.failure(Problem.FULL);
            return;
        }
        group = GroupRules.answer(group, uid, accept);
        invited.remove(uid);
        load(callback);
    }

    @Override public void leave(Callback<Loaded> callback) {
        group = null;
        invited.clear();
        load(callback);
    }

    /** Only the Group ends: the sample Unit tab has its own data. */
    @Override public void startHousehold(Callback<Loaded> callback) { leave(callback); }

    @Override public void save(RentGroup next, Callback<Loaded> callback) {
        group = next.copy();
        Member me = group.member(ME);
        for (Member member : group.members) {
            if (member == me || !me.accepted || group.status != Status.FORMING) { continue; }
            boolean tooMuch = member.priceSen * 10 > group.target.rentSen * 4;
            member.accepted = !tooMuch;
            member.status = tooMuch ? MemberStatus.NEEDS_CHANGES : MemberStatus.IN;
            member.note = tooMuch ? "My room costs too much" : "";
        }
        load(callback);
    }

    @Override public void units(Callback<List<TargetUnit>> callback) {
        callback.success(Arrays.asList(
                new TargetUnit(TargetUnit.Source.LISTING, "sample-bangsar", "Pangsapuri Bangsar", 165000,
                        Arrays.asList("master", "medium", "small"), 3, 330000L),
                new TargetUnit(TargetUnit.Source.LISTING, "sample-kerinchi", "Vista Kerinchi", 180000,
                        Arrays.asList("master", "medium", "small"), 3, 360000L)));
    }
}
