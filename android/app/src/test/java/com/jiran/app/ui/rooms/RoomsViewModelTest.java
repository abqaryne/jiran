package com.jiran.app.ui.rooms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.CommuteLookup;
import com.jiran.app.data.RoomsRepository;
import com.jiran.app.domain.rooms.RoomFilter;
import com.jiran.app.domain.rooms.VacantRoomCard;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.Rule;
import org.junit.Test;

public final class RoomsViewModelTest {

    @Rule
    public InstantTaskExecutorRule instant = new InstantTaskExecutorRule();

    private static final CommuteLookup NO_COMMUTE =
            (rooms, faculty, callback) -> callback.failure(CommuteLookup.Problem.UNAVAILABLE);

    private static CommuteLookup.Estimate walk(int minutes) {
        return new CommuteLookup.Estimate("walking", minutes, minutes * 80, 0L);
    }

    private static VacantRoomCard room(String id, String faculty) {
        return new VacantRoomCard("r-" + id, "l-" + id, "small", 45000L, "Home", "kerinchi", "Kerinchi",
                null, true, 2000L, false, "any", Collections.emptyList(), faculty, null, null);
    }

    @Test
    public void roomsShowAtOnceAndEstimatesFillInAfterwards() {
        FakeRepository repo = new FakeRepository();
        final CommuteLookup.Callback[] pending = new CommuteLookup.Callback[1];
        RoomsViewModel viewModel = new RoomsViewModel(repo, (rooms, faculty, callback) -> pending[0] = callback);
        viewModel.load();
        repo.loadCallback.success(new RoomsRepository.Loaded("fsktm", Arrays.asList(room("1", "fsktm"), room("2", "fsktm"))));
        assertEquals(RoomsViewModel.State.CONTENT, viewModel.getState().getValue());
        assertFalse(viewModel.getRooms().getValue().get(0).hasCommuteEstimate());
        pending[0].success(Collections.singletonMap("l-1", walk(12)));
        assertTrue(viewModel.getRooms().getValue().get(0).hasCommuteEstimate());
        assertEquals(Integer.valueOf(960), viewModel.getRooms().getValue().get(0).commuteDistanceMeters);
        assertFalse(viewModel.getRooms().getValue().get(1).hasCommuteEstimate());
    }

    @Test
    public void aFailedBackgroundEstimateKeepsTheRooms() {
        FakeRepository repo = new FakeRepository();
        RoomsViewModel viewModel = new RoomsViewModel(repo, NO_COMMUTE);
        viewModel.load();
        repo.loadCallback.success(new RoomsRepository.Loaded("fsktm", Arrays.asList(room("1", "fsktm"))));
        assertEquals(RoomsViewModel.State.CONTENT, viewModel.getState().getValue());
        assertEquals(RoomsViewModel.ErrorReason.NONE, viewModel.getErrorReason().getValue());
    }

    @Test
    public void noFacultyMeansNoLookupAndAnOldAnswerIsIgnored() {
        FakeRepository repo = new FakeRepository();
        final java.util.List<CommuteLookup.Callback> calls = new java.util.ArrayList<>();
        RoomsViewModel viewModel = new RoomsViewModel(repo, (rooms, faculty, callback) -> calls.add(callback));
        viewModel.load();
        repo.loadCallback.success(new RoomsRepository.Loaded(null, Arrays.asList(room("1", null))));
        assertTrue(calls.isEmpty());
        viewModel.load();
        repo.loadCallback.success(new RoomsRepository.Loaded("fsktm", Arrays.asList(room("1", "fsktm"))));
        viewModel.load();
        repo.loadCallback.success(new RoomsRepository.Loaded("law", Arrays.asList(room("1", "law"))));
        calls.get(0).success(Collections.singletonMap("l-1", walk(12)));
        assertFalse(viewModel.getRooms().getValue().get(0).hasCommuteEstimate());
    }

    @Test
    public void clearingTheTravelFilterDuringItsLookupWins() {
        FakeRepository repo = new FakeRepository();
        final CommuteLookup.Callback[] pending = new CommuteLookup.Callback[1];
        RoomsViewModel viewModel = new RoomsViewModel(repo, (rooms, faculty, callback) -> pending[0] = callback);
        viewModel.load();
        repo.loadCallback.success(new RoomsRepository.Loaded("fsktm", Arrays.asList(room("1", "fsktm"))));
        RoomFilter travel = new RoomFilter.Builder().maxTravelMinutes(5).build();
        viewModel.applyFilter(travel);
        viewModel.clearFilters();
        pending[0].failure(CommuteLookup.Problem.NETWORK);
        assertEquals(RoomsViewModel.State.CONTENT, viewModel.getState().getValue());
        viewModel.applyFilter(travel);
        viewModel.clearFilters();
        pending[0].success(Collections.singletonMap("l-1", walk(12)));
        assertEquals(1, viewModel.getRooms().getValue().size());
    }

    private static final class FakeRepository implements RoomsRepository {
        Callback<Loaded> loadCallback;
        Callback<Void> saveCallback;
        Callback<Void> unsaveCallback;
        int loadCalls;
        int saveCalls;
        int unsaveCalls;
        String lastSavedRoomId;
        String lastSavedListingId;
        String lastUnsavedRoomId;

        @Override
        public void loadVacantRooms(Callback<Loaded> callback) {
            loadCalls++;
            loadCallback = callback;
        }

        @Override
        public void saveRoom(String roomId, String listingId, Callback<Void> callback) {
            saveCalls++;
            lastSavedRoomId = roomId;
            lastSavedListingId = listingId;
            saveCallback = callback;
        }

        @Override
        public void unsaveRoom(String roomId, Callback<Void> callback) {
            unsaveCalls++;
            lastUnsavedRoomId = roomId;
            unsaveCallback = callback;
        }
    }

    private static VacantRoomCard room(String roomId, long listedAtMillis, boolean saved) {
        return new VacantRoomCard(
                roomId,
                "listing-01",
                "medium",
                50000L,
                "Fictional Sample Home 01",
                "kerinchi",
                "Kerinchi",
                null,
                true,
                listedAtMillis,
                saved,
                "FSKTM",
                null,
                null);
    }

    @Test
    public void loadTransitionsFromLoadingToContentSortedNewestFirst() {
        FakeRepository repo = new FakeRepository();
        RoomsViewModel viewModel = new RoomsViewModel(repo, NO_COMMUTE);

        viewModel.load();
        assertEquals(RoomsViewModel.State.LOADING, viewModel.getState().getValue());

        VacantRoomCard older = room("room-old", 1000L, false);
        VacantRoomCard newer = room("room-new", 5000L, true);
        repo.loadCallback.success(new RoomsRepository.Loaded("FSKTM", Arrays.asList(older, newer)));

        assertEquals(RoomsViewModel.State.CONTENT, viewModel.getState().getValue());
        assertEquals("FSKTM", viewModel.getStudentFaculty().getValue());
        assertEquals(2, viewModel.getRooms().getValue().size());
        assertEquals("room-new", viewModel.getRooms().getValue().get(0).roomId);
        assertEquals("room-old", viewModel.getRooms().getValue().get(1).roomId);
        assertEquals(1, viewModel.getSavedRooms().getValue().size());
        assertEquals("room-new", viewModel.getSavedRooms().getValue().get(0).roomId);
    }

    @Test
    public void loadEmptyAndFailureStates() {
        FakeRepository repo = new FakeRepository();
        RoomsViewModel viewModel = new RoomsViewModel(repo, NO_COMMUTE);

        viewModel.load();
        repo.loadCallback.success(new RoomsRepository.Loaded("FSKTM", Collections.emptyList()));
        assertEquals(RoomsViewModel.State.EMPTY, viewModel.getState().getValue());

        viewModel.load();
        repo.loadCallback.failure(RoomsRepository.Problem.NETWORK);
        assertEquals(RoomsViewModel.State.ERROR, viewModel.getState().getValue());

        viewModel.load();
        repo.loadCallback.failure(RoomsRepository.Problem.AUTH);
        assertEquals(RoomsViewModel.State.AUTH, viewModel.getState().getValue());
    }

    @Test
    public void toggleSavePersistsAndUpdatesSavedListAndHandlesFailureRollback() {
        FakeRepository repo = new FakeRepository();
        RoomsViewModel viewModel = new RoomsViewModel(repo, NO_COMMUTE);

        VacantRoomCard target = room("room-1", 2000L, false);
        viewModel.load();
        repo.loadCallback.success(new RoomsRepository.Loaded("FSKTM", Collections.singletonList(target)));

        viewModel.toggleSave(target);
        // Duplicate tap while save is in flight is ignored.
        viewModel.toggleSave(target);
        assertEquals(1, repo.saveCalls);
        assertEquals("room-1", repo.lastSavedRoomId);
        assertEquals("listing-01", repo.lastSavedListingId);
        assertTrue(viewModel.getRooms().getValue().get(0).saved);
        assertEquals(1, viewModel.getSavedRooms().getValue().size());

        repo.saveCallback.success(null);
        assertEquals(RoomsViewModel.Notice.SAVED, viewModel.getNotice().getValue());
        viewModel.clearNotice();

        VacantRoomCard nowSaved = viewModel.getRooms().getValue().get(0);
        viewModel.toggleSave(nowSaved);
        assertEquals(1, repo.unsaveCalls);
        assertEquals("room-1", repo.lastUnsavedRoomId);
        assertFalse(viewModel.getRooms().getValue().get(0).saved);
        assertEquals(0, viewModel.getSavedRooms().getValue().size());

        // Simulate unsave failure -> rolls back to saved=true.
        repo.unsaveCallback.failure(RoomsRepository.Problem.NETWORK);
        assertTrue(viewModel.getRooms().getValue().get(0).saved);
        assertEquals(1, viewModel.getSavedRooms().getValue().size());
        assertEquals(RoomsViewModel.Notice.SAVE_FAILED, viewModel.getNotice().getValue());
    }

    @Test
    public void applyFilterWithTravelTimeCallsCommuteLookupAndHandlesEmptyAndError() {
        FakeRepository repo = new FakeRepository();
        final CommuteLookup.Callback[] lookupCallback = new CommuteLookup.Callback[1];
        CommuteLookup fakeCommute = (rooms, faculty, callback) -> lookupCallback[0] = callback;

        RoomsViewModel viewModel = new RoomsViewModel(repo, fakeCommute);
        VacantRoomCard near = new VacantRoomCard("r-1", "l-1", "small", 45000L, "Home 1",
                "kerinchi", "Kerinchi", null, true, 2000L, false, "any",
                Collections.singletonList("wifi"), "FSKTM", null, null);
        VacantRoomCard far = new VacantRoomCard("r-2", "l-2", "medium", 55000L, "Home 2",
                "section_17_pj", "Section 17 PJ", null, true, 1000L, false, "any",
                Collections.singletonList("wifi"), "FSKTM", null, null);

        viewModel.load();
        repo.loadCallback.success(new RoomsRepository.Loaded("FSKTM", Arrays.asList(near, far)));

        RoomFilter travelFilter = new RoomFilter.Builder().maxTravelMinutes(20).build();
        viewModel.applyFilter(travelFilter);
        assertEquals(Integer.valueOf(1), viewModel.getActiveFilterCount().getValue());
        assertEquals(RoomsViewModel.State.LOADING, viewModel.getState().getValue());

        Map<String, CommuteLookup.Estimate> minutes = new HashMap<>();
        minutes.put("l-1", walk(12));
        minutes.put("l-2", walk(35));
        lookupCallback[0].success(minutes);

        assertEquals(RoomsViewModel.State.CONTENT, viewModel.getState().getValue());
        assertEquals(1, viewModel.getRooms().getValue().size());
        assertEquals("r-1", viewModel.getRooms().getValue().get(0).roomId);
        assertEquals(Integer.valueOf(12), viewModel.getRooms().getValue().get(0).commuteDurationMin);

        // Narrowing to 5 min produces EMPTY state.
        viewModel.applyFilter(new RoomFilter.Builder().maxTravelMinutes(5).build());
        lookupCallback[0].success(minutes);
        assertEquals(RoomsViewModel.State.EMPTY, viewModel.getState().getValue());

        // Commute failure produces ERROR with COMMUTE_UNAVAILABLE.
        viewModel.applyFilter(travelFilter);
        lookupCallback[0].failure(CommuteLookup.Problem.UNAVAILABLE);
        assertEquals(RoomsViewModel.State.ERROR, viewModel.getState().getValue());
        assertEquals(RoomsViewModel.ErrorReason.COMMUTE_UNAVAILABLE, viewModel.getErrorReason().getValue());

        // Clearing filters restores all rooms.
        viewModel.clearFilters();
        assertEquals(Integer.valueOf(0), viewModel.getActiveFilterCount().getValue());
        assertEquals(RoomsViewModel.State.CONTENT, viewModel.getState().getValue());
        assertEquals(2, viewModel.getRooms().getValue().size());
    }
}
