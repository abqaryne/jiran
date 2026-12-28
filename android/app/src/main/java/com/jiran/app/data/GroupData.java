package com.jiran.app.data;

import com.google.firebase.Timestamp;
import com.jiran.app.domain.group.GroupRules;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.RentGroup.Member;
import com.jiran.app.domain.group.RentGroup.MemberStatus;
import com.jiran.app.domain.group.RentGroup.Person;
import com.jiran.app.domain.group.TargetUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * E9.2: {@code groups} documents as in schema.md, no Android and no network. The server owns the people and the codes;
 * a member writes only what {@link #changes} returns, which is what the Rules allow.
 */
final class GroupData {
    static final List<String> TYPES = Arrays.asList("master", "medium", "small");
    /** When one of these moved since the student saw the Group, a change is refused and the Group is shown again. */
    private static final List<String> SEEN = Arrays.asList("memberUids", "targetListingId", "targetEvalId", "roomSplit",
            "splitOption", "status");

    private GroupData() { }

    /** The people named in a Group: members first, then those who asked to join. */
    static List<String> people(Map<String, Object> data) {
        List<String> uids = new ArrayList<>(strings(data.get("memberUids")));
        for (Map<?, ?> request : maps(data.get("joinRequests"))) { uids.add(text(request.get("uid"))); }
        return uids;
    }

    /**
     * {@code target} is null when there is none, or when this student may not read it. The server empties the prices
     * when somebody joins or leaves; the Group then starts from the default split, the same for every member.
     */
    static RentGroup from(Map<String, Object> data, Function<String, Person> person, TargetUnit target) {
        RentGroup group = new RentGroup();
        group.name = data.get("name") instanceof String ? (String) data.get("name") : "";
        group.createdByUid = text(data.get("createdByUid"));
        group.maxMembers = (int) number(data.get("maxMembers"));
        group.inviteCode = text(data.get("inviteCode"));
        if (!(data.get("inviteExpiresAt") instanceof Timestamp)) { throw new IllegalArgumentException("Invalid Group"); }
        group.inviteExpiresAt = ((Timestamp) data.get("inviteExpiresAt")).toDate().getTime();
        group.status = RentGroup.Status.valueOf(upper(data.get("status")));
        Map<?, ?> checklist = data.get("checklist") instanceof Map ? (Map<?, ?>) data.get("checklist") : new HashMap<>();
        group.contractChecked = Boolean.TRUE.equals(checklist.get("contractChecked"));
        group.depositDiscussed = Boolean.TRUE.equals(checklist.get("depositDiscussed"));
        group.signerUid = checklist.get("signerUid") instanceof String ? (String) checklist.get("signerUid") : null;
        for (String uid : strings(data.get("memberUids"))) { group.members.add(new Member(person.apply(uid))); }
        for (Map<?, ?> request : maps(data.get("joinRequests"))) {
            group.joinRequests.add(person.apply(text(request.get("uid"))));
        }
        for (Map<?, ?> entry : maps(data.get("memberStatus"))) {
            Member member = group.member(text(entry.get("uid")));
            if (member == null) { continue; }
            member.status = MemberStatus.valueOf(upper(entry.get("status")));
            member.note = entry.get("note") instanceof String ? (String) entry.get("note") : "";
        }
        if (target == null) { return group; }
        RentGroup standard = GroupRules.target(group, target);
        return prices(data, standard) ? standard : GroupRules.target(group, target);
    }

    /** Puts the saved prices and acceptances in the Group; false when a member has no price yet. */
    private static boolean prices(Map<String, Object> data, RentGroup group) {
        List<Map<?, ?>> split = maps(data.get("roomSplit"));
        List<String> priced = new ArrayList<>();
        for (Map<?, ?> entry : split) {
            Member member = group.member(text(entry.get("memberUid")));
            if (member == null || !TYPES.contains(entry.get("roomType")) || priced.contains(member.person.uid)) { return false; }
            member.roomType = (String) entry.get("roomType");
            member.priceSen = number(entry.get("priceSen"));
            priced.add(member.person.uid);
        }
        if (priced.size() != group.members.size()) { return false; }
        group.splitOption = RentGroup.SplitOption.valueOf(upper(data.get("splitOption")));
        List<String> accepted = strings(data.get("acceptedBy"));
        for (Member member : group.members) { member.accepted = accepted.contains(member.person.uid); }
        return true;
    }

    static boolean moved(Map<String, Object> seen, Map<String, Object> now) {
        for (String field : SEEN) {
            if (!Objects.equals(seen.get(field), now.get(field))) { return true; }
        }
        return false;
    }

    /**
     * The fields to write so that {@code stored}, shown to the student as {@code shown}, becomes {@code next}. New prices
     * void every acceptance, so the student's own one follows with {@link #acceptance} when {@link #acceptsLater} says so.
     */
    static Map<String, Object> changes(Map<String, Object> stored, RentGroup shown, RentGroup next, String uid) {
        Map<String, Object> changes = new HashMap<>();
        if (next.maxMembers != shown.maxMembers) { changes.put("maxMembers", (long) next.maxMembers); }
        boolean target = !targetId(next).equals(targetId(shown));
        if (target) {
            boolean listing = next.target.source == TargetUnit.Source.LISTING;
            changes.put("targetListingId", listing ? next.target.id : null);
            changes.put("targetEvalId", listing ? null : next.target.id);
        }
        boolean accepts = accepts(shown, next, uid);
        if (target || next.splitOption != shown.splitOption || !split(next).equals(split(shown))
                || (accepts && !split(next).equals(stored.get("roomSplit")))) {
            changes.put("roomSplit", split(next));
            changes.put("splitOption", lower(next.splitOption));
            changes.put("acceptedBy", Collections.emptyList());
        } else if (accepts) {
            changes.put("acceptedBy", acceptance(stored, uid));
        }
        Member before = shown.member(uid);
        Member after = next.member(uid);
        if (before.status != after.status || !before.note.equals(after.note)) {
            changes.put("memberStatus", statuses(stored, after));
        }
        Map<String, Object> checklist = checklist(stored, shown, next);
        if (!checklist.equals(stored.get("checklist"))) { changes.put("checklist", checklist); }
        if (next.status != shown.status) { changes.put("status", lower(next.status)); }
        return changes;
    }

    /** True when the student accepted prices that {@code changes} has to save first. */
    static boolean acceptsLater(RentGroup shown, RentGroup next, String uid, Map<String, Object> changes) {
        return accepts(shown, next, uid) && changes.containsKey("roomSplit");
    }

    static List<String> acceptance(Map<String, Object> stored, String uid) {
        List<String> accepted = new ArrayList<>(strings(stored.get("acceptedBy")));
        if (!accepted.contains(uid)) { accepted.add(uid); }
        return accepted;
    }

    private static boolean accepts(RentGroup shown, RentGroup next, String uid) {
        return next.member(uid).accepted && !shown.member(uid).accepted;
    }

    private static String targetId(RentGroup group) {
        return group.target == null ? "" : group.target.source + "/" + group.target.id;
    }

    private static List<Map<String, Object>> split(RentGroup group) {
        List<Map<String, Object>> split = new ArrayList<>();
        if (group.target == null) { return split; }
        for (Member member : group.members) {
            Map<String, Object> entry = new HashMap<>();
            entry.put("memberUid", member.person.uid);
            entry.put("roomType", member.roomType);
            entry.put("priceSen", member.priceSen);
            split.add(entry);
        }
        return split;
    }

    /** Everybody else's answer stays exactly as it is stored. */
    private static List<Object> statuses(Map<String, Object> stored, Member mine) {
        List<Object> statuses = new ArrayList<>();
        for (Map<?, ?> entry : maps(stored.get("memberStatus"))) {
            if (!mine.person.uid.equals(entry.get("uid"))) {
                statuses.add(entry);
                continue;
            }
            Map<String, Object> own = new HashMap<>();
            own.put("uid", mine.person.uid);
            own.put("status", lower(mine.status));
            own.put("note", mine.note);
            statuses.add(own);
        }
        return statuses;
    }

    /** Only the boxes this student changed, so two members can tick at the same time. */
    private static Map<String, Object> checklist(Map<String, Object> stored, RentGroup shown, RentGroup next) {
        Map<String, Object> checklist = new HashMap<>();
        if (stored.get("checklist") instanceof Map) {
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) stored.get("checklist")).entrySet()) {
                checklist.put((String) entry.getKey(), entry.getValue());
            }
        }
        if (next.contractChecked != shown.contractChecked) { checklist.put("contractChecked", next.contractChecked); }
        if (next.depositDiscussed != shown.depositDiscussed) { checklist.put("depositDiscussed", next.depositDiscussed); }
        if (next.signerUid != null && !next.signerUid.equals(shown.signerUid)) { checklist.put("signerUid", next.signerUid); }
        return checklist;
    }

    /** What another student may see: the first name of a Connection, otherwise the initials. */
    static String name(String firstName, String initials) {
        if (firstName != null && !firstName.trim().isEmpty()) { return firstName.trim(); }
        StringBuilder dotted = new StringBuilder();
        for (char letter : (initials == null ? "" : initials).toCharArray()) {
            if (Character.isLetter(letter)) { dotted.append(Character.toUpperCase(letter)).append('.'); }
        }
        return dotted.length() == 0 ? "?" : dotted.toString();
    }

    /**
     * A Listing as a Target Unit. Rooms go from large to small and then by ID, so that every member starts from the same
     * default split.
     */
    static TargetUnit listing(String id, Map<String, Object> listing, List<Map<String, Object>> rooms) {
        List<Map<String, Object>> ordered = new ArrayList<>(rooms);
        ordered.removeIf(room -> !TYPES.contains(room.get("type")));
        ordered.sort((a, b) -> {
            int byType = Integer.compare(TYPES.indexOf(a.get("type")), TYPES.indexOf(b.get("type")));
            return byType != 0 ? byType : String.valueOf(a.get("roomId")).compareTo(String.valueOf(b.get("roomId")));
        });
        List<String> types = new ArrayList<>();
        int vacant = 0;
        for (Map<String, Object> room : ordered) {
            types.add((String) room.get("type"));
            if ("vacant".equals(room.get("status"))) { vacant++; }
        }
        Object deposit = listing.get("depositSen");
        return new TargetUnit(TargetUnit.Source.LISTING, id, text(listing.get("buildingName")),
                number(listing.get("totalRentSen")), types, vacant, deposit instanceof Long ? (Long) deposit : null);
    }

    static GroupRepository.Problem problem(WorkerApi.Problem problem, String reason) {
        switch (reason) {
            case "wrong-code": return GroupRepository.Problem.WRONG_CODE;
            case "code-expired": return GroupRepository.Problem.EXPIRED_CODE;
            case "group-full": return GroupRepository.Problem.FULL;
            case "already-in-group": return GroupRepository.Problem.ALREADY_IN_GROUP;
            case "already-exists": return GroupRepository.Problem.IN_HOUSEHOLD;
            case "failed-precondition":
            case "permission-denied":
            case "not-found":
            case "group-confirmed":
            case "no-such-request":
            case "access-denied": return GroupRepository.Problem.CHANGED;
            default: break;
        }
        switch (problem) {
            case AUTH: return GroupRepository.Problem.AUTH;
            case NOT_CONFIGURED: return GroupRepository.Problem.UNAVAILABLE;
            case LIMIT: return GroupRepository.Problem.LIMIT;
            default: return GroupRepository.Problem.NETWORK;
        }
    }

    private static String lower(Enum<?> value) { return value.name().toLowerCase(Locale.ROOT); }
    private static String upper(Object value) { return text(value).toUpperCase(Locale.ROOT); }

    private static List<String> strings(Object value) {
        List<String> strings = new ArrayList<>();
        if (value instanceof List) {
            for (Object entry : (List<?>) value) { strings.add(text(entry)); }
        }
        return strings;
    }

    private static List<Map<?, ?>> maps(Object value) {
        List<Map<?, ?>> maps = new ArrayList<>();
        if (value instanceof List) {
            for (Object entry : (List<?>) value) {
                if (!(entry instanceof Map)) { throw new IllegalArgumentException("Invalid Group list"); }
                maps.add((Map<?, ?>) entry);
            }
        }
        return maps;
    }

    static String text(Object value) {
        if (!(value instanceof String) || ((String) value).isEmpty()) { throw new IllegalArgumentException("Invalid Group text"); }
        return (String) value;
    }

    private static long number(Object value) {
        if (!(value instanceof Long) || (Long) value < 0) { throw new IllegalArgumentException("Invalid Group number"); }
        return (Long) value;
    }
}
