package com.jiran.app.domain.group;

import java.util.ArrayList;
import java.util.List;

/**
 * E9.2 (FR3.3): a Group renting a whole Unit together. The fields follow {@code groups} in schema.md. Screens never
 * change a Group directly: {@link GroupRules} returns a changed copy, so a refused save leaves the old one in place.
 */
public final class RentGroup {
    public enum Status { FORMING, CONFIRMED, DISSOLVED }
    public enum MemberStatus { IN, NOT_SURE, NEEDS_CHANGES }
    public enum SplitOption { EQUAL, ROOM_TYPE, CUSTOM }

    /** What another student may see before a Connection: a short name (initials) and faculty with year. */
    public static final class Person {
        public final String uid;
        public final String name;
        public final String study;

        public Person(String uid, String name, String study) {
            this.uid = uid;
            this.name = name;
            this.study = study;
        }
    }

    public static final class Member {
        public final Person person;
        public MemberStatus status = MemberStatus.NOT_SURE;
        public String note = "";
        /** "master", "medium" or "small"; empty until the Group has a Target Unit. */
        public String roomType = "";
        public long priceSen;
        public boolean accepted;

        public Member(Person person) { this.person = person; }

        Member copy() {
            Member copy = new Member(person);
            copy.status = status;
            copy.note = note;
            copy.roomType = roomType;
            copy.priceSen = priceSen;
            copy.accepted = accepted;
            return copy;
        }
    }

    public String name = "";
    public String createdByUid;
    public int maxMembers;
    public String inviteCode = "";
    public long inviteExpiresAt;
    public Status status = Status.FORMING;
    public SplitOption splitOption = SplitOption.ROOM_TYPE;
    public TargetUnit target;
    public boolean contractChecked;
    public boolean depositDiscussed;
    /** The member who signs and becomes the Host; null until chosen. */
    public String signerUid;
    public final List<Member> members = new ArrayList<>();
    public final List<Person> joinRequests = new ArrayList<>();

    public RentGroup copy() {
        RentGroup copy = new RentGroup();
        copy.name = name;
        copy.createdByUid = createdByUid;
        copy.maxMembers = maxMembers;
        copy.inviteCode = inviteCode;
        copy.inviteExpiresAt = inviteExpiresAt;
        copy.status = status;
        copy.splitOption = splitOption;
        copy.target = target;
        copy.contractChecked = contractChecked;
        copy.depositDiscussed = depositDiscussed;
        copy.signerUid = signerUid;
        for (Member member : members) { copy.members.add(member.copy()); }
        copy.joinRequests.addAll(joinRequests);
        return copy;
    }

    public Member member(String uid) {
        for (Member member : members) {
            if (member.person.uid.equals(uid)) { return member; }
        }
        return null;
    }

    public int spotsLeft() { return Math.max(0, maxMembers - members.size()); }

    public int countIn() {
        int count = 0;
        for (Member member : members) {
            if (member.status == MemberStatus.IN) { count++; }
        }
        return count;
    }
}
