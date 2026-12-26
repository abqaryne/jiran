package com.jiran.app.ui.evaluate;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.CommuteSummary;
import com.jiran.app.data.UnitEvaluationRepository;
import com.jiran.app.data.UnitEvaluationRepository.Callback;
import com.jiran.app.data.UnitEvaluationRepository.Loaded;
import com.jiran.app.data.UnitEvaluationRepository.Problem;
import com.jiran.app.domain.group.TargetUnit;
import com.jiran.app.domain.unit.UnitEvaluation;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** E9.1: Evaluations next to the Group data. A refused save keeps the confirmed Evaluation on screen. */
public final class EvaluationViewModel extends ViewModel {
    private final UnitEvaluationRepository repository;
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private Loaded data;
    /** The student's own estimates by Unit ID. An estimate that is loading or failed is missing. */
    private final Map<String, CommuteSummary> commutes = new HashMap<>();
    private final Set<String> asked = new HashSet<>();
    private final Set<String> waiting = new HashSet<>();
    private boolean failed;
    private boolean saveFailed;
    private boolean busy;
    private int generation;

    public EvaluationViewModel(UnitEvaluationRepository repository) { this.repository = repository; }

    public LiveData<Integer> changes() { return changes; }
    public Loaded data() { return data; }
    /** True when the first load failed, so there is nothing to show. */
    public boolean failed() { return failed && data == null; }
    public boolean busy() { return busy; }

    public void load() {
        if (busy) { return; }
        run(repository::load, null, false);
    }

    public void save(UnitEvaluation unit) {
        if (busy) { return; }
        run(back -> repository.save(unit, back), null, true);
    }

    public void compare(String id, TargetUnit listing, boolean add) { compare(id, listing, add, null); }

    public void compare(String id, TargetUnit listing, boolean add, Runnable done) {
        if (busy) { return; }
        run(back -> repository.compare(id, listing, add, back), done, true);
    }

    private void run(Consumer<Callback<Loaded>> call, Runnable done, boolean change) {
        int token = ++generation;
        busy = change;
        failed = false;
        changed();
        call.accept(new Callback<Loaded>() {
            @Override public void success(Loaded value) {
                if (token != generation) { return; }
                busy = false;
                data = value.withMine(commutes);
                changed();
                if (done != null) { done.run(); }
            }
            @Override public void failure(Problem problem) {
                if (token != generation) { return; }
                busy = false;
                failed = true;
                saveFailed = change;
                changed();
            }
        });
    }

    /** Asks once per screen for the student's commute from an Evaluation that is shown. */
    public void loadCommute(String id) {
        if (data == null || data.commute(id, data.myUid) != null || !asked.add(id)) { return; }
        waiting.add(id);
        repository.commute(id, new Callback<CommuteSummary>() {
            @Override public void success(CommuteSummary value) {
                commutes.put(id, value);
                data = data.withMine(commutes);
                finished();
            }
            @Override public void failure(Problem problem) { finished(); }
            private void finished() {
                waiting.remove(id);
                changed();
            }
        });
    }

    public boolean commuteLoading(String id) { return waiting.contains(id); }

    public void create(UnitEvaluation unit, Consumer<String> done) {
        if (busy) { return; }
        busy = true;
        int token = ++generation;
        changed();
        repository.create(unit, new Callback<String>() {
            @Override public void success(String id) {
                if (token != generation) { return; }
                busy = false;
                changed();
                done.accept(id);
            }
            @Override public void failure(Problem problem) {
                if (token != generation) { return; }
                busy = false;
                saveFailed = true;
                changed();
            }
        });
    }

    /** True once after a refused save. */
    public boolean takeSaveFailed() {
        boolean taken = saveFailed;
        saveFailed = false;
        return taken;
    }

    private void changed() { changes.setValue(changes.getValue() + 1); }

    @Override protected void onCleared() { generation++; }
}
