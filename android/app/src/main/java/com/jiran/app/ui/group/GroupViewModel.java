package com.jiran.app.ui.group;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.data.GroupRepository.Callback;
import com.jiran.app.data.GroupRepository.Loaded;
import com.jiran.app.data.GroupRepository.Problem;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.TargetUnit;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * E9.2: one model for every Group screen. It shows only what the repository confirmed: a refused change keeps the old
 * Group on screen and leaves a problem for one message. One change runs at a time, so a double tap does nothing.
 */
public final class GroupViewModel extends ViewModel {
    public enum State { LOADING, READY, ERROR, UNAVAILABLE, AUTH }

    private final GroupRepository repository;
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private State state = State.LOADING;
    private Loaded data;
    private List<TargetUnit> units = Collections.emptyList();
    private Problem problem;
    private boolean busy;
    private int generation;

    public GroupViewModel(GroupRepository repository) { this.repository = repository; }

    public LiveData<Integer> changes() { return changes; }
    public State state() { return state; }
    public Loaded data() { return data; }
    public List<TargetUnit> units() { return units; }
    public boolean busy() { return busy; }
    public boolean sample() { return repository.sample(); }

    public void load() {
        if (busy) { return; }
        int token = ++generation;
        if (data == null) { state = State.LOADING; }
        repository.load(new Callback<Loaded>() {
            @Override public void success(Loaded value) {
                if (token != generation) { return; }
                data = value;
                state = State.READY;
                changed();
            }
            @Override public void failure(Problem error) {
                if (token != generation) { return; }
                state = error == Problem.UNAVAILABLE ? State.UNAVAILABLE : error == Problem.AUTH ? State.AUTH
                        : data == null ? State.ERROR : State.READY;
                changed();
            }
        });
        changed();
    }

    public void loadUnits() {
        repository.units(new Callback<List<TargetUnit>>() {
            @Override public void success(List<TargetUnit> value) {
                units = value;
                changed();
            }
            @Override public void failure(Problem error) {
                problem = error;
                changed();
            }
        });
    }

    public void create(String name, int max, Runnable done) { change(back -> repository.create(name, max, back), done); }
    public void newCode() { change(repository::newCode, null); }
    public void join(String code, Runnable done) { change(back -> repository.requestToJoin(code, back), done); }
    public void anotherCode() { change(repository::anotherCode, null); }
    public void invite(String uid) { change(back -> repository.invite(uid, back), null); }
    public void answer(String uid, boolean accept) { change(back -> repository.answer(uid, accept, back), null); }
    public void leave(Runnable done) { change(repository::leave, done); }
    public void startHousehold(Runnable done) { change(repository::startHousehold, done); }

    public void save(RentGroup next) { save(next, null); }

    public void save(RentGroup next, Runnable done) {
        if (next == data.group) { return; }
        change(back -> repository.save(next, back), done);
    }

    private void change(Consumer<Callback<Loaded>> call, Runnable done) {
        if (busy) { return; }
        busy = true;
        problem = null;
        int token = ++generation;
        changed();
        call.accept(new Callback<Loaded>() {
            @Override public void success(Loaded value) {
                if (token != generation) { return; }
                busy = false;
                data = value;
                state = State.READY;
                changed();
                if (done != null) { done.run(); }
            }
            @Override public void failure(Problem error) {
                if (token != generation) { return; }
                busy = false;
                problem = error;
                if (error == Problem.AUTH) { state = State.AUTH; }
                changed();
                // The Group on screen is old, so show the new one under the message.
                if (error == Problem.CHANGED) { load(); }
            }
        });
    }

    /** The last refused change, once. */
    public Problem takeProblem() {
        Problem taken = problem;
        problem = null;
        return taken;
    }

    private void changed() { changes.setValue(changes.getValue() + 1); }

    @Override protected void onCleared() { generation++; }
}
