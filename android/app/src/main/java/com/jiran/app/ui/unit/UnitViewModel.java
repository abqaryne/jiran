package com.jiran.app.ui.unit;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.AreaOption;
import com.jiran.app.data.Expense;
import com.jiran.app.data.Household;
import com.jiran.app.data.RoomAllocation;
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
        PERCENT,
        ROOM_PRICE
    }

    /** The list of areas for {@link #setArea}, loaded only when Household settings needs it. */
    public enum AreasState {
        NOT_LOADED,
        LOADING,
        READY,
        FAILED
    }

    private final UnitDataSource source;
    private final MutableLiveData<Integer> version = new MutableLiveData<>(0);

    private State state = State.LOADING;
    private Household household;
    private List<RoomAllocation> listingRooms = Collections.emptyList();
    private List<Expense> expenses = Collections.emptyList();
    private Map<String, Long> balances = Collections.emptyMap();
    private List<Transfer> transfers = Collections.emptyList();
    private String errorMessage;
    private String statusMessage;
    private boolean saving;
    private AreasState areasState = AreasState.NOT_LOADED;
    private List<AreaOption> areas = Collections.emptyList();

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

    /** Returns account members plus any non-account occupants ({@code occupant_<room>}) in this Unit. */
    public List<String> expenseParticipants() {
        List<String> participants = new ArrayList<>();
        if (household != null && household.memberUids != null) {
            participants.addAll(household.memberUids);
        }
        Map<String, String> occupantUidsByRoomId = anonymousOccupantUidsByRoomId();
        for (String uid : occupantUidsByRoomId.values()) {
            if (!participants.contains(uid)) {
                participants.add(uid);
            }
        }
        return Collections.unmodifiableList(participants);
    }

    /** Maps participant UIDs (account holders and non-account occupants) to their Room price in sen. */
    public Map<String, Long> roomPricesByUid() {
        Map<String, Long> prices = new LinkedHashMap<>();
        if (household != null && household.roomPrices != null && household.memberUids != null) {
            for (String uid : household.memberUids) {
                Long agreed = household.roomPrices.get(uid);
                if (agreed != null && agreed > 0) {
                    prices.put(uid, agreed);
                }
            }
        }
        Map<String, String> occupantUidsByRoomId = anonymousOccupantUidsByRoomId();
        for (RoomAllocation room : listingRooms) {
            if (!room.occupied || room.priceSen <= 0) {
                continue;
            }
            if (room.occupiedByUid != null && !room.occupiedByUid.trim().isEmpty()) {
                if (household != null && household.memberUids != null
                        && household.memberUids.contains(room.occupiedByUid)) {
                    prices.put(room.occupiedByUid, room.priceSen);
                }
            } else {
                prices.put(occupantUidsByRoomId.get(room.id), room.priceSen);
            }
        }
        return Collections.unmodifiableMap(prices);
    }

    /** Maps each non-account occupant's expense ID to its backing occupied Room. */
    public Map<String, String> roomIdsByUid() {
        Map<String, String> roomIds = new LinkedHashMap<>();
        Map<String, String> occupantUidsByRoomId = anonymousOccupantUidsByRoomId();
        for (Map.Entry<String, String> occupant : occupantUidsByRoomId.entrySet()) {
            roomIds.put(occupant.getValue(), occupant.getKey());
        }
        return Collections.unmodifiableMap(roomIds);
    }

    private Map<String, String> anonymousOccupantUidsByRoomId() {
        Map<String, String> uidsByRoomId = new LinkedHashMap<>();
        for (RoomAllocation room : anonymousRooms()) {
            uidsByRoomId.put(room.id, occupantUid(room));
        }
        return uidsByRoomId;
    }

    public Map<String, String> anonymousOccupantLabelsByUid() {
        Map<String, Integer> seenTypes = new LinkedHashMap<>();
        Map<String, String> labels = new LinkedHashMap<>();
        for (RoomAllocation room : anonymousRooms()) {
            String type = normalizedRoomType(room);
            int count = seenTypes.getOrDefault(type, 0) + 1;
            seenTypes.put(type, count);
            String title = Character.toUpperCase(type.charAt(0)) + type.substring(1);
            labels.put(occupantUid(room), title + (count == 1 ? "" : " " + count));
        }
        return Collections.unmodifiableMap(labels);
    }

    public String memberLabel(String uid) {
        return MoneyFormat.memberLabel(uid, currentUid(), anonymousOccupantLabelsByUid());
    }

    private List<RoomAllocation> anonymousRooms() {
        List<RoomAllocation> anonymousRooms = new ArrayList<>();
        for (RoomAllocation room : listingRooms) {
            if (room.occupied && (room.occupiedByUid == null || room.occupiedByUid.trim().isEmpty())) {
                anonymousRooms.add(room);
            }
        }
        Collections.sort(anonymousRooms, (left, right) -> {
            int typeOrder = normalizedRoomType(left).compareTo(normalizedRoomType(right));
            return typeOrder != 0 ? typeOrder : left.id.compareTo(right.id);
        });
        return anonymousRooms;
    }

    private static String occupantUid(RoomAllocation room) {
        return "occupant_" + normalizedRoomType(room) + "__" + room.id;
    }

    private static String normalizedRoomType(RoomAllocation room) {
        return room.type == null || room.type.trim().isEmpty()
                ? "room" : room.type.trim().toLowerCase(java.util.Locale.US);
    }

    public List<Expense> expenses() {
        return expenses;
    }

    public UnitExtras extras() {
        return source.extras();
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
                    source.recoverConfirmedMoveIn(new UnitDataSource.Callback<String>() {
                        @Override
                        public void onSuccess(String recoveredId) {
                            if (recoveredId != null && !recoveredId.trim().isEmpty()) {
                                fetchHousehold(recoveredId);
                                return;
                            }
                            household = null;
                            listingRooms = Collections.emptyList();
                            expenses = Collections.emptyList();
                            balances = Collections.emptyMap();
                            transfers = Collections.emptyList();
                            state = State.NO_HOUSEHOLD;
                            bump();
                        }

                        @Override
                        public void onError(Exception error) {
                            onSuccess(null);
                        }
                    });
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
                listingRooms = Collections.emptyList();
                if (loaded.listingId != null && !loaded.listingId.trim().isEmpty()) {
                    source.loadListingRooms(loaded.listingId, new UnitDataSource.Callback<List<RoomAllocation>>() {
                        @Override
                        public void onSuccess(List<RoomAllocation> rooms) {
                            listingRooms = rooms == null ? Collections.emptyList() : rooms;
                            bump();
                        }

                        @Override
                        public void onError(Exception ignored) {
                            // Room prices are optional; keep default empty list.
                        }
                    });
                }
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

    public void renewInviteCode() {
        if (household == null || household.householdId == null || "closed".equals(household.status)) {
            return;
        }
        saving = true;
        errorMessage = null;
        bump();
        source.renewInviteCode(household.householdId, new UnitDataSource.Callback<String>() {
            @Override
            public void onSuccess(String code) {
                saving = false;
                if (code != null && !code.trim().isEmpty()) {
                    household.inviteCode = code.trim();
                }
                statusMessage = "New invite code ready.";
                bump();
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
    }

    /**
     * Validates and saves a new expense using E7.1 split rules.
     * Returns {@code null} on success (async save started), or a user-facing validation error message.
     */
    public String addExpense(String description, long amountSen, String paidByUid,
            List<String> participantUids, SplitMode mode,
            Map<String, Long> customAmountsSen, Map<String, Integer> customBasisPoints) {
        return saveExpense(null, description, amountSen, paidByUid, participantUids,
                mode, customAmountsSen, customBasisPoints);
    }

    /**
     * Validates and updates an existing unsettled expense using E7.1 split rules.
     * Returns {@code null} on success (async save started), or a user-facing validation error message.
     */
    public String editExpense(Expense existing, String description, long amountSen, String paidByUid,
            List<String> participantUids, SplitMode mode,
            Map<String, Long> customAmountsSen, Map<String, Integer> customBasisPoints) {
        if (existing == null || existing.expenseId == null || existing.settled) {
            return "This expense cannot be edited.";
        }
        return saveExpense(existing, description, amountSen, paidByUid, participantUids,
                mode, customAmountsSen, customBasisPoints);
    }

    private String saveExpense(Expense existing, String description, long amountSen, String paidByUid,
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
            } else if (mode == SplitMode.ROOM_PRICE) {
                shares = ExpenseSplitter.splitByRoomPrice(amountSen,
                        customAmountsSen == null ? new LinkedHashMap<>() : customAmountsSen);
            } else if (mode == SplitMode.PERCENT) {
                shares = ExpenseSplitter.splitByPercent(amountSen,
                        customBasisPoints == null ? new LinkedHashMap<>() : customBasisPoints);
            } else {
                shares = ExpenseSplitter.splitEqual(amountSen, participantUids);
            }
        } catch (IllegalArgumentException invalid) {
            return "Check the expense title, amount, and shares, then try again.";
        }
        Map<String, String> roomIdsByUid = roomIdsByUid();
        for (Expense.Share share : shares) {
            if (share.uid.startsWith("occupant_")) {
                share.roomId = roomIdsByUid.get(share.uid);
                if (share.roomId == null) {
                    return "A non-account occupant's Room is no longer available.";
                }
            }
        }
        if (paidByUid == null || paidByUid.trim().isEmpty()) {
            return "Choose who paid.";
        }

        boolean isEdit = existing != null;
        Expense expense = isEdit ? copy(existing) : new Expense();
        if (!isEdit) {
            expense.expenseId = UUID.randomUUID().toString();
            expense.householdId = household.householdId;
            expense.date = new Date();
            expense.settled = false;
        }
        expense.description = cleanDesc;
        expense.amountSen = amountSen;
        expense.paidByUid = paidByUid;
        expense.splitAmong = new ArrayList<>(shares);

        saving = true;
        errorMessage = null;
        bump();
        UnitDataSource.Callback<Void> callback = new UnitDataSource.Callback<Void>() {
            @Override
            public void onSuccess(Void unused) {
                statusMessage = isEdit ? "Expense updated." : "Expense added.";
                fetchExpenses(household.householdId);
            }

            @Override
            public void onError(Exception error) {
                saving = false;
                handleError(error);
            }
        };
        if (isEdit) {
            source.updateExpense(expense, callback);
        } else {
            source.createExpense(expense, callback);
        }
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

    public AreasState areasState() {
        return areasState;
    }

    public List<AreaOption> areas() {
        return areas;
    }

    /** True for an active Household without a Listing: a Listing already gives the place. */
    public boolean canChooseArea() {
        return household != null && !"closed".equals(household.status)
                && (household.listingId == null || household.listingId.trim().isEmpty());
    }

    /** The name of the chosen area, or {@code null} when none is chosen or it is not in the loaded list. */
    public String areaName() {
        for (AreaOption area : areas) {
            if (household != null && area.id.equals(household.areaId)) {
                return area.name;
            }
        }
        return null;
    }

    public void loadAreas() {
        if (areasState == AreasState.LOADING || areasState == AreasState.READY) {
            return;
        }
        areasState = AreasState.LOADING;
        bump();
        source.loadAreas(new UnitDataSource.Callback<List<AreaOption>>() {
            @Override
            public void onSuccess(List<AreaOption> loaded) {
                areas = loaded == null ? Collections.emptyList()
                        : Collections.unmodifiableList(new ArrayList<>(loaded));
                areasState = areas.isEmpty() ? AreasState.FAILED : AreasState.READY;
                bump();
            }

            @Override
            public void onError(Exception error) {
                areasState = AreasState.FAILED;
                if (error instanceof SecurityException) {
                    handleError(error);
                    return;
                }
                bump();
            }
        });
    }

    /** Saves the area of this Household, so the travel guide has a place to start from (FR4.3). */
    public void setArea(String areaId) {
        if (saving || areaId == null || !canChooseArea() || areaId.equals(household.areaId)) {
            return;
        }
        Household target = household;
        saving = true;
        bump();
        source.setArea(target.householdId, areaId, new UnitDataSource.Callback<Void>() {
            @Override
            public void onSuccess(Void unused) {
                saving = false;
                target.areaId = areaId;
                statusMessage = "Area saved.";
                bump();
            }

            @Override
            public void onError(Exception error) {
                saving = false;
                if (error instanceof SecurityException) {
                    handleError(error);
                    return;
                }
                // The Household itself is still loaded, so the screen stays and only says what failed.
                statusMessage = "Could not save the area. Check your connection and try again.";
                bump();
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
            return "Could not prepare move out. Check your selection and try again.";
        }
        saving = true;
        errorMessage = null;
        bump();
        source.leaveHousehold(household.householdId, chosenHostUid, new UnitDataSource.Callback<Void>() {
            @Override
            public void onSuccess(Void unused) {
                saving = false;
                if (plan.action == MoveOutPolicy.Action.CLOSE_HOUSEHOLD) {
                    statusMessage = "Household closed. You have left this Unit.";
                } else if (plan.action == MoveOutPolicy.Action.HANDOVER_HOST) {
                    statusMessage = "Host role handed over and you left the Household.";
                } else if (plan.action == MoveOutPolicy.Action.CLOSE_LISTING_AND_STAY) {
                    statusMessage = "You left the Household and the Listing was closed.";
                } else {
                    statusMessage = "You left the Household.";
                }
                load();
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
