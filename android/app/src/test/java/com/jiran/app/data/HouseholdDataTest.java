package com.jiran.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.Map;
import org.junit.Test;

public class HouseholdDataTest {
    @Test public void standaloneUsesAgreedFieldsWithoutListing() {
        Map<String, Object> fields = HouseholdData.standalone("h", "student", " Fictional Unit ", null);
        assertEquals("student", fields.get("hostUid"));
        assertEquals(Collections.singletonList("student"), fields.get("memberUids"));
        assertEquals("Fictional Unit", fields.get("name"));
        assertEquals("active", fields.get("status"));
        assertFalse(fields.containsKey("listingId"));
        assertFalse(fields.containsKey("areaId"));
        assertTrue(((String) fields.get("inviteCode")).matches("[A-Z0-9]{6}"));
        assertEquals("um_area", HouseholdData.standalone("h", "student", "Unit", "um_area").get("areaId"));
        assertThrows(IllegalArgumentException.class, () -> HouseholdData.standalone("h", "student", "  ", null));
        assertThrows(IllegalArgumentException.class, () -> HouseholdData.standalone("../h", "student", "Unit", null));
    }

    private Expense expense() {
        Expense e = new Expense();
        e.expenseId = "e";
        e.householdId = "h";
        e.description = "Fictional bill";
        e.amountSen = 101;
        e.paidByUid = "a";
        e.date = new Date(0);
        e.splitAmong = Arrays.asList(new Expense.Share("a", 51), new Expense.Share("b", 50));
        return e;
    }

    @Test public void expensePreservesExactSenAndRejectsMismatchedDuplicateNegativeShares() {
        Expense e = expense();
        assertEquals(101L, HouseholdData.expense(e).get("amountSen"));
        e.amountSen = 102;
        assertThrows(IllegalArgumentException.class, () -> HouseholdData.expense(e));
        e.amountSen = 101;
        e.splitAmong.get(1).uid = "a";
        assertThrows(IllegalArgumentException.class, () -> HouseholdData.expense(e));
        e.splitAmong.get(1).uid = "b";
        e.splitAmong.get(1).shareSen = -1;
        assertThrows(IllegalArgumentException.class, () -> HouseholdData.expense(e));
        e.amountSen = Long.MAX_VALUE;
        assertThrows(IllegalArgumentException.class, () -> HouseholdData.expense(e));
    }

    @Test public void choreRequiresUniqueRotationAndAssignedMember() {
        Chore c = new Chore();
        c.choreId = "c";
        c.householdId = "h";
        c.task = "Kitchen";
        c.frequency = "weekly";
        c.rotation = Arrays.asList("a", "b");
        c.currentUid = "a";
        c.dueDate = new Date(0);
        assertEquals("weekly", HouseholdData.chore(c).get("frequency"));
        c.currentUid = "outsider";
        assertThrows(IllegalArgumentException.class, () -> HouseholdData.chore(c));
        c.currentUid = "a";
        c.rotation = Arrays.asList("a", "a");
        assertThrows(IllegalArgumentException.class, () -> HouseholdData.chore(c));
    }
}
