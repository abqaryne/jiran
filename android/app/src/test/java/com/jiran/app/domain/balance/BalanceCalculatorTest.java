package com.jiran.app.domain.balance;

import static org.junit.Assert.assertEquals;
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

public class BalanceCalculatorTest {

    @Test
    public void twoMembersOneExpense() {
        Household household = household("a", "b");
        Expense electricity = expense("e1", 10000L, "a",
                ExpenseSplitter.splitEqual(10000L, Arrays.asList("a", "b")), false);

        Map<String, Long> balances = BalanceCalculator.computeBalances(household,
                Collections.singletonList(electricity));
        assertBalance(balances, "a", 5000L, "b", -5000L);
        assertZeroSum(balances);

        List<Transfer> transfers = BalanceCalculator.computeSettleUp(balances);
        assertEquals(Collections.singletonList(new Transfer("b", "a", 5000L)), transfers);
        assertTransfersClearBalances(balances, transfers);
    }

    @Test
    public void fourMembersWithMemberWhoPaidNothingAndRounding() {
        Household household = household("a", "b", "c", "d");
        // d pays nothing across all expenses.
        Expense rent = expense("e1", 160000L, "a",
                ExpenseSplitter.splitEqual(160000L, household.memberUids), false);
        Expense wifi = expense("e2", 10000L, "b",
                ExpenseSplitter.splitEqual(10000L, Arrays.asList("a", "b", "c")), false);
        Expense groceries = expense("e3", 5000L, "c",
                ExpenseSplitter.splitEqual(5000L, household.memberUids), false);

        Map<String, Long> balances = BalanceCalculator.computeBalances(household,
                Arrays.asList(rent, wifi, groceries));
        // a: +160000 - 40000 - 3334 - 1250 = +115416
        // b: +10000  - 40000 - 3333 - 1250 = -34583
        // c: +5000   - 40000 - 3333 - 1250 = -39583
        // d: +0      - 40000 - 0    - 1250 = -41250
        assertBalance(balances, "a", 115416L, "b", -34583L, "c", -39583L, "d", -41250L);
        assertZeroSum(balances);

        List<Transfer> transfers = BalanceCalculator.computeSettleUp(balances);
        assertEquals(3, transfers.size());
        assertTransfersClearBalances(balances, transfers);
    }

    @Test
    public void rentSplitByRoomPriceMatchesUnitPrices() {
        Household household = household("host", "med", "small");
        Map<String, Long> roomPrices = new LinkedHashMap<>();
        roomPrices.put("host", 65000L);
        roomPrices.put("med", 50000L);
        roomPrices.put("small", 35000L);
        Expense rent = expense("rent", 150000L, "host",
                ExpenseSplitter.splitByRoomPrice(150000L, roomPrices), false);

        Map<String, Long> balances = BalanceCalculator.computeBalances(household,
                Collections.singletonList(rent));
        assertBalance(balances, "host", 85000L, "med", -50000L, "small", -35000L);
        assertZeroSum(balances);

        List<Transfer> transfers = BalanceCalculator.computeSettleUp(balances);
        assertEquals(2, transfers.size());
        assertTransfersClearBalances(balances, transfers);
    }

    @Test
    public void settledExpensesAreIgnored() {
        Household household = household("a", "b");
        Expense settled = expense("e1", 10000L, "a",
                ExpenseSplitter.splitEqual(10000L, household.memberUids), true);
        Expense active = expense("e2", 4000L, "b",
                ExpenseSplitter.splitEqual(4000L, household.memberUids), false);

        Map<String, Long> balances = BalanceCalculator.computeBalances(household,
                Arrays.asList(settled, active));
        assertBalance(balances, "a", -2000L, "b", 2000L);
        assertZeroSum(balances);
    }

    @Test
    public void departedMemberAndOccupantStillConserveZeroSum() {
        Household household = household("host", "current");
        Expense rent = expense("e1", 9000L, "host",
                ExpenseSplitter.splitEqual(9000L, Arrays.asList("host", "current", "leaver")), false);

        Map<String, Long> balances = BalanceCalculator.computeBalances(household,
                Collections.singletonList(rent));
        assertBalance(balances, "host", 6000L, "current", -3000L, "leaver", -3000L);
        assertZeroSum(balances);
    }

    @Test
    public void settleUpFindsStrictlyMinimumTransfersWhenGreedyIsSuboptimal() {
        // Greedy largest-debtor-to-largest-creditor gives 4 transfers:
        // a->e (4), a->c (2), b->c (1), b->d (3).
        // Exact subset partition finds two disjoint zero-sum subsets {b, e} and {a, c, d} -> 3 transfers.
        Map<String, Long> balances = new LinkedHashMap<>();
        balances.put("a", -600L);
        balances.put("b", -400L);
        balances.put("c", 300L);
        balances.put("d", 300L);
        balances.put("e", 400L);

        List<Transfer> transfers = BalanceCalculator.computeSettleUp(balances);
        assertEquals(3, transfers.size());
        assertTransfersClearBalances(balances, transfers);
    }

    @Test
    public void settleUpReturnsEmptyListWhenAllBalanced() {
        Map<String, Long> balances = new LinkedHashMap<>();
        balances.put("a", 0L);
        balances.put("b", 0L);
        assertTrue(BalanceCalculator.computeSettleUp(balances).isEmpty());
    }

    @Test
    public void settleUpHandlesHugeZeroSumBalancesWithoutOverflow() {
        Map<String, Long> balances = new LinkedHashMap<>();
        balances.put("a", Long.MAX_VALUE);
        balances.put("b", Long.MAX_VALUE);
        balances.put("c", -Long.MAX_VALUE);
        balances.put("d", -Long.MAX_VALUE);

        List<Transfer> transfers = BalanceCalculator.computeSettleUp(balances);
        assertEquals(2, transfers.size());
        assertTransfersClearBalances(balances, transfers);
    }

    @Test
    public void settleUpFallbackWorksAboveExactSolveLimit() {
        Map<String, Long> balances = new LinkedHashMap<>();
        for (int i = 0; i < 7; i++) {
            balances.put("d" + i, -100L);
            balances.put("c" + i, 100L);
        }
        List<Transfer> transfers = BalanceCalculator.computeSettleUp(balances);
        assertEquals(7, transfers.size());
        assertTransfersClearBalances(balances, transfers);
    }

    @Test
    public void rejectsNonZeroBalancesAndInvalidExpenses() {
        Map<String, Long> badBalances = new LinkedHashMap<>();
        badBalances.put("a", 100L);
        badBalances.put("b", -99L);
        assertThrows(IllegalArgumentException.class, () -> BalanceCalculator.computeSettleUp(badBalances));

        Map<String, Long> minValueBalance = new LinkedHashMap<>();
        minValueBalance.put("a", Long.MIN_VALUE);
        minValueBalance.put("b", Long.MAX_VALUE);
        minValueBalance.put("c", 1L);
        assertThrows(IllegalArgumentException.class, () -> BalanceCalculator.computeSettleUp(minValueBalance));

        Household household = household("a", "b");
        Expense mismatched = expense("e1", 1000L, "a",
                Arrays.asList(new Expense.Share("a", 500L), new Expense.Share("b", 400L)), false);
        assertThrows(IllegalArgumentException.class,
                () -> BalanceCalculator.computeBalances(household, Collections.singletonList(mismatched)));
    }

    @Test
    public void emptyExpensesAndNullExpensesReturnZeroBalances() {
        Household household = household("a", "b");
        assertBalance(BalanceCalculator.computeBalances(household, Collections.emptyList()), "a", 0L, "b", 0L);
        assertBalance(BalanceCalculator.computeBalances(household, null), "a", 0L, "b", 0L);
    }

    @Test
    public void returnedCollectionsAreUnmodifiable() {
        Household household = household("a", "b");
        Expense expense = expense("e1", 100L, "a",
                ExpenseSplitter.splitEqual(100L, household.memberUids), false);
        Map<String, Long> balances = BalanceCalculator.computeBalances(household,
                Collections.singletonList(expense));
        List<Transfer> transfers = BalanceCalculator.computeSettleUp(balances);

        assertThrows(UnsupportedOperationException.class, () -> balances.put("c", 0L));
        assertThrows(UnsupportedOperationException.class, () -> transfers.clear());
    }

    @Test
    public void transferEqualityAndValidation() {
        Transfer t1 = new Transfer("b", "a", 500L);
        Transfer t2 = new Transfer("b", "a", 500L);
        assertEquals(t1, t2);
        assertEquals(t1.hashCode(), t2.hashCode());
        assertEquals("b -> a: 500 sen", t1.toString());

        assertThrows(IllegalArgumentException.class, () -> new Transfer("a", "a", 100L));
        assertThrows(IllegalArgumentException.class, () -> new Transfer("a", "b", 0L));
        assertThrows(IllegalArgumentException.class, () -> new Transfer("a", "b", -10L));
        assertThrows(IllegalArgumentException.class, () -> new Transfer(" ", "b", 10L));
    }

    private static Household household(String... memberUids) {
        Household household = new Household();
        household.householdId = "h1";
        household.memberUids = Arrays.asList(memberUids);
        return household;
    }

    private static Expense expense(String id, long amountSen, String paidByUid,
            List<Expense.Share> shares, boolean settled) {
        Expense expense = new Expense();
        expense.expenseId = id;
        expense.householdId = "h1";
        expense.description = "Sample";
        expense.amountSen = amountSen;
        expense.paidByUid = paidByUid;
        expense.splitAmong = shares;
        expense.date = new Date(0L);
        expense.settled = settled;
        return expense;
    }

    private static void assertBalance(Map<String, Long> actual, Object... pairs) {
        assertEquals(pairs.length / 2, actual.size());
        for (int i = 0; i < pairs.length; i += 2) {
            String uid = (String) pairs[i];
            long expected = ((Number) pairs[i + 1]).longValue();
            assertEquals("balance for " + uid, Long.valueOf(expected), actual.get(uid));
        }
    }

    private static void assertZeroSum(Map<String, Long> balances) {
        long sum = 0;
        for (long value : balances.values()) {
            sum += value;
        }
        assertEquals(0L, sum);
    }

    private static void assertTransfersClearBalances(Map<String, Long> original, List<Transfer> transfers) {
        Map<String, Long> remaining = new LinkedHashMap<>(original);
        for (Transfer transfer : transfers) {
            assertTrue(transfer.amountSen > 0);
            remaining.put(transfer.fromUid, remaining.get(transfer.fromUid) + transfer.amountSen);
            remaining.put(transfer.toUid, remaining.get(transfer.toUid) - transfer.amountSen);
        }
        for (Map.Entry<String, Long> entry : remaining.entrySet()) {
            assertEquals("residual for " + entry.getKey(), Long.valueOf(0L), entry.getValue());
        }
    }
}
