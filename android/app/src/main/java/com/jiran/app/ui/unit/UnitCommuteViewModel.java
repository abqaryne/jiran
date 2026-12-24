package com.jiran.app.ui.unit;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.CommuteSummary;
import com.jiran.app.data.ProfileRepository;
import com.jiran.app.data.RoomCommuteGateway;
import com.jiran.app.data.UnitCommuteGateway;
import com.jiran.app.domain.profile.OwnProfile;

/** E7.3: "Getting to [faculty]" from the student's own Unit. Reads the faculty first, then asks for the estimates. */
public final class UnitCommuteViewModel extends ViewModel {
    /** NO_AREA: a Household made without a Listing may have no area, so there is no place to start from. */
    public enum State { LOADING, READY, NO_FACULTY, NO_AREA, UNAVAILABLE, ERROR }

    private final ProfileRepository profiles;
    private final UnitCommuteGateway gateway;
    private final String householdId;
    private final boolean hasPlace;
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private State state = State.LOADING;
    private String faculty = "";
    private CommuteSummary summary;
    private int generation;

    public UnitCommuteViewModel(ProfileRepository profiles, UnitCommuteGateway gateway, String householdId,
            boolean hasPlace) {
        this.profiles = profiles;
        this.gateway = gateway;
        this.householdId = householdId;
        this.hasPlace = hasPlace;
        load();
    }

    public LiveData<Integer> changes() { return changes; }

    public State state() { return state; }

    /** The stored faculty key; empty until it is read or when the profile has none. */
    public String faculty() { return faculty; }

    /** Null until READY. */
    public CommuteSummary summary() { return summary; }

    public void retry() {
        if (state == State.ERROR) { load(); }
    }

    private void load() {
        int mine = ++generation;
        set(State.LOADING);
        profiles.loadOwn(new ProfileRepository.OwnCallback() {
            @Override public void onLoaded(OwnProfile profile) {
                if (mine != generation) { return; }
                faculty = profile.faculty == null ? "" : profile.faculty.trim();
                if (faculty.isEmpty()) {
                    set(State.NO_FACULTY);
                } else if (!hasPlace) {
                    set(State.NO_AREA);
                } else {
                    estimates(mine);
                }
            }

            @Override public void onError(ProfileRepository.Problem problem) {
                if (mine == generation) { set(State.ERROR); }
            }
        });
    }

    private void estimates(int mine) {
        gateway.load(householdId, new RoomCommuteGateway.Callback() {
            @Override public void success(CommuteSummary value) {
                if (mine != generation) { return; }
                summary = value;
                set(State.READY);
            }

            @Override public void unavailable() {
                if (mine == generation) { set(State.UNAVAILABLE); }
            }

            @Override public void failure() {
                if (mine == generation) { set(State.ERROR); }
            }
        });
    }

    private void set(State next) {
        state = next;
        changes.setValue(changes.getValue() + 1);
    }

    @Override protected void onCleared() { generation++; }
}
