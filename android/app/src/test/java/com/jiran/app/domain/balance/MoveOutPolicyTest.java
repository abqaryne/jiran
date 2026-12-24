package com.jiran.app.domain.balance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.jiran.app.data.Expense;
import com.jiran.app.data.Household;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class MoveOutPolicyTest {

    @Test
    public void lastMemberLeavingClosesHouseholdAndPreservesBalance() {
        Household h = household("active", "host", "host");
        MoveOutPolicy.MoveOutPlan plan = MoveOutPolicy.planMoveOut(h, "host", null, Collections.emptyList());
        assertEquals(MoveOutPolicy.Action.CLOSE_HOUSEHOLD, plan.action);
        assertNull(plan.nextHostUid);
        assertEquals(0L, plan.leaverBalanceSen);
        assertFalse(plan.hasUnsettledBalance);
    }

    @Test
    public void nonHostLeavesWithUnsettledBalanceRecorded() {
        Household h = household("active", "host", "host", "m2", "m3");
        Expense rent = expense("e1", 150000L, "host",
                ExpenseSplitter.splitEqual(150000L, h.memberUids), false);

        MoveOutPolicy.MoveOutPlan plan = MoveOutPolicy.planMoveOut(h, "m2", null, Collections.singletonList(rent));
        assertEquals(MoveOutPolicy.Action.MEMBER_LEAVES, plan.action);
        assertEquals("host", plan.nextHostUid);
        assertEquals(-50000L, plan.leaverBalanceSen);
        assertTrue(plan.hasUnsettledBalance);
    }

    @Test
    public void hostHandsOverToAnotherMember() {
        Household h = household("active", "host", "host", "m2", "m3");
        Expense bill = expense("e1", 9000L, "host",
                ExpenseSplitter.splitEqual(9000L, h.memberUids), false);

        MoveOutPolicy.MoveOutPlan plan = MoveOutPolicy.planMoveOut(h, "host", "m2", Collections.singletonList(bill));
        assertEquals(MoveOutPolicy.Action.HANDOVER_HOST, plan.action);
        assertEquals("m2", plan.nextHostUid);
        assertEquals(6000L, plan.leaverBalanceSen);
        assertTrue(plan.hasUnsettledBalance);
    }

    @Test
    public void hostLeavesWithNoSuccessorClosesListingAndKeepsHousehold() {
        Household h = household("active", "host", "host", "m2");
        MoveOutPolicy.MoveOutPlan plan = MoveOutPolicy.planMoveOut(h, "host", null, Collections.emptyList());
        assertEquals(MoveOutPolicy.Action.CLOSE_LISTING_AND_STAY, plan.action);
        assertNull(plan.nextHostUid);
    }

    @Test
    public void rejectsInvalidHandoverAndClosedHousehold() {
        Household active = household("active", "host", "host", "m2");
        assertThrows(IllegalArgumentException.class,
                () -> MoveOutPolicy.planMoveOut(active, "host", "host", Collections.emptyList()));
        assertThrows(IllegalArgumentException.class,
                () -> MoveOutPolicy.planMoveOut(active, "host", "stranger", Collections.emptyList()));
        assertThrows(IllegalArgumentException.class,
                () -> MoveOutPolicy.planMoveOut(active, "m2", "host", Collections.emptyList()));
        assertThrows(IllegalArgumentException.class,
                () -> MoveOutPolicy.planMoveOut(active, "stranger", null, Collections.emptyList()));

        Household solo = household("active", "host", "host");
        assertThrows(IllegalArgumentException.class,
                () -> MoveOutPolicy.planMoveOut(solo, "host", "m2", Collections.emptyList()));

        Household closed = household("closed", "host", "host", "m2");
        assertThrows(IllegalArgumentException.class,
                () -> MoveOutPolicy.planMoveOut(closed, "m2", null, Collections.emptyList()));
    }

    @Test
    public void roomPriceUpdateAllowsVacantChangeWithinUnitRent() {
        Map<String, Long> current = prices("master", 65000L, "medium", 50000L, "small", 35000L);
        Map<String, Long> keepPrevious = prices("master", 65000L, "medium", 50000L, "small", 35000L);
        MoveOutPolicy.validateRoomPriceUpdate(150000L, current, "small", keepPrevious, Collections.emptyList());

        Map<String, Long> lowerVacant = prices("master", 65000L, "medium", 50000L, "small", 30000L);
        MoveOutPolicy.validateRoomPriceUpdate(150000L, current, "small", lowerVacant, Collections.emptyList());
    }

    @Test
    public void roomPriceUpdateRejectsExceedingRentOrUnacceptedMemberChange() {
        Map<String, Long> current = prices("master", 65000L, "medium", 50000L, "small", 35000L);
        Map<String, Long> overRent = prices("master", 65000L, "medium", 50000L, "small", 40000L);
        assertThrows(IllegalArgumentException.class, () ->
                MoveOutPolicy.validateRoomPriceUpdate(150000L, current, "small", overRent, Collections.emptyList()));

        Map<String, Long> changeOccupied = prices("master", 60000L, "medium", 55000L, "small", 35000L);
        assertThrows(IllegalArgumentException.class, () ->
                MoveOutPolicy.validateRoomPriceUpdate(
                        150000L, current, "small", changeOccupied, Collections.emptyList()));

        // Succeeds once both affected members accept.
        MoveOutPolicy.validateRoomPriceUpdate(
                150000L, current, "small", changeOccupied, Arrays.asList("master", "medium"));
    }

    private static Household household(String status, String hostUid, String... members) {
        Household h = new Household();
        h.householdId = "h1";
        h.status = status;
        h.hostUid = hostUid;
        h.memberUids = Arrays.asList(members);
        return h;
    }

    private static Expense expense(String id, long amountSen, String paidByUid,
            List<Expense.Share> shares, boolean settled) {
        Expense e = new Expense();
        e.expenseId = id;
        e.householdId = "h1";
        e.description = "Sample";
        e.amountSen = amountSen;
        e.paidByUid = paidByUid;
        e.splitAmong = shares;
        e.date = new Date(0L);
        e.settled = settled;
        return e;
    }

    private static Map<String, Long> prices(Object... pairs) {
        Map<String, Long> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], ((Number) pairs[i + 1]).longValue());
        }
        return map;
    }
}
