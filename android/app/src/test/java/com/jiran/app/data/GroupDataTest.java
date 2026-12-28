package com.jiran.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.firebase.Timestamp;
import com.jiran.app.domain.group.GroupRules;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.RentGroup.MemberStatus;
import com.jiran.app.domain.group.RentGroup.Person;
import com.jiran.app.domain.group.RentGroup.SplitOption;
import com.jiran.app.domain.group.TargetUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/** E9.2: stored Groups become RentGroups, and only what the Rules allow is written back. */
public final class GroupDataTest {
    private static final TargetUnit UNIT = new TargetUnit(TargetUnit.Source.LISTING, "l1", "Fictional A", 150000,
            Arrays.asList("master", "medium"), 2);

    private static Map<String, Object> status(String uid, String status) {
        return new HashMap<>(Map.of("uid", uid, "status", status, "note", ""));
    }

    private static Map<String, Object> room(String uid, String type, long priceSen) {
        return new HashMap<>(Map.of("memberUid", uid, "roomType", type, "priceSen", priceSen));
    }

    /** As the server leaves a Group after somebody joined: people and a target, no prices. */
    private static Map<String, Object> stored() {
        Map<String, Object> data = new HashMap<>();
        data.put("groupId", "g1");
        data.put("createdByUid", "amy");
        data.put("memberUids", Arrays.asList("amy", "ben"));
        data.put("maxMembers", 4L);
        data.put("inviteCode", "K7M2QX");
        data.put("inviteExpiresAt", new Timestamp(1000, 0));
        data.put("joinRequests", Collections.singletonList(Map.of("uid", "cat", "requestedAt", new Timestamp(900, 0))));
        data.put("roomSplit", Collections.emptyList());
        data.put("splitOption", "room_type");
        data.put("acceptedBy", Collections.emptyList());
        data.put("memberStatus", Arrays.asList(status("amy", "in"), status("ben", "not_sure")));
        data.put("checklist", Map.of("contractChecked", false, "depositDiscussed", false));
        data.put("status", "forming");
        data.put("targetListingId", "l1");
        return data;
    }

    private static Map<String, Object> priced(String... accepted) {
        Map<String, Object> data = stored();
        data.put("roomSplit", Arrays.asList(room("amy", "medium", 70000), room("ben", "master", 80000)));
        data.put("splitOption", "custom");
        data.put("acceptedBy", Arrays.asList(accepted));
        return data;
    }

    private static RentGroup group(Map<String, Object> data) {
        return GroupData.from(data, uid -> new Person(uid, uid, ""), UNIT);
    }

    @Test public void readsPeopleRequestsAndTheSavedPrices() {
        RentGroup group = group(priced("ben"));
        assertEquals(Arrays.asList("amy", "ben", "cat"), GroupData.people(priced()));
        assertEquals("cat", group.joinRequests.get(0).uid);
        assertEquals(1_000_000, group.inviteExpiresAt);
        assertEquals(SplitOption.CUSTOM, group.splitOption);
        assertEquals("medium", group.member("amy").roomType);
        assertEquals(80000, group.member("ben").priceSen);
        assertTrue(group.member("ben").accepted);
        assertFalse(group.member("amy").accepted);
        assertEquals(MemberStatus.IN, group.member("amy").status);
        assertNull(group.signerUid);
    }

    @Test public void withoutPricesForEverybodyTheGroupStartsFromTheDefaultSplit() {
        RentGroup group = group(stored());
        assertTrue(GroupRules.addsUp(group));
        Map<String, Object> half = priced("amy");
        half.put("roomSplit", Collections.singletonList(room("amy", "medium", 70000)));
        assertEquals(group.member("amy").priceSen, group(half).member("amy").priceSen);
        assertFalse(group(half).member("amy").accepted);
    }

    @Test public void aTargetThatCannotBeReadIsShownAsNoneAndNeverWrittenAway() {
        Map<String, Object> data = priced("ben");
        RentGroup shown = GroupData.from(data, uid -> new Person(uid, uid, ""), null);
        assertNull(shown.target);
        Map<String, Object> changes = GroupData.changes(data, shown,
                GroupRules.status(shown, "amy", MemberStatus.NOT_SURE, ""), "amy");
        assertEquals(Collections.singleton("memberStatus"), changes.keySet());
    }

    @Test public void ownStatusLeavesEveryoneElseAsStored() {
        Map<String, Object> data = priced();
        RentGroup shown = group(data);
        Map<String, Object> changes = GroupData.changes(data, shown,
                GroupRules.status(shown, "ben", MemberStatus.NEEDS_CHANGES, " Too much "), "ben");
        Map<String, Object> mine = status("ben", "needs_changes");
        mine.put("note", "Too much");
        assertEquals(Map.of("memberStatus", Arrays.asList(status("amy", "in"), mine)), changes);
    }

    @Test public void acceptingSavedPricesAddsOnlyMe() {
        Map<String, Object> data = priced("ben");
        RentGroup shown = group(data);
        RentGroup next = GroupRules.accept(shown, "amy");
        Map<String, Object> changes = GroupData.changes(data, shown, next, "amy");
        assertEquals(Map.of("acceptedBy", Arrays.asList("ben", "amy")), changes);
        assertFalse(GroupData.acceptsLater(shown, next, "amy", changes));
    }

    @Test public void acceptingTheDefaultSplitSavesThePricesFirst() {
        Map<String, Object> data = stored();
        RentGroup shown = group(data);
        RentGroup next = GroupRules.accept(shown, "amy");
        Map<String, Object> changes = GroupData.changes(data, shown, next, "amy");
        assertEquals(2, ((List<?>) changes.get("roomSplit")).size());
        assertEquals(Collections.emptyList(), changes.get("acceptedBy"));
        assertTrue(GroupData.acceptsLater(shown, next, "amy", changes));
    }

    @Test public void aNewPriceVoidsEveryAcceptance() {
        Map<String, Object> data = priced("amy", "ben");
        RentGroup shown = group(data);
        RentGroup next = GroupRules.customPrice(shown, "amy", 60000);
        Map<String, Object> changes = GroupData.changes(data, shown, next, "amy");
        assertEquals(Collections.emptyList(), changes.get("acceptedBy"));
        assertEquals("custom", changes.get("splitOption"));
        assertFalse(GroupData.acceptsLater(shown, next, "amy", changes));
    }

    @Test public void aNewTargetReplacesTheOldKind() {
        Map<String, Object> data = priced();
        RentGroup shown = group(data);
        TargetUnit evaluated = new TargetUnit(TargetUnit.Source.EVALUATION, "e1", "Fictional B", 120000,
                Arrays.asList("master", "small"), 2);
        Map<String, Object> changes = GroupData.changes(data, shown, GroupRules.target(shown, evaluated), "amy");
        assertEquals("e1", changes.get("targetEvalId"));
        assertTrue(changes.containsKey("targetListingId"));
        assertNull(changes.get("targetListingId"));
        assertEquals(2, ((List<?>) changes.get("roomSplit")).size());
    }

    @Test public void theChecklistKeepsWhatAnotherMemberTicked() {
        Map<String, Object> data = priced();
        RentGroup shown = group(data);
        RentGroup next = shown.copy();
        next.contractChecked = true;
        data.put("checklist", Map.of("contractChecked", false, "depositDiscussed", true));
        assertEquals(Map.of("checklist", Map.of("contractChecked", true, "depositDiscussed", true)),
                GroupData.changes(data, shown, next, "amy"));
    }

    @Test public void confirmingWritesTheSignerAndTheStatus() {
        Map<String, Object> data = priced("amy", "ben");
        data.put("memberStatus", Arrays.asList(status("amy", "in"), status("ben", "in")));
        RentGroup shown = group(data);
        assertEquals(Map.of("status", "confirmed",
                "checklist", Map.of("contractChecked", false, "depositDiscussed", false, "signerUid", "ben")),
                GroupData.changes(data, shown, GroupRules.confirm(shown, "ben"), "amy"));
    }

    @Test public void onlyWhatTheStudentJudgedCountsAsMoved() {
        Map<String, Object> now = priced();
        now.put("joinRequests", Collections.emptyList());
        now.put("memberStatus", Collections.emptyList());
        assertFalse(GroupData.moved(priced(), now));
        // Another member's acceptance does not make mine old.
        assertFalse(GroupData.moved(priced(), priced("ben")));
        now.put("memberUids", new ArrayList<>(Arrays.asList("amy", "ben", "cat")));
        assertTrue(GroupData.moved(priced(), now));
        assertTrue(GroupData.moved(stored(), priced()));
    }

    @Test public void aListingGivesEveryMemberTheSameRoomOrder() {
        Map<String, Object> listing = Map.of("buildingName", "Fictional A", "totalRentSen", 150000L, "depositSen", 300000L);
        List<Map<String, Object>> rooms = Arrays.asList(Map.of("roomId", "b", "type", "small", "status", "occupied"),
                Map.of("roomId", "c", "type", "master", "status", "vacant"));
        TargetUnit unit = GroupData.listing("l1", listing, rooms);
        assertEquals(Arrays.asList("master", "small"), unit.roomTypes);
        assertEquals(1, unit.vacantRooms);
        assertEquals(Long.valueOf(300000), unit.depositSen);
        assertThrows(IllegalArgumentException.class, () -> GroupData.listing("l1", listing, Collections.emptyList()));
    }

    @Test public void namesNeverShowMoreThanAllowed() {
        assertEquals("Aisyah", GroupData.name(" Aisyah ", "AR"));
        assertEquals("A.R.", GroupData.name(null, "ar"));
        assertEquals("?", GroupData.name("", null));
    }

    @Test public void serverRefusalsKeepTheirMeaning() {
        assertEquals(GroupRepository.Problem.WRONG_CODE, GroupData.problem(WorkerApi.Problem.DENIED, "wrong-code"));
        assertEquals(GroupRepository.Problem.EXPIRED_CODE, GroupData.problem(WorkerApi.Problem.CONFLICT, "code-expired"));
        assertEquals(GroupRepository.Problem.FULL, GroupData.problem(WorkerApi.Problem.CONFLICT, "group-full"));
        assertEquals(GroupRepository.Problem.ALREADY_IN_GROUP,
                GroupData.problem(WorkerApi.Problem.CONFLICT, "already-in-group"));
        assertEquals(GroupRepository.Problem.LIMIT, GroupData.problem(WorkerApi.Problem.LIMIT, "too-many-requests"));
        assertEquals(GroupRepository.Problem.IN_HOUSEHOLD, GroupData.problem(WorkerApi.Problem.CONFLICT, "already-exists"));
        assertEquals(GroupRepository.Problem.CHANGED, GroupData.problem(WorkerApi.Problem.CONFLICT, "failed-precondition"));
        assertEquals(GroupRepository.Problem.UNAVAILABLE, GroupData.problem(WorkerApi.Problem.NOT_CONFIGURED, ""));
        assertEquals(GroupRepository.Problem.NETWORK, GroupData.problem(WorkerApi.Problem.UNAVAILABLE, "service-unavailable"));
    }
}
