package com.jiran.app.domain.group;

import com.jiran.app.domain.group.RentGroup.Member;
import com.jiran.app.domain.group.RentGroup.MemberStatus;
import com.jiran.app.domain.group.RentGroup.Person;
import com.jiran.app.domain.group.RentGroup.SplitOption;
import com.jiran.app.domain.group.RentGroup.Status;
import com.jiran.app.domain.listing.RoomPriceRule;
import com.jiran.app.domain.unit.EvaluationRules;
import com.jiran.app.domain.unit.UnitEvaluation;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * E9.2 (FR3.3) Group rules, no Android and no network. Two promises matter most: every split option adds up exactly
 * to the Unit rent, and any change to a price, a member or the Target Unit resets every acceptance.
 */
public final class GroupRules {
    public static final int MIN_SIZE = 2;
    public static final int MAX_SIZE = 8;
    public static final int DEFAULT_SIZE = 4;
    public static final int NAME_LIMIT = 60;
    public static final int NOTE_LIMIT = 100;
    public static final int CODE_LENGTH = 6;
    public static final long CODE_VALID_MS = 7L * 24 * 60 * 60 * 1000;

    private GroupRules() { }

    public static RentGroup create(Person creator, String name, int maxMembers) {
        String trimmed = name == null ? "" : name.trim();
        if (maxMembers < MIN_SIZE || maxMembers > MAX_SIZE || trimmed.length() > NAME_LIMIT) {
            throw new IllegalArgumentException("A Group holds 2 to 8 people and has a short name");
        }
        RentGroup group = new RentGroup();
        group.name = trimmed;
        group.createdByUid = creator.uid;
        group.maxMembers = maxMembers;
        group.members.add(new Member(creator));
        return group;
    }

    /** The lowest maximum the creator may choose now: never below the people already in the Group. */
    public static int lowestMax(RentGroup group) { return Math.max(MIN_SIZE, group.members.size()); }

    public static RentGroup changeMax(RentGroup group, int maxMembers) {
        if (maxMembers < lowestMax(group) || maxMembers > MAX_SIZE) {
            throw new IllegalArgumentException("The maximum cannot go below the current members");
        }
        RentGroup next = group.copy();
        next.maxMembers = maxMembers;
        return next;
    }

    /** Capital letters and digits only; null while it is not a full code. */
    public static String code(String typed) {
        String code = typed == null ? "" : typed.replaceAll("[\\s-]", "").toUpperCase(java.util.Locale.ROOT);
        return code.matches("[A-Z0-9]{" + CODE_LENGTH + "}") ? code : null;
    }

    public static boolean codeExpired(RentGroup group, long now) { return now >= group.inviteExpiresAt; }

    /** The creator's answer to a join request. Accepting needs a free spot. */
    public static RentGroup answer(RentGroup group, String uid, boolean accept) {
        RentGroup next = group.copy();
        Person person = null;
        for (Person request : group.joinRequests) {
            if (request.uid.equals(uid)) { person = request; }
        }
        if (person == null) { throw new IllegalArgumentException("No such join request"); }
        next.joinRequests.remove(person);
        if (!accept) { return next; }
        if (group.spotsLeft() == 0) { throw new IllegalStateException("The Group is full"); }
        next.members.add(new Member(person));
        return rooms(next);
    }

    /** A Group that had two or more members and is left with fewer dissolves. */
    public static RentGroup leave(RentGroup group, String uid) {
        RentGroup next = group.copy();
        next.members.removeIf(member -> member.person.uid.equals(uid));
        if (next.members.size() == group.members.size()) {
            throw new IllegalArgumentException("Not a member");
        }
        if (uid.equals(next.signerUid)) { next.signerUid = null; }
        // Before the tenancy starts, a confirmed Group must agree again.
        next.status = Status.FORMING;
        if (next.members.size() < MIN_SIZE) {
            next.status = Status.DISSOLVED;
            return resetAcceptances(next);
        }
        return rooms(next);
    }

    public static RentGroup target(RentGroup group, TargetUnit unit) {
        RentGroup next = group.copy();
        next.target = unit;
        next.splitOption = SplitOption.ROOM_TYPE;
        return rooms(next);
    }

    /**
     * An Evaluation as the Target Unit. When every member already picked a room there and those prices make the whole
     * rent, the Group keeps them; otherwise it starts from the default split.
     */
    public static RentGroup target(RentGroup group, UnitEvaluation unit) {
        RentGroup next = target(group, EvaluationRules.target(unit));
        long total = 0;
        for (Member member : next.members) {
            UnitEvaluation.Room room = unit.roomOf(member.person.uid);
            if (room == null) { return next; }
            total += room.priceSen;
        }
        if (total != unit.rentSen) { return next; }
        next.splitOption = SplitOption.CUSTOM;
        for (Member member : next.members) {
            UnitEvaluation.Room room = unit.roomOf(member.person.uid);
            member.roomType = room.type;
            member.priceSen = room.priceSen;
        }
        return next;
    }

    /** Hands out rooms in Unit order. With more people than rooms, the first rooms are shared. */
    private static RentGroup rooms(RentGroup next) {
        if (next.target != null) {
            for (int i = 0; i < next.members.size(); i++) {
                next.members.get(i).roomType = next.target.roomTypes.get(i % next.target.roomTypes.size());
            }
            // Old custom amounts cannot fit a different set of people, so start from the default weights again.
            if (next.splitOption == SplitOption.CUSTOM) { next.splitOption = SplitOption.ROOM_TYPE; }
        }
        return price(next);
    }

    /** Two members trade rooms. */
    public static RentGroup swapRooms(RentGroup group, String uid, String otherUid) {
        RentGroup next = group.copy();
        Member first = next.member(uid);
        Member second = next.member(otherUid);
        String type = first.roomType;
        first.roomType = second.roomType;
        second.roomType = type;
        if (next.splitOption == SplitOption.CUSTOM) {
            // The price belongs to the room, so it moves with it.
            long price = first.priceSen;
            first.priceSen = second.priceSen;
            second.priceSen = price;
        }
        return price(next);
    }

    /** Custom starts from the amounts on screen, so switching to it changes no price. */
    public static RentGroup split(RentGroup group, SplitOption option) {
        if (option == group.splitOption) { return group; }
        RentGroup next = group.copy();
        next.splitOption = option;
        return option == SplitOption.CUSTOM ? next : price(next);
    }

    public static RentGroup customPrice(RentGroup group, String uid, long priceSen) {
        if (priceSen < 0 || group.target == null || priceSen > group.target.rentSen) {
            throw new IllegalArgumentException("A price is between zero and the Unit rent");
        }
        Member current = group.member(uid);
        if (current.priceSen == priceSen) { return group; }
        RentGroup next = group.copy();
        next.splitOption = SplitOption.CUSTOM;
        next.member(uid).priceSen = priceSen;
        return resetAcceptances(next);
    }

    private static RentGroup price(RentGroup next) {
        if (next.target != null && next.splitOption == SplitOption.EQUAL) {
            // Leftover sen go one each to the first members, so the total is exact.
            long each = next.target.rentSen / next.members.size();
            long left = next.target.rentSen % next.members.size();
            for (int i = 0; i < next.members.size(); i++) {
                next.members.get(i).priceSen = each + (i < left ? 1 : 0);
            }
        } else if (next.target != null && next.splitOption == SplitOption.ROOM_TYPE) {
            List<RoomPriceRule.Room> rooms = new ArrayList<>();
            for (Member member : next.members) {
                rooms.add(new RoomPriceRule.Room(member.person.uid, member.roomType));
            }
            Map<String, Long> prices = new RoomPriceRule().splitRoomPrices(next.target.rentSen, rooms).pricesSen;
            for (Member member : next.members) { member.priceSen = prices.get(member.person.uid); }
        }
        return resetAcceptances(next);
    }

    private static RentGroup resetAcceptances(RentGroup next) {
        for (Member member : next.members) { member.accepted = false; }
        return next;
    }

    /** Unit rent minus every member's price: zero when it adds up, negative when the prices are too high. */
    public static long missingSen(RentGroup group) {
        long missing = group.target == null ? 0 : group.target.rentSen;
        for (Member member : group.members) { missing -= member.priceSen; }
        return missing;
    }

    public static boolean addsUp(RentGroup group) { return group.target != null && missingSen(group) == 0; }

    public static RentGroup accept(RentGroup group, String uid) {
        if (!addsUp(group)) { throw new IllegalStateException("The prices do not add up to the rent"); }
        RentGroup next = group.copy();
        next.member(uid).accepted = true;
        return next;
    }

    public static RentGroup status(RentGroup group, String uid, MemberStatus status, String note) {
        String trimmed = note == null ? "" : note.trim();
        if (trimmed.length() > NOTE_LIMIT) { throw new IllegalArgumentException("The note is too long"); }
        RentGroup next = group.copy();
        next.member(uid).status = status;
        next.member(uid).note = trimmed;
        return next;
    }

    /** Everyone is In and accepted a split that adds up. The checklist is a reminder, so it is not checked here. */
    public static boolean canConfirm(RentGroup group) {
        if (group.status != Status.FORMING || group.members.size() < MIN_SIZE || !addsUp(group)) { return false; }
        for (Member member : group.members) {
            if (member.status != MemberStatus.IN || !member.accepted) { return false; }
        }
        return true;
    }

    /** The first member the Group still waits for, or null. */
    public static Member waitingFor(RentGroup group) {
        for (Member member : group.members) {
            if (member.status != MemberStatus.IN || !member.accepted) { return member; }
        }
        return null;
    }

    public static RentGroup confirm(RentGroup group, String signerUid) {
        if (!canConfirm(group) || group.member(signerUid) == null) {
            throw new IllegalStateException("Everyone must be In and accept the split, and a member signs");
        }
        RentGroup next = group.copy();
        next.signerUid = signerUid;
        next.status = Status.CONFIRMED;
        return next;
    }
}
