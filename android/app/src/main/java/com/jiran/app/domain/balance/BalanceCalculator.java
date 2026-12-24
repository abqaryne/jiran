package com.jiran.app.domain.balance;

import com.jiran.app.data.Expense;
import com.jiran.app.data.Household;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure Java balance calculation and minimal-transfer settle-up for shared Household expenses.
 *
 * <p>All money is signed/unsigned integer sen. Sign convention matches
 * {@code households/{householdId}/balanceHistory/{uid}} in {@code docs/engineering/schema.md}:
 * positive means owed to the member, negative means the member owes money.
 *
 * <p>Core logic (E7.1, FR5.1): needs human review (Dafi).
 */
public final class BalanceCalculator {
    /**
     * Exact subset-partitioning limit for minimum transfers.
     * Households have at most 8 active members, so up to 12 non-zero balances run instantaneously.
     */
    private static final int EXACT_SOLVE_LIMIT = 12;

    private BalanceCalculator() { }

    /**
     * Computes net balances for all members of {@code household} plus any UID referenced in an
     * unsettled expense (for example a departed member with an unsettled balance).
     * Settled expenses are ignored. The sum of all returned balances is always zero.
     */
    public static Map<String, Long> computeBalances(Household household, List<Expense> expenses) {
        if (household == null || household.memberUids == null) {
            throw new IllegalArgumentException("Household and memberUids are required");
        }
        return computeBalances(household.memberUids, expenses);
    }

    /**
     * Computes net balances initialized in {@code memberUidsInOrder}.
     * Settled expenses are ignored. Any UID referenced by an unsettled expense is included so
     * money is never lost and the sum of all returned balances is always zero.
     */
    public static Map<String, Long> computeBalances(List<String> memberUidsInOrder, List<Expense> expenses) {
        if (memberUidsInOrder == null) {
            throw new IllegalArgumentException("memberUidsInOrder is required");
        }
        Set<String> seen = new HashSet<>();
        Map<String, Long> balances = new LinkedHashMap<>();
        for (String uid : memberUidsInOrder) {
            ExpenseSplitter.requireUniqueUid(uid, seen);
            balances.put(uid, 0L);
        }
        if (expenses == null) {
            return Collections.unmodifiableMap(balances);
        }

        for (Expense expense : expenses) {
            if (expense == null) {
                throw new IllegalArgumentException("Expense entry must not be null");
            }
            if (expense.settled) {
                continue;
            }
            validateExpense(expense);
            addBalance(balances, expense.paidByUid, expense.amountSen);
            for (Expense.Share share : expense.splitAmong) {
                addBalance(balances, share.uid, -share.shareSen);
            }
        }
        return Collections.unmodifiableMap(balances);
    }

    /**
     * Computes a settlement plan for {@code household} and {@code expenses} with the minimum
     * number of transfers.
     */
    public static List<Transfer> computeSettleUp(Household household, List<Expense> expenses) {
        return computeSettleUp(computeBalances(household, expenses));
    }

    /**
     * Computes settlement transfers that bring every balance to zero.
     * For up to {@value #EXACT_SOLVE_LIMIT} non-zero balances, partitions balances into the
     * maximum number of disjoint zero-sum subsets, producing the strictly minimum transfer count
     * ({@code m - k}, where {@code m} is non-zero members and {@code k} is subset count).
     */
    public static List<Transfer> computeSettleUp(Map<String, Long> balances) {
        if (balances == null) {
            throw new IllegalArgumentException("Balances map is required");
        }
        BigInteger total = BigInteger.ZERO;
        List<String> uids = new ArrayList<>();
        List<Long> amounts = new ArrayList<>();
        for (Map.Entry<String, Long> entry : balances.entrySet()) {
            String uid = entry.getKey();
            Long amount = entry.getValue();
            if (uid == null || uid.trim().isEmpty()) {
                throw new IllegalArgumentException("Member UID must be non-blank");
            }
            if (amount == null) {
                throw new IllegalArgumentException("Balance for " + uid + " must not be null");
            }
            if (amount == Long.MIN_VALUE) {
                throw new IllegalArgumentException("Balance for " + uid + " exceeds supported range");
            }
            total = total.add(BigInteger.valueOf(amount));
            if (amount != 0L) {
                uids.add(uid);
                amounts.add(amount);
            }
        }
        if (total.signum() != 0) {
            throw new IllegalArgumentException("Balances must sum to zero, got " + total + " sen");
        }
        if (amounts.isEmpty()) {
            return Collections.emptyList();
        }
        if (amounts.size() > EXACT_SOLVE_LIMIT) {
            return greedySettle(uids, amounts);
        }
        return exactSettle(uids, amounts);
    }

    private static List<Transfer> exactSettle(List<String> uids, List<Long> amounts) {
        int n = amounts.size();
        int fullMask = (1 << n) - 1;
        BigInteger[] subsetSum = new BigInteger[1 << n];
        subsetSum[0] = BigInteger.ZERO;
        for (int mask = 1; mask <= fullMask; mask++) {
            int lsb = mask & -mask;
            int idx = Integer.numberOfTrailingZeros(lsb);
            subsetSum[mask] = subsetSum[mask ^ lsb].add(BigInteger.valueOf(amounts.get(idx)));
        }

        // dp[mask] = maximum number of disjoint zero-sum subsets partitioning mask.
        int[] dp = new int[1 << n];
        int[] split = new int[1 << n];
        Arrays.fill(dp, -1);
        dp[0] = 0;

        for (int mask = 1; mask <= fullMask; mask++) {
            if (subsetSum[mask].signum() != 0) {
                continue;
            }
            int bestCount = 1;
            int bestSub = mask;
            // Enumerate proper non-empty subsets of mask that also sum to zero.
            int anchor = mask & -mask;
            for (int sub = (mask - 1) & mask; sub > 0; sub = (sub - 1) & mask) {
                if ((sub & anchor) == 0 || subsetSum[sub].signum() != 0) {
                    continue;
                }
                int rest = mask ^ sub;
                if (dp[sub] > 0 && dp[rest] > 0 && dp[sub] + dp[rest] > bestCount) {
                    bestCount = dp[sub] + dp[rest];
                    bestSub = sub;
                }
            }
            dp[mask] = bestCount;
            split[mask] = bestSub;
        }

        List<Transfer> transfers = new ArrayList<>();
        collectTransfers(fullMask, split, uids, amounts, transfers);
        return Collections.unmodifiableList(transfers);
    }

    private static void collectTransfers(int mask, int[] split, List<String> uids,
            List<Long> amounts, List<Transfer> out) {
        if (mask == 0) {
            return;
        }
        int chosen = split[mask];
        if (chosen == mask) {
            List<String> groupUids = new ArrayList<>();
            List<Long> groupAmounts = new ArrayList<>();
            for (int i = 0; i < uids.size(); i++) {
                if ((mask & (1 << i)) != 0) {
                    groupUids.add(uids.get(i));
                    groupAmounts.add(amounts.get(i));
                }
            }
            out.addAll(greedySettle(groupUids, groupAmounts));
        } else {
            collectTransfers(chosen, split, uids, amounts, out);
            collectTransfers(mask ^ chosen, split, uids, amounts, out);
        }
    }

    /**
     * Within a minimal zero-sum subset of size s, any valid matching produces exactly s - 1
     * transfers. Matching largest debtor to largest creditor keeps the fallback strong for large n.
     */
    private static List<Transfer> greedySettle(List<String> uids, List<Long> amounts) {
        List<String> debtorUids = new ArrayList<>();
        List<Long> debtorAmounts = new ArrayList<>();
        List<String> creditorUids = new ArrayList<>();
        List<Long> creditorAmounts = new ArrayList<>();

        for (int i = 0; i < uids.size(); i++) {
            long value = amounts.get(i);
            if (value < 0) {
                debtorUids.add(uids.get(i));
                debtorAmounts.add(-value);
            } else if (value > 0) {
                creditorUids.add(uids.get(i));
                creditorAmounts.add(value);
            }
        }

        List<Transfer> transfers = new ArrayList<>();
        while (!debtorUids.isEmpty() && !creditorUids.isEmpty()) {
            int d = indexOfMax(debtorAmounts);
            int c = indexOfMax(creditorAmounts);
            long owed = debtorAmounts.get(d);
            long receivable = creditorAmounts.get(c);
            long payment = Math.min(owed, receivable);
            transfers.add(new Transfer(debtorUids.get(d), creditorUids.get(c), payment));

            if (owed == payment) {
                debtorUids.remove(d);
                debtorAmounts.remove(d);
            } else {
                debtorAmounts.set(d, owed - payment);
            }
            if (receivable == payment) {
                creditorUids.remove(c);
                creditorAmounts.remove(c);
            } else {
                creditorAmounts.set(c, receivable - payment);
            }
        }
        return Collections.unmodifiableList(transfers);
    }

    private static int indexOfMax(List<Long> values) {
        int best = 0;
        for (int i = 1; i < values.size(); i++) {
            if (values.get(i) > values.get(best)) {
                best = i;
            }
        }
        return best;
    }

    private static void validateExpense(Expense expense) {
        ExpenseSplitter.requireAmount(expense.amountSen);
        if (expense.paidByUid == null || expense.paidByUid.trim().isEmpty()) {
            throw new IllegalArgumentException("paidByUid must be non-blank");
        }
        if (expense.splitAmong == null || expense.splitAmong.isEmpty()) {
            throw new IllegalArgumentException("splitAmong must not be empty");
        }
        Set<String> seen = new HashSet<>();
        long remaining = expense.amountSen;
        for (Expense.Share share : expense.splitAmong) {
            if (share == null) {
                throw new IllegalArgumentException("Expense share must not be null");
            }
            ExpenseSplitter.requireUniqueUid(share.uid, seen);
            if (share.shareSen < 0 || share.shareSen > remaining) {
                throw new IllegalArgumentException("Invalid shareSen for " + share.uid);
            }
            remaining -= share.shareSen;
        }
        if (remaining != 0) {
            throw new IllegalArgumentException("Expense shares must sum exactly to amountSen");
        }
    }

    private static void addBalance(Map<String, Long> balances, String uid, long delta) {
        long current = balances.containsKey(uid) ? balances.get(uid) : 0L;
        balances.put(uid, Math.addExact(current, delta));
    }
}
