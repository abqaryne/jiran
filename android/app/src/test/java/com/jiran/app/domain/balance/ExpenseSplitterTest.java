package com.jiran.app.domain.balance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.jiran.app.data.Expense;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class ExpenseSplitterTest {

    @Test
    public void equalSplitOfRm100ForThreeGivesRemainderToEarliestMembers() {
        List<Expense.Share> shares = ExpenseSplitter.splitEqual(10000L, Arrays.asList("u1", "u2", "u3"));
        assertShares(shares, 10000L, "u1", 3334L, "u2", 3333L, "u3", 3333L);
    }

    @Test
    public void equalSplitOfRm10ForThreeGivesTwoRemainderSenInJoinOrder() {
        List<Expense.Share> shares = ExpenseSplitter.splitEqual(1001L, Arrays.asList("first", "second", "third"));
        assertShares(shares, 1001L, "first", 334L, "second", 334L, "third", 333L);
    }

    @Test
    public void equalSplitTwoAndFourMembers() {
        assertShares(ExpenseSplitter.splitEqual(5001L, Arrays.asList("a", "b")), 5001L, "a", 2501L, "b", 2500L);
        assertShares(ExpenseSplitter.splitEqual(10000L, Arrays.asList("a", "b", "c", "d")),
                10000L, "a", 2500L, "b", 2500L, "c", 2500L, "d", 2500L);
    }

    @Test
    public void equalSplitConservesEverySenAcrossSmallAmountsAndGroupSizes() {
        for (int size = 1; size <= 8; size++) {
            String[] uids = new String[size];
            for (int i = 0; i < size; i++) {
                uids[i] = "m" + i;
            }
            List<String> members = Arrays.asList(uids);
            for (long amount = 1; amount <= 200; amount++) {
                List<Expense.Share> shares = ExpenseSplitter.splitEqual(amount, members);
                long sum = 0;
                for (Expense.Share share : shares) {
                    sum += share.shareSen;
                }
                assertEquals(amount, sum);
            }
        }
    }

    @Test
    public void splitByAmountAndRoomPricePreserveOrderAndExactTotal() {
        Map<String, Long> rooms = new LinkedHashMap<>();
        rooms.put("master", 65000L);
        rooms.put("medium", 50000L);
        rooms.put("small", 35000L);
        List<Expense.Share> shares = ExpenseSplitter.splitByRoomPrice(150000L, rooms);
        assertShares(shares, 150000L, "master", 65000L, "medium", 50000L, "small", 35000L);
    }

    @Test
    public void splitByAmountRejectsMismatchOrNegativeOrOverflow() {
        Map<String, Long> shortSum = new LinkedHashMap<>();
        shortSum.put("a", 500L);
        shortSum.put("b", 499L);
        assertThrows(IllegalArgumentException.class, () -> ExpenseSplitter.splitByAmount(1000L, shortSum));

        Map<String, Long> overSum = new LinkedHashMap<>();
        overSum.put("a", 600L);
        overSum.put("b", 401L);
        assertThrows(IllegalArgumentException.class, () -> ExpenseSplitter.splitByAmount(1000L, overSum));

        Map<String, Long> negative = new LinkedHashMap<>();
        negative.put("a", -1L);
        negative.put("b", 1001L);
        assertThrows(IllegalArgumentException.class, () -> ExpenseSplitter.splitByAmount(1000L, negative));
    }

    @Test
    public void splitByPercentDistributesRemainderOnlyToPositiveShares() {
        Map<String, Integer> bp = new LinkedHashMap<>();
        bp.put("excluded", 0);
        bp.put("a", 3334);
        bp.put("b", 3333);
        bp.put("c", 3333);
        List<Expense.Share> shares = ExpenseSplitter.splitByPercent(10000L, bp);
        assertShares(shares, 10000L, "excluded", 0L, "a", 3334L, "b", 3333L, "c", 3333L);

        Map<String, Integer> thirds = new LinkedHashMap<>();
        thirds.put("zero", 0);
        thirds.put("p1", 5000);
        thirds.put("p2", 5000);
        List<Expense.Share> oddShares = ExpenseSplitter.splitByPercent(101L, thirds);
        assertShares(oddShares, 101L, "zero", 0L, "p1", 51L, "p2", 50L);
    }

    @Test
    public void splitByPercentRejectsInvalidBasisPoints() {
        Map<String, Integer> under = new LinkedHashMap<>();
        under.put("a", 5000);
        under.put("b", 4999);
        assertThrows(IllegalArgumentException.class, () -> ExpenseSplitter.splitByPercent(1000L, under));

        Map<String, Integer> over = new LinkedHashMap<>();
        over.put("a", 5000);
        over.put("b", 5001);
        assertThrows(IllegalArgumentException.class, () -> ExpenseSplitter.splitByPercent(1000L, over));

        Map<String, Integer> negative = new LinkedHashMap<>();
        negative.put("a", -100);
        negative.put("b", 10100);
        assertThrows(IllegalArgumentException.class, () -> ExpenseSplitter.splitByPercent(1000L, negative));
    }

    @Test
    public void splitByPercentHandlesMaxSafeSenWithoutOverflow() {
        Map<String, Integer> bp = new LinkedHashMap<>();
        bp.put("a", 3334);
        bp.put("b", 3333);
        bp.put("c", 3333);
        List<Expense.Share> shares = ExpenseSplitter.splitByPercent(ExpenseSplitter.MAX_SAFE_SEN, bp);
        long sum = 0;
        for (Expense.Share share : shares) {
            sum += share.shareSen;
        }
        assertEquals(ExpenseSplitter.MAX_SAFE_SEN, sum);
    }

    @Test
    public void rejectsInvalidAmountsAndMembers() {
        assertThrows(IllegalArgumentException.class, () -> ExpenseSplitter.splitEqual(0L, Arrays.asList("a")));
        assertThrows(IllegalArgumentException.class, () -> ExpenseSplitter.splitEqual(-100L, Arrays.asList("a")));
        assertThrows(IllegalArgumentException.class,
                () -> ExpenseSplitter.splitEqual(ExpenseSplitter.MAX_SAFE_SEN + 1L, Arrays.asList("a")));
        assertThrows(IllegalArgumentException.class,
                () -> ExpenseSplitter.splitEqual(100L, Collections.emptyList()));
        assertThrows(IllegalArgumentException.class,
                () -> ExpenseSplitter.splitEqual(100L, Arrays.asList("a", "a")));
        assertThrows(IllegalArgumentException.class,
                () -> ExpenseSplitter.splitEqual(100L, Arrays.asList("a", " ")));
    }

    @Test
    public void returnedShareListsAreUnmodifiable() {
        List<Expense.Share> shares = ExpenseSplitter.splitEqual(100L, Arrays.asList("a", "b"));
        assertThrows(UnsupportedOperationException.class, () -> shares.add(new Expense.Share("c", 0L)));
    }

    private static void assertShares(List<Expense.Share> actual, long expectedTotal, Object... pairs) {
        assertEquals(pairs.length / 2, actual.size());
        long sum = 0;
        for (int i = 0; i < actual.size(); i++) {
            assertEquals(pairs[i * 2], actual.get(i).uid);
            assertEquals(((Number) pairs[i * 2 + 1]).longValue(), actual.get(i).shareSen);
            sum += actual.get(i).shareSen;
        }
        assertEquals(expectedTotal, sum);
    }
}
