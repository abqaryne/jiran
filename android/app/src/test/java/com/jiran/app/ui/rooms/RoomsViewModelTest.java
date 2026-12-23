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
        RoomsViewModel viewModel = new RoomsViewModel(repo);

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
        RoomsViewModel viewModel = new RoomsViewModel(repo);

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
        RoomsViewModel viewModel = new RoomsViewModel(repo);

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

        Map<String, Integer> minutes = new HashMap<>();
        minutes.put("l-1", 12);
        minutes.put("l-2", 35);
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
