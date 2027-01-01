package com.jiran.app.ui.gallery;

import com.jiran.app.data.AreaOption;
import com.jiran.app.data.Expense;
import com.jiran.app.data.Household;
import com.jiran.app.domain.balance.ExpenseSplitter;
import com.jiran.app.ui.unit.SampleHousehold;
import com.jiran.app.ui.unit.UnitDataSource;
import com.jiran.app.ui.unit.UnitExtras;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;

/**
 * The Unit tab of the sample app. There is no Household until the student confirms the move-in or creates one, as in
 * the real app. Amounts are fictional.
 */
final class SampleUnitDataSource implements UnitDataSource {
    static final SampleUnitDataSource INSTANCE = new SampleUnitDataSource();
    private static final String ME = SampleChatRepository.ME;
    private static final long DAY = 24L * 60 * 60 * 1000;
    private Household household;
    private final List<Expense> expenses = new ArrayList<>();
    private boolean movedIn;

    private SampleUnitDataSource() { }

    void reset() {
        household = null;
        movedIn = false;
        expenses.clear();
        SampleHousehold.INSTANCE.reset();
    }

    /** After Confirm move-in: a Unit of three with Room prices, two shared expenses, chores and house rules. */
    void moveIn(String name) {
        household = household(name, Arrays.asList(ME, "occupant_master", "occupant_medium"));
        household.areaId = "pantai_dalam";
        movedIn = true;
        household.inviteCode = "K7M2QX";
        household.roomPrices = new HashMap<>();
        household.roomPrices.put("occupant_master", 65000L);
        household.roomPrices.put("occupant_medium", 40000L);
        household.roomPrices.put(ME, 45000L);
        SampleHousehold.INSTANCE.moveIn(household, ME);
        expenses.clear();
        expenses.add(expense("sample-wifi", "Wifi", 9000, "occupant_master", 2));
        expenses.add(expense("sample-groceries", "Groceries", 6000, ME, 1));
    }

    private static Household household(String name, List<String> members) {
        Household created = new Household();
        created.householdId = "sample-household";
        created.name = name;
        created.memberUids = members;
        created.status = "active";
        created.createdAt = new Date();
        return created;
    }

    private Expense expense(String id, String title, long amountSen, String payer, int daysAgo) {
        Expense expense = new Expense();
        expense.expenseId = id;
        expense.householdId = household.householdId;
        expense.description = title;
        expense.amountSen = amountSen;
        expense.paidByUid = payer;
        expense.splitAmong = new ArrayList<>(ExpenseSplitter.splitEqual(amountSen, household.memberUids));
        expense.date = new Date(System.currentTimeMillis() - daysAgo * DAY);
        return expense;
    }

    /** Only after the move-in: a Household made in the app has no Room price, chore or rule yet. */
    @Override public UnitExtras extras() {
        return household == null || !movedIn ? UnitExtras.NONE
                : SampleHousehold.INSTANCE.extras(45000, "Small room");
    }

    @Override public String currentUid() { return ME; }

    @Override public void loadMembership(Callback<String> callback) {
        callback.onSuccess(household == null ? null : household.householdId);
    }

    @Override public void loadHousehold(String householdId, Callback<Household> callback) {
        callback.onSuccess(household);
    }

    @Override public void loadExpenses(String householdId, Callback<List<Expense>> callback) {
        callback.onSuccess(new ArrayList<>(expenses));
    }

    @Override public void createStandalone(String name, Callback<String> callback) {
        household = household(name, new ArrayList<>(Arrays.asList(ME)));
        movedIn = false;
        expenses.clear();
        SampleHousehold.INSTANCE.start(household, ME);
        callback.onSuccess(household.householdId);
    }

    /** Areas of the public seed list. */
    @Override public void loadAreas(Callback<List<AreaOption>> callback) {
        callback.onSuccess(Arrays.asList(
                new AreaOption("bangsar_south", "Bangsar South", 3.10628, 101.66761),
                new AreaOption("kerinchi", "Kerinchi", 3.11297, 101.66673),
                new AreaOption("pantai_dalam", "Pantai Dalam", 3.1016, 101.6689),
                new AreaOption("section_17_pj", "Section 17, PJ", 3.12522, 101.63524)));
    }

    @Override public void setArea(String householdId, String areaId, Callback<Void> callback) {
        household.areaId = areaId;
        callback.onSuccess(null);
    }

    @Override public void createExpense(Expense expense, Callback<Void> callback) {
        expenses.add(expense);
        callback.onSuccess(null);
    }

    @Override public void updateExpense(Expense expense, Callback<Void> callback) {
        expenses.replaceAll(old -> old.expenseId.equals(expense.expenseId) ? expense : old);
        callback.onSuccess(null);
    }

    @Override public void deleteExpense(String expenseId, Callback<Void> callback) {
        expenses.removeIf(old -> old.expenseId.equals(expenseId));
        callback.onSuccess(null);
    }

    @Override public void closeHousehold(String householdId, Callback<Void> callback) {
        household.status = "closed";
        callback.onSuccess(null);
    }

    /** Any code of the right shape opens the same fictional Household. */
    @Override public void redeemInviteCode(String inviteCode, Callback<String> callback) {
        moveIn("Residensi Melur");
        callback.onSuccess(household.householdId);
    }
}
