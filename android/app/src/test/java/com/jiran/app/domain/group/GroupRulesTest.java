package com.jiran.app.domain.group;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.jiran.app.domain.group.RentGroup.Member;
import com.jiran.app.domain.group.RentGroup.MemberStatus;
import com.jiran.app.domain.group.RentGroup.Person;
import com.jiran.app.domain.group.RentGroup.SplitOption;
import com.jiran.app.domain.group.RentGroup.Status;
import java.util.Arrays;
import org.junit.Test;

/** E9.2 acceptance: exact totals, resets, size limits and who may confirm. */
public class GroupRulesTest {
    private static Person person(String uid) { return new Person(uid, uid.toUpperCase(), "FSKTM Year 2"); }

    private static RentGroup group(int members, int max) {
        RentGroup group = GroupRules.create(person("a"), " Friends ", max);
        for (int i = 1; i < members; i++) {
            group.joinRequests.add(person(String.valueOf((char) ('a' + i))));
            group = GroupRules.answer(group, String.valueOf((char) ('a' + i)), true);
        }
        return group;
    }

    private static TargetUnit unit(long rentSen) {
        return new TargetUnit(TargetUnit.Source.LISTING, "u", "Unit", rentSen, Arrays.asList("master", "medium", "small"), 3);
    }

    private static RentGroup allIn(RentGroup group) {
        for (Member member : group.members) {
            group = GroupRules.accept(group, member.person.uid);
            group = GroupRules.status(group, member.person.uid, MemberStatus.IN, "");
        }
        return group;
    }

    @Test public void everySplitAddsUpExactly() {
        for (int members = 2; members <= 8; members++) {
            for (long rent : new long[] {1, 100001, 150000, 165050, 999999}) {
                RentGroup group = GroupRules.target(group(members, 8), unit(rent));
                assertEquals(0, GroupRules.missingSen(group));
                assertEquals(0, GroupRules.missingSen(GroupRules.split(group, SplitOption.EQUAL)));
                assertEquals(0, GroupRules.missingSen(GroupRules.split(group, SplitOption.CUSTOM)));
            }
        }
    }

    @Test public void figmaExampleSplitsFifteenHundred() {
        RentGroup group = GroupRules.target(group(3, 5), unit(150000));
        assertEquals(65000, group.members.get(0).priceSen);
        assertEquals(50000, group.members.get(1).priceSen);
        assertEquals(35000, group.members.get(2).priceSen);
        assertEquals(50000, GroupRules.split(group, SplitOption.EQUAL).members.get(0).priceSen);
    }

    @Test public void sizeStaysBetweenTwoAndEightAndAboveTheMembers() {
        assertThrows(IllegalArgumentException.class, () -> GroupRules.create(person("a"), "", 1));
        assertThrows(IllegalArgumentException.class, () -> GroupRules.create(person("a"), "", 9));
        RentGroup group = group(3, 5);
        assertThrows(IllegalArgumentException.class, () -> GroupRules.changeMax(group, 2));
        assertEquals(3, GroupRules.changeMax(group, 3).maxMembers);
    }

    @Test public void fullGroupRefusesAnotherMemberButCanDecline() {
        RentGroup group = group(2, 2);
        group.joinRequests.add(person("z"));
        assertThrows(IllegalStateException.class, () -> GroupRules.answer(group, "z", true));
        RentGroup declined = GroupRules.answer(group, "z", false);
        assertEquals(2, declined.members.size());
        assertTrue(declined.joinRequests.isEmpty());
    }

    @Test public void codeIsCleanedAndExpires() {
        assertEquals("K7M2QX", GroupRules.code(" k7m-2qx "));
        assertNull(GroupRules.code("K7M2Q"));
        RentGroup group = group(1, 4);
        group.inviteExpiresAt = 1000;
        assertFalse(GroupRules.codeExpired(group, 999));
        assertTrue(GroupRules.codeExpired(group, 1000));
    }

    @Test public void anyPriceChangeResetsEveryAcceptance() {
        RentGroup agreed = allIn(GroupRules.target(group(3, 5), unit(150000)));
        assertTrue(GroupRules.canConfirm(agreed));
        for (RentGroup changed : Arrays.asList(GroupRules.customPrice(agreed, "a", 60000),
                GroupRules.split(agreed, SplitOption.EQUAL), GroupRules.swapRooms(agreed, "a", "c"),
                GroupRules.target(agreed, unit(160000)), GroupRules.leave(agreed, "b"))) {
            for (Member member : changed.members) { assertFalse(member.accepted); }
            assertFalse(GroupRules.canConfirm(changed));
        }
        assertSame(agreed, GroupRules.customPrice(agreed, "a", 65000));
        assertTrue(GroupRules.canConfirm(agreed));
    }

    @Test public void customPricesThatDoNotAddUpCannotBeAccepted() {
        RentGroup group = GroupRules.customPrice(GroupRules.target(group(3, 5), unit(150000)), "a", 60000);
        assertEquals(5000, GroupRules.missingSen(group));
        assertThrows(IllegalStateException.class, () -> GroupRules.accept(group, "a"));
        assertTrue(GroupRules.addsUp(GroupRules.customPrice(group, "c", 40000)));
    }

    @Test public void swappingMovesTheCustomPriceWithTheRoom() {
        RentGroup group = GroupRules.target(group(3, 5), unit(150000));
        group = GroupRules.customPrice(GroupRules.customPrice(group, "a", 60000), "c", 40000);
        RentGroup swapped = GroupRules.swapRooms(group, "a", "c");
        assertEquals("small", swapped.member("a").roomType);
        assertEquals(40000, swapped.member("a").priceSen);
        assertTrue(GroupRules.addsUp(swapped));
    }

    @Test public void leavingATwoPersonGroupDissolvesIt() {
        assertEquals(Status.DISSOLVED, GroupRules.leave(group(2, 4), "b").status);
        assertEquals(Status.FORMING, GroupRules.leave(group(3, 4), "b").status);
    }

    @Test public void confirmNeedsEveryoneInButNotTheChecklist() {
        RentGroup agreed = allIn(GroupRules.target(group(3, 5), unit(150000)));
        RentGroup unsure = GroupRules.status(agreed, "b", MemberStatus.NEEDS_CHANGES, " too much ");
        assertFalse(GroupRules.canConfirm(unsure));
        assertEquals("b", GroupRules.waitingFor(unsure).person.uid);
        assertEquals("too much", unsure.member("b").note);
        assertFalse(agreed.contractChecked);
        assertEquals(Status.CONFIRMED, GroupRules.confirm(agreed, "c").status);
        assertEquals(Status.FORMING, GroupRules.leave(GroupRules.confirm(agreed, "c"), "a").status);
        assertThrows(IllegalStateException.class, () -> GroupRules.confirm(agreed, "stranger"));
        assertThrows(IllegalStateException.class, () -> GroupRules.confirm(unsure, "a"));
    }

    @Test public void oneMemberAloneCannotConfirm() {
        assertFalse(GroupRules.canConfirm(allIn(GroupRules.target(group(1, 4), unit(150000)))));
    }
}
