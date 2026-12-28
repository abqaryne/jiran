package com.jiran.app.data;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentSnapshot;
import java.util.List;

/** E7.2 persistence only; Group conversion, code redemption and UI belong to later stories. */
public interface HouseholdRepository {
    Task<String> createStandalone(String name, String areaId);
    /** Any member of an active Household may choose its area (Security Rules). */
    Task<Void> setArea(String householdId, String areaId);
    Task<Household> load(String householdId);
    Task<Void> close(String householdId);
    Task<List<Expense>> expenses(String householdId);
    Task<List<Chore>> chores(String householdId);
    Task<Void> createExpense(Expense expense);
    Task<Void> updateExpense(Expense expense);
    Task<Void> deleteExpense(String expenseId);
    Task<Void> createChore(Chore chore);
    Task<Void> updateChore(Chore chore);
    Task<Void> deleteChore(String choreId);
    Task<DocumentSnapshot> ownBalanceHistory(String householdId);
}
