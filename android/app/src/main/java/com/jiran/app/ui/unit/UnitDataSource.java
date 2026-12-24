package com.jiran.app.ui.unit;

import com.jiran.app.data.Expense;
import com.jiran.app.data.Household;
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

    void redeemInviteCode(String inviteCode, Callback<String> callback);
}
