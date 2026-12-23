package com.jiran.app.ui.movein;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.MoveIn;
import com.jiran.app.data.MoveInRepository;
import com.jiran.app.data.RoomRepository;

/** E5.3 (FR3.3, FR5.1): the person confirms once, and "confirmed" shows only after the server saved it. */
public final class MoveInViewModel extends ViewModel {
    public enum State { LOADING, READY, EMPTY, LOAD_ERROR, SAVING, SAVE_ERROR, CONFIRMED, AUTH }
    private final MoveInRepository repository;
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private State state = State.LOADING;
    private RoomRepository.Problem problem;
    private MoveIn moveIn;
    private int generation;

    public MoveInViewModel(MoveInRepository repository) {
        this.repository = repository;
        reload();
    }

    public LiveData<Integer> changes() { return changes; }
    public State state() { return state; }
    public RoomRepository.Problem problem() { return problem; }
    public MoveIn moveIn() { return moveIn; }
    public boolean canConfirm() { return state == State.READY || state == State.SAVE_ERROR; }

    public void reload() {
        if (state == State.SAVING || state == State.CONFIRMED) { return; }
        int token = ++generation;
        set(State.LOADING);
        repository.pending(new RoomRepository.Callback<MoveIn>() {
            @Override public void success(MoveIn value) {
                if (token != generation) { return; }
                moveIn = value;
                set(value == null ? State.EMPTY : State.READY);
            }
            @Override public void failure(RoomRepository.Problem error) { fail(token, error, State.LOAD_ERROR); }
        });
    }

    public void confirm() {
        if (!canConfirm()) { return; }
        int token = ++generation;
        set(State.SAVING);
        repository.confirm(moveIn.roomId, new RoomRepository.Callback<Void>() {
            @Override public void success(Void ignored) {
                if (token == generation) { set(State.CONFIRMED); }
            }
            @Override public void failure(RoomRepository.Problem error) { fail(token, error, State.SAVE_ERROR); }
        });
    }

    private void fail(int token, RoomRepository.Problem error, State next) {
        if (token != generation) { return; }
        problem = error;
        set(error == RoomRepository.Problem.AUTH ? State.AUTH : next);
    }

    private void set(State next) {
        state = next;
        changes.setValue(changes.getValue() + 1);
    }

    @Override protected void onCleared() { generation++; }
}
