package com.jiran.app.ui.unit;

import com.jiran.app.data.AreaOption;
import com.jiran.app.data.Expense;
import com.jiran.app.data.Household;
import com.jiran.app.data.RoomAllocation;
import java.util.Collections;
import java.util.List;

/** Thin async abstraction for the Unit tab so {@link UnitViewModel} is unit-testable without Firebase. */
public interface UnitDataSource {

    interface Callback<T> {
        void onSuccess(T result);
        void onError(Exception error);
    }

    String currentUid();

    /** Returns the active householdId for the signed-in user, or {@code null} if not in a Household. */
    void loadMembership(Callback<String> callback);

    void loadHousehold(String householdId, Callback<Household> callback);

    void loadExpenses(String householdId, Callback<List<Expense>> callback);

    void createStandalone(String name, Callback<String> callback);

    void createExpense(Expense expense, Callback<Void> callback);

    void updateExpense(Expense expense, Callback<Void> callback);

    /** Rent share, chore and rule for the first view of the tab. Never null. */
    default UnitExtras extras() { return UnitExtras.NONE; }

    void deleteExpense(String expenseId, Callback<Void> callback);

    void closeHousehold(String householdId, Callback<Void> callback);

    /** The areas a Household without a Listing can choose from. */
    default void loadAreas(Callback<List<AreaOption>> callback) {
        callback.onSuccess(Collections.emptyList());
    }

    default void setArea(String householdId, String areaId, Callback<Void> callback) {
        callback.onError(new UnsupportedOperationException("Choosing an area is not available yet."));
    }

    void redeemInviteCode(String inviteCode, Callback<String> callback);

    default void leaveHousehold(String householdId, String chosenHostUid, Callback<Void> callback) {
        callback.onError(new UnsupportedOperationException("Moving out with other housemates is not available yet."));
    }

    default void renewInviteCode(String householdId, Callback<String> callback) {
        callback.onError(new UnsupportedOperationException("Renewing invite codes is not available yet."));
    }

    default void loadListingRooms(String listingId, Callback<List<RoomAllocation>> callback) {
        callback.onSuccess(Collections.emptyList());
    }

    /** Checks for a confirmed move-in Room without a Household yet and ensures its Household exists. */
    default void recoverConfirmedMoveIn(Callback<String> callback) {
        callback.onSuccess(null);
    }
}
