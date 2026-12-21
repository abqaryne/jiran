package com.jiran.app.ui.rooms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.RoomsRepository;
import com.jiran.app.domain.rooms.VacantRoomCard;
import java.util.Arrays;
import java.util.Collections;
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
}
