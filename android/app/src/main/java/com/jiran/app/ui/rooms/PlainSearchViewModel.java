package com.jiran.app.ui.rooms;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.SearchRequestRepository;
import com.jiran.app.domain.rooms.RequestLanguage;
import com.jiran.app.domain.rooms.RoomFilter;
import com.jiran.app.domain.rooms.SearchReading;
import java.util.Collections;
import java.util.List;

/**
 * E3.5 (FR6.1): the typed request, what the AI understood, and the student's changes to it. It holds a draft only and
 * never touches the room results: the screen passes {@link #draft} to {@link RoomsViewModel#applyFilter} after the
 * student presses "Show rooms".
 */
public final class PlainSearchViewModel extends ViewModel {
    /** The limit of parseSearchRequest. */
    public static final int MAX_LENGTH = 300;

    /**
     * READY: nothing read yet. UNDERSTOOD: filters to check. NOTHING: an answer without any filter.
     * UNAVAILABLE and SIGN_IN: no AI answer, so the student picks filters by hand.
     */
    public enum State { READY, READING, UNDERSTOOD, NOTHING, UNAVAILABLE, SIGN_IN }

    private final SearchRequestRepository repository;
    private final MutableLiveData<State> state = new MutableLiveData<>(State.READY);
    private String text = "";
    private RoomFilter draft = RoomFilter.empty();
    private List<String> unmatched = Collections.emptyList();

    public PlainSearchViewModel(SearchRequestRepository repository) {
        this.repository = repository;
    }

    /** Also fires when the draft changes. */
    public LiveData<State> state() {
        return state;
    }

    public String text() {
        return text;
    }

    /** The filters shown now: the AI's reading with the student's changes, or the student's own picks without AI. */
    public RoomFilter draft() {
        return draft;
    }

    public List<String> unmatched() {
        return unmatched;
    }

    public void type(String value) {
        text = value == null ? "" : value;
    }

    public boolean canRead() {
        String request = text.trim();
        return state.getValue() != State.READING && !request.isEmpty() && request.length() <= MAX_LENGTH;
    }

    /** Sends the request once. The typed text stays, also after a failure. */
    public void read() {
        if (!canRead()) {
            return;
        }
        draft = RoomFilter.empty();
        unmatched = Collections.emptyList();
        state.setValue(State.READING);
        String request = text.trim();
        repository.read(request, RequestLanguage.of(request), new SearchRequestRepository.Callback() {
            @Override public void understood(SearchReading reading) {
                draft = reading.filter;
                unmatched = reading.unmatched;
                state.setValue(draft.isEmpty() ? State.NOTHING : State.UNDERSTOOD);
            }

            @Override public void failed(SearchRequestRepository.Problem problem) {
                state.setValue(problem == SearchRequestRepository.Problem.SIGN_IN ? State.SIGN_IN : State.UNAVAILABLE);
            }
        });
    }

    /** The student changed the draft. */
    public void change(@Nullable RoomFilter filter) {
        draft = filter == null ? RoomFilter.empty() : filter;
        state.setValue(state.getValue());
    }

    /**
     * The same amount as minimum and maximum hides almost every room. The AI sometimes reads one budget as both
     * (docs/research/ai-evaluation.md), so the screen points it out.
     */
    public boolean hasSingleAmountBudget() {
        return draft.minBudgetSen != null && draft.minBudgetSen.equals(draft.maxBudgetSen);
    }
}
