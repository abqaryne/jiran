package com.jiran.app.ui.chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.ChatPhotoGateway;
import com.jiran.app.data.ChatRepository;
import com.jiran.app.domain.chat.ChatDraft;
import com.jiran.app.domain.chat.ChatMessage;
import com.jiran.app.domain.chat.ChatSummary;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;

public final class ChatViewModelTest {
    @Rule public InstantTaskExecutorRule instant = new InstantTaskExecutorRule();

    private static final long NOW = 1_800_000_000_000L;
    private static final long HOUR = 3_600_000L;

    private static final class Fake implements ChatRepository {
        Callback<Chat> open;
        Listener listener;
        Callback<Void> send;
        final List<ChatDraft> sent = new ArrayList<>();
        int opens;
        int removed;
        @Override public String me() { return "me"; }
        @Override public void chats(Callback<List<ChatSummary>> callback) { }
        @Override public void open(String chatId, Callback<Chat> callback) {
            opens++;
            open = callback;
        }
        @Override public Registration listen(String chatId, Listener value) {
            listener = value;
            return () -> removed++;
        }
        @Override public void send(String chatId, ChatDraft draft, Callback<Void> callback) {
            sent.add(draft);
            send = callback;
        }
    }

    private final Fake repository = new Fake();
    private final List<String> uploads = new ArrayList<>();
    private ChatPhotoGateway photos = new ChatPhotoGateway.Unavailable();

    private ChatViewModel ready(boolean active, ChatMessage... messages) {
        ChatViewModel model = new ChatViewModel("a_b", repository, (chatId, jpeg, callback) -> {
            uploads.add(chatId);
            photos.upload(chatId, jpeg, callback);
        }, () -> NOW);
        repository.open.success(new ChatRepository.Chat("a_b", "other", "Aisyah", null, active));
        repository.listener.messages(Arrays.asList(messages));
        return model;
    }

    private static ChatMessage proposal(String id, String sender) {
        return new ChatMessage(id, sender, ChatMessage.Kind.VIEWING, "", null, NOW + 24 * HOUR, null, NOW - HOUR);
    }

    @Test public void opensTheChatThenListens() {
        ChatViewModel model = new ChatViewModel("a_b", repository, photos, () -> NOW);
        assertEquals(ChatViewModel.State.LOADING, model.state());
        repository.open.success(new ChatRepository.Chat("a_b", "other", "Aisyah", null, true));
        assertEquals(ChatViewModel.State.LOADING, model.state());
        repository.listener.messages(Collections.emptyList());
        assertEquals(ChatViewModel.State.READY, model.state());
        assertTrue(model.canWrite());
    }

    @Test public void problemsBecomeStates() {
        ChatViewModel model = new ChatViewModel("a_b", repository, photos, () -> NOW);
        repository.open.failure(ChatRepository.Problem.DENIED);
        assertEquals(ChatViewModel.State.GONE, model.state());
        model.reload();
        repository.open.failure(ChatRepository.Problem.NETWORK);
        assertEquals(ChatViewModel.State.ERROR, model.state());
        model.reload();
        repository.open.failure(ChatRepository.Problem.SIGN_IN_REQUIRED);
        assertEquals(ChatViewModel.State.AUTH, model.state());
    }

    @Test public void sendsTrimmedTextOneAtATime() {
        ChatViewModel model = ready(true);
        assertFalse(model.sendText("   "));
        assertTrue(model.sendText("  Hello  "));
        assertEquals("Hello", repository.sent.get(0).text);
        assertFalse("one write at a time", model.sendText("Again"));
        repository.send.success(null);
        assertTrue(model.sendText("Again"));
    }

    @Test public void anEndedConnectionIsReadOnly() {
        ChatViewModel model = ready(false, proposal("p", "other"));
        assertFalse(model.canWrite());
        assertFalse(model.sendText("Hello"));
        assertFalse(model.canAnswer(model.find("p")));
        model.confirm("p");
        assertTrue(repository.sent.isEmpty());
    }

    @Test public void confirmsOnlyTheOtherPersonsWaitingProposal() {
        ChatViewModel model = ready(true, proposal("mine", "me"), proposal("theirs", "other"));
        model.confirm("mine");
        assertTrue(repository.sent.isEmpty());
        model.confirm("theirs");
        assertEquals(ChatMessage.Kind.VIEWING_ACCEPTED, repository.sent.get(0).kind);
        assertEquals("theirs", repository.sent.get(0).replyTo);
    }

    @Test public void aProposalInThePastIsRefused() {
        ChatViewModel model = ready(true);
        assertFalse(model.propose(NOW - 1, null));
        assertEquals(ChatViewModel.Notice.PAST_TIME, model.takeNotice());
        assertTrue(model.propose(NOW + HOUR, "p"));
        assertEquals(Long.valueOf(NOW + HOUR), repository.sent.get(0).viewingAtMillis);
        assertEquals("p", repository.sent.get(0).replyTo);
    }

    @Test public void failuresShowOnceAndDeniedReloads() {
        ChatViewModel model = ready(true);
        model.sendText("Hello");
        repository.send.failure(ChatRepository.Problem.NETWORK);
        assertEquals(ChatViewModel.Notice.FAILED, model.takeNotice());
        assertEquals(ChatViewModel.Notice.NONE, model.takeNotice());
        model.sendText("Hello");
        repository.send.failure(ChatRepository.Problem.DENIED);
        assertEquals(2, repository.opens);
        assertEquals("the old listener is removed", 1, repository.removed);
        assertEquals(ChatViewModel.Notice.CLOSED, model.takeNotice());
    }

    @Test public void photosWaitForTheUploadService() {
        ChatViewModel model = ready(true);
        model.sendPhoto(null);
        assertEquals(ChatViewModel.Notice.PHOTO_FAILED, model.takeNotice());
        model.sendPhoto(new byte[] {1});
        assertEquals(ChatViewModel.Notice.PHOTO_UNAVAILABLE, model.takeNotice());
        assertTrue(repository.sent.isEmpty());
        photos = (chatId, jpeg, callback) -> callback.uploaded("https://res.cloudinary.com/demo/image/upload/a.jpg");
        model.sendPhoto(new byte[] {1});
        assertEquals(ChatMessage.Kind.PHOTO, repository.sent.get(0).kind);
        assertEquals(Arrays.asList("a_b", "a_b"), uploads);
        assertNull(model.find("missing"));
    }
}
