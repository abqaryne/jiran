package com.jiran.app.ui.unit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.AreaOption;
import com.jiran.app.data.Expense;
import com.jiran.app.data.Household;
import com.jiran.app.data.RoomAllocation;
import com.jiran.app.domain.balance.Transfer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Rule;
import org.junit.Test;

public class UnitViewModelTest {

    @Rule
    public final InstantTaskExecutorRule instant = new InstantTaskExecutorRule();

    private static final class FakeUnitDataSource implements UnitDataSource {
        String uid = "u1";
        String householdId;
        String recoveredHouseholdId;
        Household household;
        List<RoomAllocation> listingRooms = new ArrayList<>();
        List<Expense> expenses = new ArrayList<>();
        String lastChosenHostUid;
        int leaveCalls;
        List<AreaOption> areas = Collections.singletonList(
                new AreaOption("kerinchi", "Kerinchi", 3.11, 101.66));
        int setAreaCalls;
        Exception areaFailure;
        Exception failWith;

        @Override
        public String currentUid() {
            return uid;
        }

        @Override
        public void loadMembership(Callback<String> callback) {
            if (failWith != null) {
                callback.onError(failWith);
                return;
            }
            callback.onSuccess(householdId);
        }

        @Override
        public void loadHousehold(String id, Callback<Household> callback) {
            if (failWith != null) {
                callback.onError(failWith);
                return;
            }
            callback.onSuccess(household);
        }

        @Override
        public void loadListingRooms(String listingId, Callback<List<RoomAllocation>> callback) {
            callback.onSuccess(listingRooms);
        }

        @Override
        public void leaveHousehold(String id, String chosenHostUid, Callback<Void> callback) {
            leaveCalls++;
            lastChosenHostUid = chosenHostUid;
            householdId = null;
            household = null;
            callback.onSuccess(null);
        }

        @Override
        public void loadAreas(Callback<List<AreaOption>> callback) {
            if (areaFailure != null) {
                callback.onError(areaFailure);
                return;
            }
            callback.onSuccess(areas);
        }

        @Override
        public void setArea(String id, String areaId, Callback<Void> callback) {
            setAreaCalls++;
            if (areaFailure != null) {
                callback.onError(areaFailure);
                return;
            }
            callback.onSuccess(null);
        }

        @Override
        public void renewInviteCode(String id, Callback<String> callback) {
            callback.onSuccess("NEW999");
        }

        @Override
        public void recoverConfirmedMoveIn(Callback<String> callback) {
            callback.onSuccess(recoveredHouseholdId);
        }

        @Override
        public void loadExpenses(String id, Callback<List<Expense>> callback) {
            if (failWith != null) {
                callback.onError(failWith);
                return;
            }
            callback.onSuccess(new ArrayList<>(expenses));
        }

        @Override
        public void createStandalone(String name, Callback<String> callback) {
            if (failWith != null) {
                callback.onError(failWith);
                return;
            }
            householdId = "h_new";
            household = new Household();
            household.householdId = householdId;
            household.hostUid = uid;
            household.name = name;
            household.memberUids = Collections.singletonList(uid);
            household.status = "active";
            callback.onSuccess(householdId);
        }

        @Override
        public void createExpense(Expense expense, Callback<Void> callback) {
            expenses.add(expense);
            callback.onSuccess(null);
        }

        @Override
        public void updateExpense(Expense expense, Callback<Void> callback) {
            for (int i = 0; i < expenses.size(); i++) {
                if (expenses.get(i).expenseId.equals(expense.expenseId)) {
                    expenses.set(i, expense);
                }
            }
            callback.onSuccess(null);
        }

        @Override
        public void deleteExpense(String expenseId, Callback<Void> callback) {
            expenses.removeIf(e -> e.expenseId.equals(expenseId));
            callback.onSuccess(null);
        }

        @Override
        public void closeHousehold(String id, Callback<Void> callback) {
            if (household != null && household.householdId.equals(id)) {
                household.status = "closed";
            }
            callback.onSuccess(null);
        }

        @Override
        public void redeemInviteCode(String code, Callback<String> callback) {
            if ("JOIN99".equals(code)) {
                householdId = "h_joined";
                household = new Household();
                household.householdId = householdId;
                household.hostUid = "u_host";
                household.name = "Joined Unit";
                household.memberUids = Arrays.asList("u_host", uid);
                household.status = "active";
                callback.onSuccess(householdId);
                return;
            }
            callback.onError(new IllegalStateException("Code not found"));
        }
    }

    @Test
    public void noMembershipShowsNoHouseholdState() {
        FakeUnitDataSource source = new FakeUnitDataSource();
        UnitViewModel model = new UnitViewModel(source);
        model.load();
        assertEquals(UnitViewModel.State.NO_HOUSEHOLD, model.state());
        assertNull(model.household());
    }

    @Test
    public void signedOutUserMovesToAuthState() {
        FakeUnitDataSource source = new FakeUnitDataSource();
        source.uid = "";
        UnitViewModel model = new UnitViewModel(source);
        model.load();
        assertEquals(UnitViewModel.State.AUTH, model.state());
    }

    @Test
    public void createStandaloneTransitionsToReadyWithEmptyExpenses() {
        FakeUnitDataSource source = new FakeUnitDataSource();
        UnitViewModel model = new UnitViewModel(source);
        model.load();
        model.createStandaloneHousehold("Residensi Pantai Dalam");
        assertEquals(UnitViewModel.State.READY, model.state());
        assertEquals("Residensi Pantai Dalam", model.household().name);
        assertTrue(model.expenses().isEmpty());
        assertEquals(0L, model.myBalanceSen());
    }

    @Test
    public void memberChoosesTheAreaOfAHouseholdWithoutAListing() {
        FakeUnitDataSource source = activeHouseholdSource("u1", "u2");
        UnitViewModel model = new UnitViewModel(source);
        model.load();
        model.loadAreas();
        assertNull(model.areaName());
        model.setArea("kerinchi");
        assertEquals("kerinchi", model.household().areaId);
        assertEquals("Kerinchi", model.areaName());
        assertEquals("Area saved.", model.consumeStatusMessage());
        model.setArea("kerinchi");
        assertEquals("The same area is not saved twice", 1, source.setAreaCalls);
    }

    @Test
    public void areaCannotChangeWithAListingOrAfterClosing() {
        FakeUnitDataSource source = activeHouseholdSource("u1", "u2");
        source.household.listingId = "l1";
        UnitViewModel model = new UnitViewModel(source);
        model.load();
        model.setArea("kerinchi");
        source.household.listingId = null;
        source.household.status = "closed";
        model.setArea("kerinchi");
        assertEquals(0, source.setAreaCalls);
    }

    @Test
    public void failedAreaKeepsTheHouseholdOpenAndCanBeRetried() {
        FakeUnitDataSource source = activeHouseholdSource("u1", "u2");
        UnitViewModel model = new UnitViewModel(source);
        model.load();
        source.areaFailure = new IllegalStateException("offline");
        model.loadAreas();
        assertEquals(UnitViewModel.AreasState.FAILED, model.areasState());
        model.setArea("kerinchi");
        assertEquals(UnitViewModel.State.READY, model.state());
        assertNull(model.household().areaId);
        assertTrue(model.consumeStatusMessage().startsWith("Could not save the area."));
        source.areaFailure = null;
        model.loadAreas();
        assertEquals(UnitViewModel.AreasState.READY, model.areasState());
        source.areaFailure = new SecurityException("signed out");
        model.setArea("kerinchi");
        assertEquals(UnitViewModel.State.AUTH, model.state());
    }

    @Test
    public void addEqualExpenseUpdatesBalancesAndTransfers() {
        FakeUnitDataSource source = activeHouseholdSource("u1", "u2", "u3");
        UnitViewModel model = new UnitViewModel(source);
        model.load();

        String error = model.addExpense("Internet", 10000L, "u1",
                Arrays.asList("u1", "u2", "u3"), UnitViewModel.SplitMode.EQUAL, null, null);
        assertNull(error);
        assertEquals(1, model.expenses().size());
        // u1 paid 10000, owes 3334 -> +6666; u2 owes 3333; u3 owes 3333.
        assertEquals(Long.valueOf(6666L), model.balances().get("u1"));
        assertEquals(Long.valueOf(-3333L), model.balances().get("u2"));
        assertEquals(Long.valueOf(-3333L), model.balances().get("u3"));
        assertEquals(6666L, model.myBalanceSen());

        List<Transfer> transfers = model.transfers();
        assertEquals(2, transfers.size());
    }

    @Test
    public void addByAmountAndByPercentValidateExactTotals() {
        FakeUnitDataSource source = activeHouseholdSource("u1", "u2");
        UnitViewModel model = new UnitViewModel(source);
        model.load();

        Map<String, Long> badAmounts = new LinkedHashMap<>();
        badAmounts.put("u1", 500L);
        badAmounts.put("u2", 400L);
        assertNotNull(model.addExpense("Water", 1000L, "u1",
                Arrays.asList("u1", "u2"), UnitViewModel.SplitMode.AMOUNT, badAmounts, null));

        Map<String, Integer> goodBp = new LinkedHashMap<>();
        goodBp.put("u1", 6000);
        goodBp.put("u2", 4000);
        assertNull(model.addExpense("Water", 1000L, "u1",
                Arrays.asList("u1", "u2"), UnitViewModel.SplitMode.PERCENT, null, goodBp));
        assertEquals(Long.valueOf(400L), model.balances().get("u1"));
        assertEquals(Long.valueOf(-400L), model.balances().get("u2"));
    }

    @Test
    public void markSettledAndDeleteRecomputeBalances() {
        FakeUnitDataSource source = activeHouseholdSource("u1", "u2");
        UnitViewModel model = new UnitViewModel(source);
        model.load();
        model.addExpense("Groceries", 8000L, "u1",
                Arrays.asList("u1", "u2"), UnitViewModel.SplitMode.EQUAL, null, null);
        assertEquals(4000L, model.myBalanceSen());

        Expense created = model.expenses().get(0);
        model.markSettled(created);
        assertEquals(0L, model.myBalanceSen());
        assertTrue(model.transfers().isEmpty());

        model.deleteExpense(model.expenses().get(0));
        assertTrue(model.expenses().isEmpty());
    }

    @Test
    public void closedHouseholdRejectsNewExpenses() {
        FakeUnitDataSource source = activeHouseholdSource("u1", "u2");
        source.household.status = "closed";
        UnitViewModel model = new UnitViewModel(source);
        model.load();
        assertNotNull(model.addExpense("Late bill", 1000L, "u1",
                Arrays.asList("u1", "u2"), UnitViewModel.SplitMode.EQUAL, null, null));
        assertNotNull(model.requestMoveOut(null));
    }

    @Test
    public void lastMemberMoveOutClosesHousehold() {
        FakeUnitDataSource source = activeHouseholdSource("u1");
        source.household.hostUid = null;
        UnitViewModel model = new UnitViewModel(source);
        model.load();
        assertTrue(model.isLastMember());
        assertNull(model.requestMoveOut(null));
        assertEquals(1, source.leaveCalls);
        assertEquals(UnitViewModel.State.NO_HOUSEHOLD, model.state());
        assertTrue(model.consumeStatusMessage().contains("Household closed"));
    }

    @Test
    public void hostHandoverAndNoSuccessorLeaveHouseholdAndRejectInvalidTarget() {
        FakeUnitDataSource source = activeHouseholdSource("u1", "u2", "u3");
        UnitViewModel model = new UnitViewModel(source);
        model.load();
        assertTrue(model.isHost());
        model.addExpense("Wifi", 9000L, "u1",
                Arrays.asList("u1", "u2", "u3"), UnitViewModel.SplitMode.EQUAL, null, null);

        String invalidErr = model.requestMoveOut("stranger");
        assertNotNull(invalidErr);
        assertTrue(invalidErr.contains("Check your selection"));
        assertEquals(0, source.leaveCalls);

        assertNull(model.requestMoveOut("u2"));
        assertEquals(1, source.leaveCalls);
        assertEquals("u2", source.lastChosenHostUid);
        assertEquals(UnitViewModel.State.NO_HOUSEHOLD, model.state());
        assertTrue(model.consumeStatusMessage().contains("Host role handed over"));

        FakeUnitDataSource noSuccessorSource = activeHouseholdSource("u1", "u2");
        UnitViewModel noSuccessorModel = new UnitViewModel(noSuccessorSource);
        noSuccessorModel.load();
        assertNull(noSuccessorModel.requestMoveOut(null));
        assertEquals(1, noSuccessorSource.leaveCalls);
        assertNull(noSuccessorSource.lastChosenHostUid);
        assertEquals(UnitViewModel.State.NO_HOUSEHOLD, noSuccessorModel.state());
        assertTrue(noSuccessorModel.consumeStatusMessage().contains("Listing was closed"));
    }

    @Test
    public void agreedGroupPricesFillTheRoomPriceSplitForCurrentMembersOnly() {
        FakeUnitDataSource source = activeHouseholdSource("u1", "u2");
        Map<String, Long> agreed = new java.util.HashMap<>();
        agreed.put("u1", 90000L);
        agreed.put("u2", 60000L);
        agreed.put("moved_out", 50000L);
        source.household.roomPrices = agreed;
        UnitViewModel model = new UnitViewModel(source);
        model.load();
        assertEquals(Arrays.asList("u1", "u2"), new java.util.ArrayList<>(model.roomPricesByUid().keySet()));
        assertEquals(Long.valueOf(90000L), model.roomPricesByUid().get("u1"));
        assertNull(model.addExpense("January rent", 150000L, "u1", model.expenseParticipants(),
                UnitViewModel.SplitMode.ROOM_PRICE, model.roomPricesByUid(), null));
    }

    @Test
    public void roomPriceSplitAndNonAccountOccupantsWork() {
        FakeUnitDataSource source = activeHouseholdSource("u1", "u2");
        source.household.listingId = "lst1";
        source.listingRooms = Arrays.asList(
                new RoomAllocation("r1", "master", 80000L, true, "u1"),
                new RoomAllocation("r2", "medium", 60000L, true, "u2"),
                new RoomAllocation("r3", "small", 45000L, true, null),
                new RoomAllocation("r4", "medium", 50000L, true, "u3_not_in_household")
        );
        UnitViewModel model = new UnitViewModel(source);
        model.load();

        List<String> participants = model.expenseParticipants();
        assertEquals(Arrays.asList("u1", "u2", "occupant_small__r3"), participants);

        Map<String, Long> prices = model.roomPricesByUid();
        assertEquals(Long.valueOf(80000L), prices.get("u1"));
        assertEquals(Long.valueOf(60000L), prices.get("u2"));
        assertEquals(Long.valueOf(45000L), prices.get("occupant_small__r3"));
        assertEquals("r3", model.roomIdsByUid().get("occupant_small__r3"));
        assertNull(prices.get("u3_not_in_household"));

        String err = model.addExpense("May rent", 185000L, "u1",
                participants, UnitViewModel.SplitMode.ROOM_PRICE, prices, null);
        assertNull(err);
        assertEquals(1, model.expenses().size());
        assertEquals(3, model.expenses().get(0).splitAmong.size());
        assertEquals("r3", model.expenses().get(0).splitAmong.get(2).roomId);
        assertEquals(Long.valueOf(105000L), model.balances().get("u1"));
        assertEquals(Long.valueOf(-60000L), model.balances().get("u2"));
        assertEquals(Long.valueOf(-45000L), model.balances().get("occupant_small__r3"));

        String editErr = model.editExpense(model.expenses().get(0), "May rent (edited)", 140000L, "u1",
                Arrays.asList("u1", "u2"), UnitViewModel.SplitMode.EQUAL, null, null);
        assertNull(editErr);
        assertEquals("May rent (edited)", model.expenses().get(0).description);
        assertEquals(140000L, model.expenses().get(0).amountSen);

        model.renewInviteCode();
        assertEquals("NEW999", model.household().inviteCode);
    }

    @Test
    public void repeatedAnonymousRoomTypesGetStableOrdinalUidsAndLabels() {
        FakeUnitDataSource source = activeHouseholdSource("u1", "u2");
        source.household.listingId = "lst1";
        source.listingRooms = Arrays.asList(
                new RoomAllocation("r5", "small", 45000L, true, null),
                new RoomAllocation("r3", "small", 45000L, true, null));

        UnitViewModel model = new UnitViewModel(source);
        model.load();

        assertEquals(Arrays.asList("u1", "u2", "occupant_small__r3", "occupant_small__r5"),
                model.expenseParticipants());
        assertEquals("r3", model.roomIdsByUid().get("occupant_small__r3"));
        assertEquals("r5", model.roomIdsByUid().get("occupant_small__r5"));
        assertEquals("Occupant of the Small 2 room", model.memberLabel("occupant_small__r5"));
    }

    @Test
    public void unitLoadRecoversHouseholdFromConfirmedMoveIn() {
        FakeUnitDataSource source = new FakeUnitDataSource();
        source.recoveredHouseholdId = "hh_recovered";
        source.household = new Household();
        source.household.householdId = "hh_recovered";
        source.household.hostUid = "u1";
        source.household.memberUids = Arrays.asList("u1", "u2");
        source.household.status = "active";

        UnitViewModel model = new UnitViewModel(source);
        model.load();
        assertEquals(UnitViewModel.State.READY, model.state());
        assertEquals("hh_recovered", model.household().householdId);
    }

    @Test
    public void redeemInviteCodeValidatesFormatAndJoinsHousehold() {
        FakeUnitDataSource source = new FakeUnitDataSource();
        UnitViewModel model = new UnitViewModel(source);
        model.load();

        assertNotNull(model.redeemInviteCode("abc"));
        assertNull(model.redeemInviteCode(" join99 "));
        assertEquals(UnitViewModel.State.READY, model.state());
        assertEquals("Joined Unit", model.household().name);
        assertEquals(2, model.household().memberUids.size());
    }

    @Test
    public void errorStateAndRetryWork() {
        FakeUnitDataSource source = new FakeUnitDataSource();
        source.failWith = new IllegalStateException("offline");
        UnitViewModel model = new UnitViewModel(source);
        model.load();
        assertEquals(UnitViewModel.State.ERROR, model.state());
        assertNotNull(model.errorMessage());

        source.failWith = null;
        model.load();
        assertEquals(UnitViewModel.State.NO_HOUSEHOLD, model.state());
    }

    private static FakeUnitDataSource activeHouseholdSource(String... members) {
        FakeUnitDataSource source = new FakeUnitDataSource();
        source.householdId = "h1";
        source.household = new Household();
        source.household.householdId = "h1";
        source.household.hostUid = members[0];
        source.household.name = "Pantai Dalam Unit";
        source.household.memberUids = Arrays.asList(members);
        source.household.status = "active";
        return source;
    }
}
