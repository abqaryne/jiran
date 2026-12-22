package com.jiran.app.domain.balance;

import com.jiran.app.data.Expense;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Splits an expense amount in integer sen into {@link Expense.Share} entries
 * whose {@code shareSen} values always sum exactly to {@code amountSen}.
 *
 * <p>Core logic (E7.1, FR5.1): needs human review (Dafi).
 */
public final class ExpenseSplitter {
    /** Maximum safe integer supported by Firestore/JavaScript JSON (2^53 - 1). */
    public static final long MAX_SAFE_SEN = 9007199254740991L;
    /** 100.00% expressed in integer basis points (ADR-0003). */
    public static final int TOTAL_BASIS_POINTS = 10000;

    private ExpenseSplitter() { }

    /**
     * Splits {@code amountSen} equally among {@code memberUidsInJoinOrder}.
     * Remainder sen (less than member count) go one each to the earliest members in join order.
     * Example: RM 100.00 (10000 sen) for 3 members -> 3334, 3333, 3333 sen.
     */
    public static List<Expense.Share> splitEqual(long amountSen, List<String> memberUidsInJoinOrder) {
        requireAmount(amountSen);
        if (memberUidsInJoinOrder == null || memberUidsInJoinOrder.isEmpty()) {
            throw new IllegalArgumentException("At least one member is required to split an expense");
        }
        Set<String> seen = new HashSet<>();
        for (String uid : memberUidsInJoinOrder) {
            requireUniqueUid(uid, seen);
        }
        int count = memberUidsInJoinOrder.size();
        long base = amountSen / count;
        long remainder = amountSen % count;
        List<Expense.Share> shares = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            long shareSen = base + (i < remainder ? 1L : 0L);
            shares.add(new Expense.Share(memberUidsInJoinOrder.get(i), shareSen));
        }
        return Collections.unmodifiableList(shares);
    }

    /**
     * Splits {@code amountSen} using explicit non-negative sen amounts per member.
     * Input order is preserved; the sum must equal {@code amountSen} exactly.
     */
    public static List<Expense.Share> splitByAmount(long amountSen, Map<String, Long> amountsByUid) {
        requireAmount(amountSen);
        if (amountsByUid == null || amountsByUid.isEmpty()) {
            throw new IllegalArgumentException("At least one member share is required");
        }
        Set<String> seen = new HashSet<>();
        long remaining = amountSen;
        List<Expense.Share> shares = new ArrayList<>(amountsByUid.size());
        for (Map.Entry<String, Long> entry : amountsByUid.entrySet()) {
            String uid = entry.getKey();
            Long share = entry.getValue();
            requireUniqueUid(uid, seen);
            if (share == null || share < 0) {
                throw new IllegalArgumentException("Share amount must be non-negative sen");
            }
            if (share > remaining) {
                throw new IllegalArgumentException("Share amounts exceed expense total");
            }
            remaining -= share;
            shares.add(new Expense.Share(uid, share));
        }
        if (remaining != 0) {
            throw new IllegalArgumentException("Share amounts must sum exactly to amountSen");
        }
        return Collections.unmodifiableList(shares);
    }

    /**
     * Splits rent by each member's Room price in integer sen.
     * The sum of Room prices must equal {@code rentSen} exactly.
     */
    public static List<Expense.Share> splitByRoomPrice(long rentSen, Map<String, Long> roomPricesByUid) {
        return splitByAmount(rentSen, roomPricesByUid);
    }

    /**
     * Splits {@code amountSen} by integer basis points summing to {@value #TOTAL_BASIS_POINTS} (100%).
     * Uses exact integer floor division; leftover sen go one each to members with a positive share
     * in input order, earliest first. Zero-basis-point members receive 0 sen and no remainder.
     */
    public static List<Expense.Share> splitByPercent(long amountSen, Map<String, Integer> basisPointsByUid) {
        requireAmount(amountSen);
        if (basisPointsByUid == null || basisPointsByUid.isEmpty()) {
            throw new IllegalArgumentException("At least one member percentage is required");
        }
        Set<String> seen = new HashSet<>();
        int totalBp = 0;
        Map<String, Integer> validated = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : basisPointsByUid.entrySet()) {
            String uid = entry.getKey();
            Integer bp = entry.getValue();
            requireUniqueUid(uid, seen);
            if (bp == null || bp < 0 || bp > TOTAL_BASIS_POINTS) {
                throw new IllegalArgumentException("Basis points must be between 0 and 10000");
            }
            if (totalBp > TOTAL_BASIS_POINTS - bp) {
                throw new IllegalArgumentException("Basis points must sum exactly to 10000");
            }
            totalBp += bp;
            validated.put(uid, bp);
        }
        if (totalBp != TOTAL_BASIS_POINTS) {
            throw new IllegalArgumentException("Basis points must sum exactly to 10000");
        }

        BigInteger amount = BigInteger.valueOf(amountSen);
        BigInteger divisor = BigInteger.valueOf(TOTAL_BASIS_POINTS);
        List<String> uids = new ArrayList<>(validated.size());
        long[] baseShares = new long[validated.size()];
        long allocated = 0;
        int index = 0;
        for (Map.Entry<String, Integer> entry : validated.entrySet()) {
            long share = amount.multiply(BigInteger.valueOf(entry.getValue())).divide(divisor).longValueExact();
            uids.add(entry.getKey());
            baseShares[index] = share;
            allocated += share;
            index++;
        }

        long leftover = amountSen - allocated;
        for (int i = 0; i < baseShares.length && leftover > 0; i++) {
            if (validated.get(uids.get(i)) > 0) {
                baseShares[i] += 1L;
                leftover--;
            }
        }

        List<Expense.Share> shares = new ArrayList<>(baseShares.length);
        for (int i = 0; i < baseShares.length; i++) {
            shares.add(new Expense.Share(uids.get(i), baseShares[i]));
        }
        return Collections.unmodifiableList(shares);
    }

    static void requireAmount(long amountSen) {
        if (amountSen <= 0 || amountSen > MAX_SAFE_SEN) {
            throw new IllegalArgumentException("amountSen must be between 1 and " + MAX_SAFE_SEN);
        }
    }

    static void requireUniqueUid(String uid, Set<String> seen) {
        if (uid == null || uid.trim().isEmpty()) {
            throw new IllegalArgumentException("Member UID must be non-blank");
        }
        if (!seen.add(uid)) {
            throw new IllegalArgumentException("Duplicate member UID: " + uid);
        }
    }
}
