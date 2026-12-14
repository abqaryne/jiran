package com.jiran.app.ui.match;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.MatchListRepository;
import com.jiran.app.domain.match.MatchCandidate;
import com.jiran.app.domain.match.MatchRanking;
import com.jiran.app.domain.request.RequestMessage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * E6.4 Housemates list, Match profile and Connect. Shared by the list, the profile and the Connect sheet
 * (activity scope), so a request sent from the profile shows on the list at once. The score is read, never computed.
 */
public final class MatchListViewModel extends ViewModel {
    public enum State { LOADING, LIST, EMPTY, ERROR, AUTH }
    public enum Notice { NONE, SENT, PASSED, FAILED, CHANGED }

    private final MatchListRepository repository;
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private State state = State.LOADING;
    private MatchRanking.Filter filter = MatchRanking.Filter.ALL;
    private List<MatchCandidate> all = Collections.emptyList();
    private String myFaculty = "";
    private Notice notice = Notice.NONE;
    /** Match IDs with a write in flight, so a double tap sends nothing twice. */
    private final List<String> busy = new ArrayList<>();

    public MatchListViewModel(MatchListRepository repository) {
        this.repository = repository;
    }

    public LiveData<Integer> changes() { return changes; }
    public State state() { return state; }
    public MatchRanking.Filter filter() { return filter; }

    public List<MatchCandidate> visible() { return MatchRanking.visible(all, filter, myFaculty); }

    /** Empty for the chosen filter while other Matches exist (the "All" chip brings them back). */
    public boolean filteredOut() {
        return state == State.LIST && visible().isEmpty();
    }

    public boolean busy(String matchId) { return busy.contains(matchId); }

    public MatchCandidate find(String matchId) {
        for (MatchCandidate candidate : all) {
            if (candidate.matchId.equals(matchId)) { return candidate; }
        }
        return null;
    }

    public Notice takeNotice() {
        Notice value = notice;
        notice = Notice.NONE;
        return value;
    }

    public void load() {
        state = State.LOADING;
        changed();
        repository.load(new MatchListRepository.Callback<MatchListRepository.Loaded>() {
            @Override public void success(MatchListRepository.Loaded value) {
                all = value.matches;
                myFaculty = value.myFaculty;
                boolean any = !MatchRanking.visible(all, MatchRanking.Filter.ALL, myFaculty).isEmpty();
                state = any ? State.LIST : State.EMPTY;
                changed();
            }
            @Override public void failure(MatchListRepository.Problem problem) {
                state = problem == MatchListRepository.Problem.SIGN_IN_REQUIRED ? State.AUTH : State.ERROR;
                changed();
            }
        });
    }

    public void filter(MatchRanking.Filter value) {
        if (value == null || value == filter) { return; }
        filter = value;
        changed();
    }

    /** Sends a request with a 1 to 300 character message. Returns false when nothing was sent. */
    public boolean connect(String matchId, String message) {
        MatchCandidate match = find(matchId);
        if (match == null || !match.canConnect() || !RequestMessage.valid(message) || busy.contains(matchId)) {
            return false;
        }
        busy.add(matchId);
        changed();
        repository.connect(match, RequestMessage.clean(message), new MatchListRepository.Callback<Void>() {
            @Override public void success(Void ignored) { done(match, MatchCandidate.Side.REQUESTED, Notice.SENT); }
            @Override public void failure(MatchListRepository.Problem problem) { failed(matchId, problem); }
        });
        return true;
    }

    public void pass(String matchId) {
        MatchCandidate match = find(matchId);
        if (match == null || !match.canPass() || busy.contains(matchId)) { return; }
        busy.add(matchId);
        changed();
        repository.pass(match, new MatchListRepository.Callback<Void>() {
            @Override public void success(Void ignored) { done(match, MatchCandidate.Side.REJECTED, Notice.PASSED); }
            @Override public void failure(MatchListRepository.Problem problem) { failed(matchId, problem); }
        });
    }

    private void done(MatchCandidate match, MatchCandidate.Side side, Notice result) {
        busy.remove(match.matchId);
        List<MatchCandidate> next = new ArrayList<>();
        for (MatchCandidate candidate : all) {
            next.add(candidate.matchId.equals(match.matchId) ? candidate.withMine(side) : candidate);
        }
        all = next;
        notice = result;
        if (MatchRanking.visible(all, MatchRanking.Filter.ALL, myFaculty).isEmpty()) { state = State.EMPTY; }
        changed();
    }

    private void failed(String matchId, MatchListRepository.Problem problem) {
        busy.remove(matchId);
        if (problem == MatchListRepository.Problem.SIGN_IN_REQUIRED) {
            state = State.AUTH;
            changed();
        } else if (problem == MatchListRepository.Problem.NETWORK) {
            notice = Notice.FAILED;
            changed();
        } else {
            // The other student acted first (passed, or sent their own request): show the Match as it is now.
            notice = Notice.CHANGED;
            load();
        }
    }

    private void changed() { changes.setValue(changes.getValue() + 1); }
}
