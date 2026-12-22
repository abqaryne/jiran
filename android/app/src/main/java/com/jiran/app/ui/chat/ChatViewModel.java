package com.jiran.app.ui.chat;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.ChatPhotoGateway;
import com.jiran.app.data.ChatRepository;
import com.jiran.app.domain.chat.ChatDraft;
import com.jiran.app.domain.chat.ChatMessage;
import com.jiran.app.domain.chat.ChatText;
import com.jiran.app.domain.chat.Viewing;
import java.util.Collections;
import java.util.List;
import java.util.function.LongSupplier;

/**
 * E5.2 one chat (FR3.3): opens the chat of a Connection, listens to its messages from both sides, sends text,
 * photos and viewing proposals, and confirms a proposal. One write at a time.
 */
public final class ChatViewModel extends ViewModel {
    public enum State { LOADING, READY, ERROR, GONE, AUTH }

    /** Shown once as a message. */
    public enum Notice { NONE, FAILED, PHOTO_UNAVAILABLE, PHOTO_FAILED, PAST_TIME, CLOSED }

    private final ChatRepository repository;
    private final ChatPhotoGateway photos;
    private final LongSupplier clock;
    private final String chatId;
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private ChatRepository.Chat chat;
    private ChatRepository.Registration registration;
    private List<ChatMessage> messages = Collections.emptyList();
    private State state = State.LOADING;
    private Notice notice = Notice.NONE;
    private boolean sending;

    public ChatViewModel(String chatId, ChatRepository repository, ChatPhotoGateway photos, LongSupplier clock) {
        this.chatId = chatId;
        this.repository = repository;
        this.photos = photos;
        this.clock = clock;
        reload();
    }

    public LiveData<Integer> changes() { return changes; }
    public State state() { return state; }
    public ChatRepository.Chat chat() { return chat; }
    public List<ChatMessage> messages() { return messages; }
    public boolean sending() { return sending; }
    public long now() { return clock.getAsLong(); }
    public String me() { return repository.me(); }

    /** The chat accepts new messages: loaded, the Connection is active, and nothing is being sent. */
    public boolean canWrite() { return state == State.READY && chat != null && chat.active && !sending; }

    public Notice takeNotice() {
        Notice value = notice;
        notice = Notice.NONE;
        return value;
    }

    public void reload() {
        stopListening();
        state = State.LOADING;
        changed();
        repository.open(chatId, new ChatRepository.Callback<ChatRepository.Chat>() {
            @Override public void success(ChatRepository.Chat value) {
                chat = value;
                registration = repository.listen(chatId, new ChatRepository.Listener() {
                    @Override public void messages(List<ChatMessage> list) {
                        messages = Collections.unmodifiableList(list);
                        state = State.READY;
                        changed();
                    }
                    @Override public void failure(ChatRepository.Problem problem) { fail(problem); }
                });
            }
            @Override public void failure(ChatRepository.Problem problem) { fail(problem); }
        });
    }

    private void fail(ChatRepository.Problem problem) {
        stopListening();
        state = problem == ChatRepository.Problem.SIGN_IN_REQUIRED ? State.AUTH
                : problem == ChatRepository.Problem.DENIED ? State.GONE : State.ERROR;
        changed();
    }

    public boolean sendText(String text) {
        if (!ChatText.valid(text) || !canWrite()) { return false; }
        send(ChatDraft.text(text));
        return true;
    }

    /** A new proposal, or a change of {@code replyTo}. False when the time is not later than now. */
    public boolean propose(long atMillis, String replyTo) {
        if (!Viewing.allowed(atMillis, now())) {
            notice = Notice.PAST_TIME;
            changed();
            return false;
        }
        if (!canWrite()) { return false; }
        send(ChatDraft.viewing(atMillis, replyTo));
        return true;
    }

    public void confirm(String proposalId) {
        ChatMessage proposal = find(proposalId);
        if (proposal == null || proposal.kind != ChatMessage.Kind.VIEWING || !canWrite()
                || !Viewing.canAnswer(proposal, messages, me(), now())) { return; }
        send(ChatDraft.accept(proposalId));
    }

    /** Whether this student can confirm or change the proposal now. */
    public boolean canAnswer(ChatMessage proposal) {
        return chat != null && chat.active && Viewing.canAnswer(proposal, messages, me(), now());
    }

    public Viewing.Status status(ChatMessage proposal) { return Viewing.status(proposal, messages, now()); }

    public void sendPhoto(byte[] jpeg) {
        if (!canWrite()) { return; }
        if (jpeg == null) {
            notice = Notice.PHOTO_FAILED;
            changed();
            return;
        }
        sending = true;
        changed();
        photos.upload(chatId, jpeg, new ChatPhotoGateway.Callback() {
            @Override public void uploaded(String url) {
                sending = false;
                send(ChatDraft.photo(url));
            }
            @Override public void unavailable() { photoDone(Notice.PHOTO_UNAVAILABLE); }
            @Override public void failed() { photoDone(Notice.PHOTO_FAILED); }
        });
    }

    private void photoDone(Notice result) {
        sending = false;
        notice = result;
        changed();
    }

    public ChatMessage find(String id) {
        for (ChatMessage message : messages) {
            if (message.id.equals(id)) { return message; }
        }
        return null;
    }

    private void send(ChatDraft draft) {
        sending = true;
        changed();
        repository.send(chatId, draft, new ChatRepository.Callback<Void>() {
            @Override public void success(Void ignored) {
                sending = false;
                changed();
            }
            @Override public void failure(ChatRepository.Problem problem) {
                sending = false;
                if (problem == ChatRepository.Problem.SIGN_IN_REQUIRED) {
                    fail(problem);
                    return;
                }
                if (problem == ChatRepository.Problem.DENIED) {
                    // The Connection ended or the proposal changed meanwhile: read the chat again.
                    notice = Notice.CLOSED;
                    reload();
                    return;
                }
                notice = Notice.FAILED;
                changed();
            }
        });
    }

    private void stopListening() {
        if (registration != null) {
            registration.remove();
            registration = null;
        }
    }

    @Override protected void onCleared() { stopListening(); }

    private void changed() { changes.setValue(changes.getValue() + 1); }
}
