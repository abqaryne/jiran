package com.jiran.app.ui.unit;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.Expense;
import com.jiran.app.data.Household;
import com.jiran.app.domain.balance.BalanceCalculator;
import com.jiran.app.domain.balance.ExpenseSplitter;
import com.jiran.app.domain.balance.InviteCodePolicy;
import com.jiran.app.domain.balance.MoneyFormat;
import com.jiran.app.domain.balance.MoveOutPolicy;
import com.jiran.app.domain.balance.Transfer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * MVVM ViewModel for the Unit tab (E7.3, FR5.1).
 * Delegates all money arithmetic to E7.1 ({@link ExpenseSplitter} and {@link BalanceCalculator}).
 */
public final class UnitViewModel extends ViewModel {

    public enum State {
        LOADING,
        NO_HOUSEHOLD,
        READY,
        ERROR,
        AUTH
    }

    public enum SplitMode {
        EQUAL,
        AMOUNT,
        PERCENT
    }

    private final UnitDataSource source;
    private final MutableLiveData<Integer> version = new MutableLiveData<>(0);

    private State state = State.LOADING;
    private Household household;
    private List<Expense> expenses = Collections.emptyList();
    private Map<String, Long> balances = Collections.emptyMap();
    private List<Transfer> transfers = Collections.emptyList();
    private String errorMessage;
    private String statusMessage;
    private boolean saving;

    public UnitViewModel(UnitDataSource source) {
        this.source = source;
    }

    public LiveData<Integer> changes() {
        return version;
    }

    public State state() {
        return state;
    }

    public String currentUid() {
        return source.currentUid();
    }

    public Household household() {
        return household;
    }

    public List<Expense> expenses() {
        return expenses;
    }

    public Map<String, Long> balances() {
        return balances;
    }

    public List<Transfer> transfers() {
        return transfers;
    }

    public String errorMessage() {
        return errorMessage;
    }

    public String consumeStatusMessage() {
        String message = statusMessage;
        statusMessage = null;
        return message;
    }

    public boolean isSaving() {
        return saving;
    }

    public long myBalanceSen() {
        Long value = balances.get(currentUid());
        return value == null ? 0L : value;
    }

    public void load() {
        String uid = source.currentUid();
        if (uid == null || uid.trim().isEmpty()) {
            state = State.AUTH;
            bump();
            return;
        }
        state = State.LOADING;
        errorMessage = null;
        bump();
        source.loadMembership(new UnitDataSource.Callback<String>() {
            @Override
            public void onSuccess(String householdId) {
                if (householdId == null || householdId.trim().isEmpty()) {
                    household = null;
                    expenses = Collections.emptyList();
                    balances = Collections.emptyMap();
                    transfers = Collections.emptyList();
                    state = State.NO_HOUSEHOLD;
                    bump();
                    return;
                }
                fetchHousehold(householdId);
            }

            @Override
            public void onError(Exception error) {
                handleError(error);
            }
        });
    }

    private void fetchHousehold(String householdId) {
        source.loadHousehold(householdId, new UnitDataSource.Callback<Household>() {
            @Override
            public void onSuccess(Household loaded) {
                if (loaded == null || loaded.memberUids == null) {
                    household = null;
                    state = State.NO_HOUSEHOLD;
                    bump();
                    return;
                }
                household = loaded;
                fetchExpenses(householdId);
            }

            @Override
            public void onError(Exception error) {
                handleError(error);
            }
        });
    }

    private void fetchExpenses(String householdId) {
        source.loadExpenses(householdId, new UnitDataSource.Callback<List<Expense>>() {
            @Override
            public void onSuccess(List<Expense> loaded) {
                List<Expense> sorted = new ArrayList<>();
                if (loaded != null) {
                    sorted.addAll(loaded);
                }
                sorted.sort((a, b) -> {
                    long ta = a.date == null ? 0L : a.date.getTime();
                    long tb = b.date == null ? 0L : b.date.getTime();
                    return Long.compare(tb, ta);
                });
                expenses = Collections.unmodifiableList(sorted);
                recompute();
                state = State.READY;
                saving = false;
                bump();
            }

            @Override
            public void onError(Exception error) {
                handleError(error);
            }
        });
    }

    public String redeemInviteCode(String rawCode) {
        String code = InviteCodePolicy.normalize(rawCode);
        if (!InviteCodePolicy.isValidFormat(code)) {
            return "Enter a valid 6-character code (A–Z, 0–9).";
        }
        saving = true;
        errorMessage = null;
        bump();
        source.redeemInviteCode(code, new UnitDataSource.Callback<String>() {
            @Override
            public void onSuccess(String householdId) {
                saving = false;
                statusMessage = "Joined Household.";
                fetchHousehold(householdId);
            }

            @Override
            public void onError(Exception error) {
                saving = false;
                if (error instanceof UnsupportedOperationException) {
                    statusMessage = error.getMessage();
                    bump();
                    return;
                }
                handleError(error);
            }
        });
        return null;
    }

    public void createStandaloneHousehold(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty() || trimmed.length() > 100) {
            errorMessage = "Enter a Unit name (up to 100 characters).";
            bump();
            return;
        }
        saving = true;
        errorMessage = null;
        bump();
        source.createStandalone(trimmed, new UnitDataSource.Callback<String>() {
            @Override
            public void onSuccess(String householdId) {
                saving = false;
                statusMessage = "Household created.";
                fetchHousehold(householdId);
            }

            @Override
            public void onError(Exception error) {
                saving = false;
                handleError(error);
            }
        });
    }

    /**
     * Validates and saves a new expense using E7.1 split rules.
     * Returns {@code null} on success (async save started), or a user-facing validation error message.
     */
    public String addExpense(String description, long amountSen, String paidByUid,
            List<String> participantUids, SplitMode mode,
            Map<String, Long> customAmountsSen, Map<String, Integer> customBasisPoints) {
        if (household == null || household.householdId == null) {
            return "You are not in a Household yet.";
        }
        if ("closed".equals(household.status)) {
            return "This Household is closed and read-only.";
        }
        String cleanDesc = description == null ? "" : description.trim();
        if (cleanDesc.isEmpty() || cleanDesc.length() > 200) {
            return "Enter a short title (1–200 characters).";
        }
        List<Expense.Share> shares;
        try {
            if (mode == SplitMode.AMOUNT) {
                shares = ExpenseSplitter.splitByAmount(amountSen,
                        customAmountsSen == null ? new LinkedHashMap<>() : customAmountsSen);
            } else if (mode == SplitMode.PERCENT) {
                shares = ExpenseSplitter.splitByPercent(amountSen,
                        customBasisPoints == null ? new LinkedHashMap<>() : customBasisPoints);
            } else {
                shares = ExpenseSplitter.splitEqual(amountSen, participantUids);
            }
        } catch (IllegalArgumentException invalid) {
            return invalid.getMessage();
        }
        if (paidByUid == null || paidByUid.trim().isEmpty()) {
            return "Choose who paid.";
        }

        Expense expense = new Expense();
        expense.expenseId = UUID.randomUUID().toString();
        expense.householdId = household.householdId;
        expense.description = cleanDesc;
        expense.amountSen = amountSen;
        expense.paidByUid = paidByUid;
        expense.splitAmong = new ArrayList<>(shares);
        expense.date = new Date();
        expense.settled = false;

        saving = true;
        errorMessage = null;
        bump();
        source.createExpense(expense, new UnitDataSource.Callback<Void>() {
            @Override
            public void onSuccess(Void unused) {
                statusMessage = "Expense added.";
                fetchExpenses(household.householdId);
            }

            @Override
            public void onError(Exception error) {
                saving = false;
                handleError(error);
            }
        });
        return null;
    }

    public void markSettled(Expense target) {
        if (household == null || target == null || target.settled) {
            return;
        }
        Expense updated = copy(target);
        updated.settled = true;
        saving = true;
        bump();
        source.updateExpense(updated, new UnitDataSource.Callback<Void>() {
            @Override
            public void onSuccess(Void unused) {
                statusMessage = "Marked as settled.";
                fetchExpenses(household.householdId);
            }

            @Override
            public void onError(Exception error) {
                saving = false;
                handleError(error);
            }
        });
    }

    public boolean isHost() {
        return household != null && currentUid().equals(household.hostUid);
    }

    public boolean isLastMember() {
        return household != null && household.memberUids != null && household.memberUids.size() == 1;
    }

    /**
     * Requests a move-out for the current user (E7.4, FR5.1).
     * When the last remaining member leaves, closes the Household via E7.2's Rules-checked
     * {@code closeHousehold}. When other members remain, validates the plan (including Host
     * handover and E7.1 balance snapshot) and reports that roster removal / private
     * {@code balanceHistory/{uid}} snapshot wait for the E7.2 Row 2 Worker endpoint.
     *
     * @return validation error message if rejected synchronously, or {@code null} otherwise
     */
    public String requestMoveOut(String chosenHostUid) {
        MoveOutPolicy.MoveOutPlan plan;
        try {
            plan = MoveOutPolicy.planMoveOut(household, currentUid(), chosenHostUid, expenses);
        } catch (IllegalArgumentException invalid) {
            return invalid.getMessage();
        }
        if (plan.action == MoveOutPolicy.Action.CLOSE_HOUSEHOLD) {
            saving = true;
            errorMessage = null;
            bump();
            source.closeHousehold(household.householdId, new UnitDataSource.Callback<Void>() {
                @Override
                public void onSuccess(Void unused) {
                    saving = false;
                    statusMessage = "Household closed. Kept read-only for 6 months.";
                    fetchHousehold(household.householdId);
                }

                @Override
                public void onError(Exception error) {
                    saving = false;
                    handleError(error);
                }
            });
            return null;
        }
        String snapshot = MoneyFormat.ringgit(plan.leaverBalanceSen);
        if (plan.action == MoveOutPolicy.Action.HANDOVER_HOST) {
            statusMessage = "Host hand-over prepared (balance snapshot: " + snapshot
                    + "). Server roster update arrives in E7.2 Row 2.";
        } else if (plan.action == MoveOutPolicy.Action.CLOSE_LISTING_AND_STAY) {
            statusMessage = "No successor picked: Listing closes and Household stays (balance snapshot: "
                    + snapshot + "). Server update arrives in E7.2 Row 2.";
        } else {
            statusMessage = "Move-out prepared (balance snapshot: " + snapshot
                    + "). Server roster update arrives in E7.2 Row 2.";
        }
        bump();
        return null;
    }

    public void deleteExpense(Expense target) {
        if (household == null || target == null || target.expenseId == null) {
            return;
        }
        saving = true;
        bump();
        source.deleteExpense(target.expenseId, new UnitDataSource.Callback<Void>() {
            @Override
            public void onSuccess(Void unused) {
                statusMessage = "Expense deleted.";
                fetchExpenses(household.householdId);
            }

            @Override
            public void onError(Exception error) {
                saving = false;
                handleError(error);
            }
        });
    }

    private void recompute() {
        if (household == null || household.memberUids == null) {
            balances = Collections.emptyMap();
            transfers = Collections.emptyList();
            return;
        }
        balances = BalanceCalculator.computeBalances(household, expenses);
        transfers = BalanceCalculator.computeSettleUp(balances);
    }

    private void handleError(Exception error) {
        if (error instanceof SecurityException) {
            state = State.AUTH;
        } else {
            state = State.ERROR;
            errorMessage = "Could not load your Household right now. Check your connection and try again.";
        }
        bump();
    }

    private static Expense copy(Expense original) {
        Expense copy = new Expense();
        copy.expenseId = original.expenseId;
        copy.householdId = original.householdId;
        copy.description = original.description;
        copy.amountSen = original.amountSen;
        copy.paidByUid = original.paidByUid;
        copy.splitAmong = original.splitAmong == null ? null : new ArrayList<>(original.splitAmong);
        copy.date = original.date;
        copy.settled = original.settled;
        copy.createdAt = original.createdAt;
        return copy;
    }

    private void bump() {
        Integer current = version.getValue();
        version.setValue(current == null ? 1 : current + 1);
    }
}
