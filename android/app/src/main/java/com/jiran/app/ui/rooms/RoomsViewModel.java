package com.jiran.app.ui.rooms;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.jiran.app.data.RoomsRepository;
import com.jiran.app.domain.rooms.VacantRoomCard;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * E3.1: Holds vacant rooms state (loading, content, empty, error, auth) and saved-room toggles.
 * Has no Android UI imports so it can be unit-tested on the JVM.
 */
public class RoomsViewModel extends ViewModel {

    public enum State { LOADING, CONTENT, EMPTY, ERROR, AUTH }

    public enum Notice { NONE, SAVED, UNSAVED, SAVE_FAILED }

    private final RoomsRepository repository;
    private final MutableLiveData<State> state = new MutableLiveData<>(State.LOADING);
    private final MutableLiveData<List<VacantRoomCard>> rooms = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<VacantRoomCard>> savedRooms = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<String> studentFaculty = new MutableLiveData<>(null);
    private final MutableLiveData<Notice> notice = new MutableLiveData<>(Notice.NONE);
    private final Set<String> savingRoomIds = new HashSet<>();

    public RoomsViewModel(RoomsRepository repository) {
        this.repository = repository;
    }

    public LiveData<State> getState() {
        return state;
    }

    public LiveData<List<VacantRoomCard>> getRooms() {
        return rooms;
    }

    public LiveData<List<VacantRoomCard>> getSavedRooms() {
        return savedRooms;
    }

    public LiveData<String> getStudentFaculty() {
        return studentFaculty;
    }

    public LiveData<Notice> getNotice() {
        return notice;
    }

    public void clearNotice() {
        notice.setValue(Notice.NONE);
    }

    public void load() {
        state.setValue(State.LOADING);
        repository.loadVacantRooms(new RoomsRepository.Callback<RoomsRepository.Loaded>() {
            @Override
            public void success(RoomsRepository.Loaded value) {
                studentFaculty.setValue(value.studentFaculty);
                List<VacantRoomCard> sorted = VacantRoomCard.sortNewestFirst(value.rooms);
                updateLists(sorted);
                state.setValue(sorted.isEmpty() ? State.EMPTY : State.CONTENT);
            }

            @Override
            public void failure(RoomsRepository.Problem problem) {
                state.setValue(problem == RoomsRepository.Problem.AUTH ? State.AUTH : State.ERROR);
            }
        });
    }

    public void toggleSave(VacantRoomCard target) {
        if (target == null || savingRoomIds.contains(target.roomId)) {
            return;
        }
        savingRoomIds.add(target.roomId);
        boolean nextSaved = !target.saved;
        replaceSavedFlag(target.roomId, nextSaved);

        RoomsRepository.Callback<Void> callback = new RoomsRepository.Callback<Void>() {
            @Override
            public void success(Void value) {
                savingRoomIds.remove(target.roomId);
                notice.setValue(nextSaved ? Notice.SAVED : Notice.UNSAVED);
            }

            @Override
            public void failure(RoomsRepository.Problem problem) {
                savingRoomIds.remove(target.roomId);
                replaceSavedFlag(target.roomId, target.saved);
                notice.setValue(Notice.SAVE_FAILED);
            }
        };

        if (nextSaved) {
            repository.saveRoom(target.roomId, target.listingId, callback);
        } else {
            repository.unsaveRoom(target.roomId, callback);
        }
    }

    private void replaceSavedFlag(String roomId, boolean saved) {
        List<VacantRoomCard> current = rooms.getValue();
        if (current == null) {
            return;
        }
        List<VacantRoomCard> updated = new ArrayList<>(current.size());
        for (VacantRoomCard item : current) {
            updated.add(item.roomId.equals(roomId) ? item.withSaved(saved) : item);
        }
        updateLists(updated);
    }

    private void updateLists(List<VacantRoomCard> allRooms) {
        rooms.setValue(allRooms);
        List<VacantRoomCard> savedOnly = new ArrayList<>();
        for (VacantRoomCard item : allRooms) {
            if (item.saved) {
                savedOnly.add(item);
            }
        }
        savedRooms.setValue(savedOnly);
    }
}
