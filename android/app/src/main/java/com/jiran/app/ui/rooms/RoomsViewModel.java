package com.jiran.app.ui.rooms;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.jiran.app.data.CardCommuteLookup;
import com.jiran.app.data.CommuteLookup;
import com.jiran.app.data.RoomsRepository;
import com.jiran.app.domain.rooms.RoomFilter;
import com.jiran.app.domain.rooms.VacantRoomCard;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * E3.1 / E3.2: Holds vacant rooms state (loading, content, empty, error, auth),
 * active {@link RoomFilter}, E3.3 travel-time lookup integration, and saved-room toggles.
 * Has no Android UI imports so it can be unit-tested on the JVM.
 */
public class RoomsViewModel extends ViewModel {

    public enum State { LOADING, CONTENT, EMPTY, ERROR, AUTH }

    public enum ErrorReason { NONE, LOAD_FAILED, AUTH_REQUIRED, COMMUTE_UNAVAILABLE, FACULTY_REQUIRED }

    public enum Notice { NONE, SAVED, UNSAVED, SAVE_FAILED }

    private final RoomsRepository repository;
    private final CommuteLookup commuteLookup;
    private final MutableLiveData<State> state = new MutableLiveData<>(State.LOADING);
    private final MutableLiveData<ErrorReason> errorReason = new MutableLiveData<>(ErrorReason.NONE);
    private final MutableLiveData<List<VacantRoomCard>> rooms = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<VacantRoomCard>> savedRooms = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<String> studentFaculty = new MutableLiveData<>(null);
    private final MutableLiveData<RoomFilter> filter = new MutableLiveData<>(RoomFilter.empty());
    private final MutableLiveData<Integer> activeFilterCount = new MutableLiveData<>(0);
    private final MutableLiveData<Notice> notice = new MutableLiveData<>(Notice.NONE);

    private final List<VacantRoomCard> allRooms = new ArrayList<>();
    private final Map<String, Integer> travelMinutesByListing = new HashMap<>();
    /** Only the newest lookup may change the list. */
    private int commuteRequest;
    private final Set<String> savingRoomIds = new HashSet<>();

    public RoomsViewModel(RoomsRepository repository) {
        this(repository, new CardCommuteLookup());
    }

    public RoomsViewModel(RoomsRepository repository, CommuteLookup commuteLookup) {
        this.repository = repository;
        this.commuteLookup = commuteLookup;
    }

    public LiveData<State> getState() {
        return state;
    }

    public LiveData<ErrorReason> getErrorReason() {
        return errorReason;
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

    public LiveData<RoomFilter> getFilter() {
        return filter;
    }

    public LiveData<Integer> getActiveFilterCount() {
        return activeFilterCount;
    }

    public LiveData<Notice> getNotice() {
        return notice;
    }

    public void clearNotice() {
        notice.setValue(Notice.NONE);
    }

    public void load() {
        commuteRequest++;
        state.setValue(State.LOADING);
        errorReason.setValue(ErrorReason.NONE);
        repository.loadVacantRooms(new RoomsRepository.Callback<RoomsRepository.Loaded>() {
            @Override
            public void success(RoomsRepository.Loaded value) {
                studentFaculty.setValue(value.studentFaculty);
                allRooms.clear();
                allRooms.addAll(VacantRoomCard.sortNewestFirst(value.rooms));
                travelMinutesByListing.clear();
                for (VacantRoomCard card : allRooms) {
                    if (card.commuteDurationMin != null) {
                        travelMinutesByListing.put(card.listingId, card.commuteDurationMin);
                    }
                }
                RoomFilter current = filter.getValue() != null ? filter.getValue() : RoomFilter.empty();
                applyCurrentFilter(current);
                if (current.maxTravelMinutes == null) {
                    fillEstimates();
                }
            }

            @Override
            public void failure(RoomsRepository.Problem problem) {
                if (problem == RoomsRepository.Problem.AUTH) {
                    errorReason.setValue(ErrorReason.AUTH_REQUIRED);
                    state.setValue(State.AUTH);
                } else {
                    errorReason.setValue(ErrorReason.LOAD_FAILED);
                    state.setValue(State.ERROR);
                }
            }
        });
    }

    /** Rooms show at once; a failed estimate leaves the card at "estimate unavailable". */
    private void fillEstimates() {
        String faculty = studentFaculty.getValue();
        if (faculty == null || faculty.trim().isEmpty() || allRooms.isEmpty()) {
            return;
        }
        int request = ++commuteRequest;
        commuteLookup.estimateOneWay(new ArrayList<>(allRooms), faculty, new CommuteLookup.Callback() {
            @Override
            public void success(Map<String, CommuteLookup.Estimate> estimates) {
                if (request == commuteRequest) {
                    storeEstimates(estimates);
                    publishFiltered(filter.getValue() != null ? filter.getValue() : RoomFilter.empty());
                }
            }

            @Override
            public void failure(CommuteLookup.Problem problem) {
                // The list stays usable without estimates.
            }
        });
    }

    private void storeEstimates(Map<String, CommuteLookup.Estimate> estimates) {
        travelMinutesByListing.clear();
        for (int i = 0; i < allRooms.size(); i++) {
            VacantRoomCard card = allRooms.get(i);
            CommuteLookup.Estimate estimate = estimates.get(card.listingId);
            if (estimate != null) {
                travelMinutesByListing.put(card.listingId, estimate.minutes);
                allRooms.set(i, card.withCommute(estimate.minutes, estimate.distanceMetres));
            }
        }
    }

    public void applyFilter(RoomFilter nextFilter) {
        RoomFilter resolved = nextFilter == null ? RoomFilter.empty() : nextFilter;
        filter.setValue(resolved);
        activeFilterCount.setValue(resolved.activeCount());
        if (allRooms.isEmpty() && state.getValue() == State.LOADING) {
            return;
        }
        applyCurrentFilter(resolved);
    }

    public void clearFilters() {
        applyFilter(RoomFilter.empty());
    }

    private void applyCurrentFilter(RoomFilter active) {
        if (active.maxTravelMinutes == null) {
            publishFiltered(active);
            return;
        }
        String faculty = studentFaculty.getValue();
        if (faculty == null || faculty.trim().isEmpty()) {
            errorReason.setValue(ErrorReason.FACULTY_REQUIRED);
            state.setValue(State.ERROR);
            return;
        }
        if (allRooms.isEmpty()) {
            publishFiltered(active);
            return;
        }
        state.setValue(State.LOADING);
        errorReason.setValue(ErrorReason.NONE);
        int request = ++commuteRequest;
        commuteLookup.estimateOneWay(new ArrayList<>(allRooms), faculty, new CommuteLookup.Callback() {
            @Override
            public void success(Map<String, CommuteLookup.Estimate> estimates) {
                if (request == commuteRequest) {
                    storeEstimates(estimates);
                    publishFiltered(filter.getValue() != null ? filter.getValue() : active);
                }
            }

            @Override
            public void failure(CommuteLookup.Problem problem) {
                RoomFilter current = filter.getValue();
                boolean stillNeeded = current != null && current.maxTravelMinutes != null;
                if (request == commuteRequest && stillNeeded) {
                    errorReason.setValue(ErrorReason.COMMUTE_UNAVAILABLE);
                    state.setValue(State.ERROR);
                }
            }
        });
    }

    private void publishFiltered(RoomFilter active) {
        errorReason.setValue(ErrorReason.NONE);
        List<VacantRoomCard> filtered = active.apply(allRooms, travelMinutesByListing);
        rooms.setValue(filtered);
        refreshSavedList();
        state.setValue(filtered.isEmpty() ? State.EMPTY : State.CONTENT);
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
        for (int i = 0; i < allRooms.size(); i++) {
            VacantRoomCard item = allRooms.get(i);
            if (item.roomId.equals(roomId)) {
                allRooms.set(i, item.withSaved(saved));
            }
        }
        RoomFilter current = filter.getValue() != null ? filter.getValue() : RoomFilter.empty();
        rooms.setValue(current.apply(allRooms, travelMinutesByListing));
        refreshSavedList();
    }

    private void refreshSavedList() {
        List<VacantRoomCard> savedOnly = new ArrayList<>();
        for (VacantRoomCard item : allRooms) {
            if (item.saved) {
                savedOnly.add(item);
            }
        }
        savedRooms.setValue(savedOnly);
    }
}
