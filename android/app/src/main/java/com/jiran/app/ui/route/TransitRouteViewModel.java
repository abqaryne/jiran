package com.jiran.app.ui.route;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.TransitRouteGateway;
import com.jiran.app.domain.rooms.TransitRoute;

/** E4.4: loads the route once when the page opens (NFR1) and again on Try again. */
public final class TransitRouteViewModel extends ViewModel {
    public enum State { LOADING, READY, NO_TRIP, UNAVAILABLE, ERROR }

    private final TransitRouteGateway gateway;
    private final String listingId;
    private final String roomId;
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private State state = State.LOADING;
    private TransitRoute route;
    private int generation;

    public TransitRouteViewModel(TransitRouteGateway gateway, String listingId, String roomId) {
        this.gateway = gateway;
        this.listingId = listingId;
        this.roomId = roomId;
        load();
    }

    public LiveData<Integer> changes() { return changes; }

    public State state() { return state; }

    /** Null until READY or NO_TRIP. */
    public TransitRoute route() { return route; }

    public void load() {
        int mine = ++generation;
        set(State.LOADING, null);
        gateway.load(listingId, roomId, new TransitRouteGateway.Callback() {
            @Override public void success(TransitRoute value) {
                if (mine == generation) { set(value.available() ? State.READY : State.NO_TRIP, value); }
            }

            @Override public void unavailable() {
                if (mine == generation) { set(State.UNAVAILABLE, null); }
            }

            @Override public void failure() {
                if (mine == generation) { set(State.ERROR, null); }
            }
        });
    }

    private void set(State next, TransitRoute value) {
        state = next;
        route = value;
        changes.setValue(changes.getValue() + 1);
    }

    @Override protected void onCleared() { generation++; }
}
