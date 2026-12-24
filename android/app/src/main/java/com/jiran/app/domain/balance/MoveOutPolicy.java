package com.jiran.app.domain.balance;

import com.jiran.app.data.Expense;
import com.jiran.app.data.Household;
import java.util.List;
import java.util.Map;

/**
 * Pure Java rules for moving out of a Household (E7.4, FR5.1).
 *
 * <p>Validates Host hand-over, last-member Household closure, departure balance snapshots
 * (reusing {@link BalanceCalculator} from E7.1), and vacant Room price updates without exceeding
 * Unit rent or changing other members' Room prices without their acceptance.
 *
 * <p>Core logic (E7.4, FR5.1): needs human review (Dafi).
 */
public final class MoveOutPolicy {

    /** Resulting transition when a member moves out of an active Household. */
    public enum Action {
        /** A non-Host member leaves while at least one member remains. */
        MEMBER_LEAVES,
        /** The Host leaves and hands the Host role to another active member. */
        HANDOVER_HOST,
        /** The Host leaves and nobody accepts the Host role; the Listing closes and Household stays. */
        CLOSE_LISTING_AND_STAY,
        /** The last remaining member leaves; the Household becomes closed (read-only for 6 months). */
        CLOSE_HOUSEHOLD
    }

    /** Immutable result of planning a member's departure. */
    public static final class MoveOutPlan {
        public final Action action;
        public final String leavingUid;
        public final String nextHostUid;
        /** Deterministic E7.1 net balance snapshot at departure (positive = owed to leaver). */
        public final long leaverBalanceSen;
        public final boolean hasUnsettledBalance;

        public MoveOutPlan(Action action, String leavingUid, String nextHostUid, long leaverBalanceSen) {
            this.action = action;
            this.leavingUid = leavingUid;
            this.nextHostUid = nextHostUid;
            this.leaverBalanceSen = leaverBalanceSen;
            this.hasUnsettledBalance = leaverBalanceSen != 0L;
        }
    }

    private MoveOutPolicy() { }

    /**
     * Plans a member's move-out from an active {@code household}.
     *
     * @param household      active Household with 1..8 members
     * @param leavingUid     UID of the member moving out
     * @param chosenHostUid  successor Host UID when the Host leaves, or {@code null}/blank if nobody accepts
     * @param expenses       Household expenses used to capture the leaver's E7.1 balance snapshot
     */
    public static MoveOutPlan planMoveOut(Household household, String leavingUid,
            String chosenHostUid, List<Expense> expenses) {
        if (household == null || household.memberUids == null || household.memberUids.isEmpty()) {
            throw new IllegalArgumentException("Active Household with members is required");
        }
        if ("closed".equals(household.status)) {
            throw new IllegalArgumentException("Household is already closed");
        }
        if (isBlank(leavingUid) || !household.memberUids.contains(leavingUid)) {
            throw new IllegalArgumentException("Leaving user is not a member of this Household");
        }

        Map<String, Long> balances = BalanceCalculator.computeBalances(household, expenses);
        Long rawBalance = balances.get(leavingUid);
        long leaverBalance = rawBalance == null ? 0L : rawBalance;

        if (household.memberUids.size() == 1) {
            if (!isBlank(chosenHostUid)) {
                throw new IllegalArgumentException("Cannot hand over Host role when leaving as the last member");
            }
            return new MoveOutPlan(Action.CLOSE_HOUSEHOLD, leavingUid, null, leaverBalance);
        }

        boolean isHost = leavingUid.equals(household.hostUid);
        if (!isHost) {
            if (!isBlank(chosenHostUid)) {
                throw new IllegalArgumentException("Only the current Host can hand over the Host role");
            }
            return new MoveOutPlan(Action.MEMBER_LEAVES, leavingUid, household.hostUid, leaverBalance);
        }

        if (isBlank(chosenHostUid)) {
            return new MoveOutPlan(Action.CLOSE_LISTING_AND_STAY, leavingUid, null, leaverBalance);
        }
        if (chosenHostUid.equals(leavingUid)) {
            throw new IllegalArgumentException("Next Host must be a different member");
        }
        if (!household.memberUids.contains(chosenHostUid)) {
            throw new IllegalArgumentException("Next Host must be a current member of this Household");
        }
        return new MoveOutPlan(Action.HANDOVER_HOST, leavingUid, chosenHostUid, leaverBalance);
    }

    /**
     * Validates room prices after a member moves out.
     *
     * <p>The vacated room defaults to its previous price. The Host may change that price as long
     * as the sum of all room prices (vacant and occupied) does not exceed {@code totalRentSen}.
     * Other members' room prices may change only when every affected member has accepted.
     *
     * @param totalRentSen              Unit rent in integer sen
     * @param currentPricesByRoomId     current room prices keyed by roomId
     * @param vacantRoomId              room being vacated
     * @param proposedPricesByRoomId    proposed prices after move-out (must contain the same rooms)
     * @param acceptedMemberRoomIds     room IDs whose occupying members accepted a price change
     */
    public static void validateRoomPriceUpdate(long totalRentSen,
            Map<String, Long> currentPricesByRoomId,
            String vacantRoomId,
            Map<String, Long> proposedPricesByRoomId,
            List<String> acceptedMemberRoomIds) {
        if (totalRentSen < 0L) {
            throw new IllegalArgumentException("Unit rent must be non-negative");
        }
        if (currentPricesByRoomId == null || proposedPricesByRoomId == null
                || isBlank(vacantRoomId) || !currentPricesByRoomId.containsKey(vacantRoomId)) {
            throw new IllegalArgumentException("Valid current prices, proposed prices and vacantRoomId are required");
        }
        if (!currentPricesByRoomId.keySet().equals(proposedPricesByRoomId.keySet())) {
            throw new IllegalArgumentException("Proposed prices must include the exact same rooms");
        }

        long remaining = totalRentSen;
        for (Map.Entry<String, Long> entry : proposedPricesByRoomId.entrySet()) {
            String roomId = entry.getKey();
            Long proposed = entry.getValue();
            Long current = currentPricesByRoomId.get(roomId);
            if (proposed == null || proposed < 0L) {
                throw new IllegalArgumentException("Room price must be non-negative sen");
            }
            if (current == null) {
                throw new IllegalArgumentException("Missing current price for room " + roomId);
            }
            if (!roomId.equals(vacantRoomId) && !proposed.equals(current)) {
                boolean accepted = acceptedMemberRoomIds != null && acceptedMemberRoomIds.contains(roomId);
                if (!accepted) {
                    throw new IllegalArgumentException(
                            "Other members' room prices can change only if each affected member accepts");
                }
            }
            if (proposed > remaining) {
                throw new IllegalArgumentException("Sum of all room prices cannot exceed the Unit rent");
            }
            remaining -= proposed;
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
