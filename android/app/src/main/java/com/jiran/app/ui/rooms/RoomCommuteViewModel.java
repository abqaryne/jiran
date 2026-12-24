package com.jiran.app.ui.rooms;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.CommuteSummary;
import com.jiran.app.data.RoomCommuteGateway;

/** E4.2: loads apart from the Room, so a slow or missing estimate never holds back Room details. */
public final class RoomCommuteViewModel extends ViewModel {
    public enum State { IDLE, LOADING, READY, UNAVAILABLE, ERROR }

    private final RoomCommuteGateway gateway;
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private State state = State.IDLE;
    private CommuteSummary summary;
    private String listingId;
    private String roomId;
    private int generation;

    public RoomCommuteViewModel(RoomCommuteGateway gateway) { this.gateway = gateway; }

    public LiveData<Integer> changes() { return changes; }
    public State state() { return state; }
    public CommuteSummary summary() { return summary; }

    /** Loads once per screen; rendering the Room again does not ask the server again. */
    public void start(String listing, String room) {
        if (state != State.IDLE) { return; }
        listingId = listing;
        roomId = room;
        load();
    }

    public void retry() {
        if (state == State.ERROR) { load(); }
    }

    private void load() {
        int token = ++generation;
        set(State.LOADING);
        gateway.load(listingId, roomId, new RoomCommuteGateway.Callback() {
            @Override public void success(CommuteSummary value) {
                if (token != generation) { return; }
                summary = value;
                set(State.READY);
            }
            @Override public void unavailable() {
                if (token == generation) { set(State.UNAVAILABLE); }
            }
            @Override public void failure() {
                if (token == generation) { set(State.ERROR); }
            }
        });
    }

    private void set(State next) {
        state = next;
        changes.setValue(changes.getValue() + 1);
    }

    @Override protected void onCleared() { generation++; }
}
