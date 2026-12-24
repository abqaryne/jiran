package com.jiran.app.ui.unit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.jiran.app.R;
import com.jiran.app.data.Expense;
import com.jiran.app.domain.balance.ExpenseSplitter;
import com.jiran.app.domain.balance.Transfer;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;

public final class UnitOverviewTest {
    @Test public void iconFollowsTheTitleAndFallsBackToAReceipt() {
        assertEquals(R.drawable.ic_wifi, UnitOverview.icon("Unifi WiFi"));
        assertEquals(R.drawable.ic_bolt, UnitOverview.icon("TNB electricity"));
        assertEquals(R.drawable.ic_receipt_long, UnitOverview.icon("Plumber"));
        assertEquals(R.drawable.ic_receipt_long, UnitOverview.icon(null));
    }

    @Test public void oneSenOfRoundingIsStillAnEqualSplit() {
        Expense expense = new Expense();
        expense.splitAmong = ExpenseSplitter.splitEqual(10000L, Arrays.asList("a", "b", "c"));
        assertTrue(UnitOverview.equalSplit(expense));
        Map<String, Long> amounts = new LinkedHashMap<>();
        amounts.put("a", 6000L);
        amounts.put("b", 4000L);
        expense.splitAmong = ExpenseSplitter.splitByAmount(10000L, amounts);
        assertFalse(UnitOverview.equalSplit(expense));
        expense.splitAmong = null;
        assertFalse(UnitOverview.equalSplit(expense));
    }

    @Test public void namesOnlyThePeopleInTheTransfersWithMe() {
        assertEquals(Collections.singletonList("Occupant of the Master room"), UnitOverview.others(Arrays.asList(
                new Transfer("occupant_master", "me", 100L), new Transfer("occupant_master", "x", 50L)), "me"));
        assertEquals("Master room", UnitOverview.initial("occupant_master", "me"));
        assertEquals("You", UnitOverview.initial("me", "me"));
    }
}
