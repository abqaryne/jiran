package com.jiran.app.ui.messages;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.ConnectionGateway;
import com.jiran.app.data.RequestsRepository;
import com.jiran.app.domain.request.ConnectionRequest;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Rule;
import org.junit.Test;

public final class MessagesViewModelTest {
    @Rule public InstantTaskExecutorRule instant = new InstantTaskExecutorRule();

    private static final class Fake implements RequestsRepository {
        Callback<Inbox> load;
        Callback<Void> decide;
        ConnectionRequest decided;
        Boolean accepted;
        int decisions;
        @Override public void load(Callback<Inbox> callback) { load = callback; }
        @Override public void decide(ConnectionRequest request, boolean accept, Callback<Void> callback) {
            decided = request;
            accepted = accept;
            decisions++;
            decide = callback;
        }
    }

    private static final class Gateway implements ConnectionGateway {
        int calls;
        String chatId;
        @Override public void connect(ConnectionRequest request, Callback callback) {
            calls++;
            if (chatId == null) {
                callback.unavailable();
            } else {
                callback.connected(chatId);
            }
        }
    }

    private final Fake repository = new Fake();
    private final Gateway gateway = new Gateway();
    private long now = 1000;

    private static ConnectionRequest received(String id, ConnectionRequest.Source source, long created) {
        return new ConnectionRequest(id, source, ConnectionRequest.Direction.RECEIVED, "u-" + id, "SA", "FSKTM", 2,
                null, null, null, null, "Hi", ConnectionRequest.Status.PENDING, created);
    }

    private MessagesViewModel loaded(ConnectionRequest... requests) {
        MessagesViewModel model = new MessagesViewModel(repository, gateway, () -> now);
        repository.load.success(new RequestsRepository.Inbox(Arrays.asList(requests), Collections.emptyList()));
        return model;
    }

    @Test public void acceptSavesThenAsksForTheConnectionForBothSources() {
        for (ConnectionRequest.Source source : ConnectionRequest.Source.values()) {
            MessagesViewModel model = loaded(received("a", source, 900));
            model.accept("a");
            assertEquals(Boolean.TRUE, repository.accepted);
            repository.decide.success(null);
            repository.load.success(new RequestsRepository.Inbox(Collections.emptyList(), Collections.emptyList()));
            assertEquals(MessagesViewModel.Outcome.ACCEPTED_CHAT_LATER, model.takeOutcome());
            assertEquals(MessagesViewModel.Outcome.NONE, model.takeOutcome());
        }
        assertEquals(2, gateway.calls);
    }

    @Test public void declineNeverAsksForAConnection() {
        MessagesViewModel model = loaded(received("d", ConnectionRequest.Source.LISTING, 900));
        model.decline("d");
        assertEquals(Boolean.FALSE, repository.accepted);
        repository.decide.success(null);
        assertEquals(0, gateway.calls);
        assertEquals(MessagesViewModel.Outcome.DECLINED, model.takeOutcome());
    }

    @Test public void oneDecisionAtATimeAndExpiredRequestsCannotBeDecided() {
        MessagesViewModel model = loaded(received("a", ConnectionRequest.Source.LISTING, 900),
                received("b", ConnectionRequest.Source.LISTING, 900),
                received("old", ConnectionRequest.Source.LISTING, now - ConnectionRequest.EXPIRY_MILLIS));
        assertEquals(2, model.received().size());
        model.accept("a");
        model.accept("b");
        model.accept("old");
        assertEquals(1, repository.decisions);
    }

    @Test public void changedRequestReloadsAndNetworkFailureKeepsTheList() {
        MessagesViewModel model = loaded(received("a", ConnectionRequest.Source.LISTING, 900));
        model.accept("a");
        repository.decide.failure(RequestsRepository.Problem.NETWORK);
        assertEquals(MessagesViewModel.Outcome.FAILED, model.takeOutcome());
        assertNull(model.deciding());
        assertEquals(1, model.received().size());
        model.accept("a");
        repository.decide.failure(RequestsRepository.Problem.CHANGED);
        assertEquals(MessagesViewModel.State.LOADING, model.state());
        assertEquals(MessagesViewModel.Outcome.CHANGED, model.takeOutcome());
    }

    @Test public void connectedGatewayGivesTheChatToOpen() {
        gateway.chatId = "chat-1";
        MessagesViewModel model = loaded(received("a", ConnectionRequest.Source.MATCH, 900));
        model.accept("a");
        repository.decide.success(null);
        assertEquals("chat-1", model.openChatId());
        assertEquals(MessagesViewModel.Outcome.ACCEPTED_CHAT_OPEN, model.takeOutcome());
    }

    @Test public void signedOutLeaves() {
        MessagesViewModel model = new MessagesViewModel(repository, gateway, () -> now);
        repository.load.failure(RequestsRepository.Problem.SIGN_IN_REQUIRED);
        assertEquals(MessagesViewModel.State.AUTH, model.state());
    }
}
