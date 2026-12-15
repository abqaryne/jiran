package com.jiran.app.ui.chat;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.ChatRepository;
import com.jiran.app.domain.chat.ChatSummary;
import java.util.Collections;
import java.util.List;

/** E5.2 Messages · Chats: every Connection of the student, newest message first. */
public final class ChatListViewModel extends ViewModel {
    public enum State { LOADING, READY, ERROR, AUTH }

    private final ChatRepository repository;
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private List<ChatSummary> chats = Collections.emptyList();
    private State state = State.LOADING;

    public ChatListViewModel(ChatRepository repository) {
        this.repository = repository;
        reload();
    }

    public LiveData<Integer> changes() { return changes; }
    public State state() { return state; }
    public List<ChatSummary> chats() { return chats; }
    public String me() { return repository.me(); }

    public void reload() {
        state = State.LOADING;
        changed();
        repository.chats(new ChatRepository.Callback<List<ChatSummary>>() {
            @Override public void success(List<ChatSummary> value) {
                chats = Collections.unmodifiableList(value);
                state = State.READY;
                changed();
            }
            @Override public void failure(ChatRepository.Problem problem) {
                state = problem == ChatRepository.Problem.SIGN_IN_REQUIRED ? State.AUTH : State.ERROR;
                changed();
            }
        });
    }

    private void changed() { changes.setValue(changes.getValue() + 1); }
}
