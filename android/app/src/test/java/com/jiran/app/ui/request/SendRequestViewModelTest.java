package com.jiran.app.ui.request;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.SendRequestRepository;
import org.junit.Rule;
import org.junit.Test;

public final class SendRequestViewModelTest {
    @Rule public InstantTaskExecutorRule instant = new InstantTaskExecutorRule();

    private static final class Fake implements SendRequestRepository {
        Callback<String> load;
        Callback<Void> send;
        Callback<Void> cancel;
        String sentMessage;
        String sentHost;
        int sends;
        @Override public void load(String listingId, Callback<String> callback) { load = callback; }
        @Override public void send(String listingId, String hostUid, String message, Callback<Void> callback) {
            sentMessage = message;
            sentHost = hostUid;
            sends++;
            send = callback;
        }
        @Override public void cancel(String listingId, Callback<Void> callback) { cancel = callback; }
    }

    private final Fake repository = new Fake();

    private SendRequestViewModel model(String existing) {
        SendRequestViewModel model = new SendRequestViewModel(repository, "listing", "host", true);
        repository.load.success(existing);
        return model;
    }

    @Test public void sendNeedsAMessageAndSavesItTidied() {
        SendRequestViewModel model = model(null);
        assertEquals(SendRequestViewModel.State.COMPOSE, model.state());
        assertFalse(model.canSend());
        model.send();
        assertEquals(0, repository.sends);
        model.quickReply("Is it still available?");
        model.message("  Is it   still available?  ");
        model.send();
        assertEquals("Is it still available?", repository.sentMessage);
        assertEquals("host", repository.sentHost);
        repository.send.success(null);
        assertEquals(SendRequestViewModel.State.PENDING, model.state());
        assertEquals(SendRequestViewModel.Notice.SENT, model.takeNotice());
    }

    @Test public void oneRequestPerListingAndAPendingOneCanBeCancelled() {
        SendRequestViewModel pending = model("pending");
        assertEquals(SendRequestViewModel.State.PENDING, pending.state());
        pending.message("another");
        pending.send();
        assertEquals(0, repository.sends);
        pending.cancel();
        repository.cancel.success(null);
        assertEquals(SendRequestViewModel.State.CLOSED_REQUEST, pending.state());
        assertEquals("cancelled", pending.storedStatus());
        SendRequestViewModel declined = model("rejected");
        assertEquals(SendRequestViewModel.State.CLOSED_REQUEST, declined.state());
    }

    @Test public void noVacantRoomMeansNoRequestAndNoRead() {
        SendRequestViewModel model = new SendRequestViewModel(repository, "listing", "host", false);
        assertEquals(SendRequestViewModel.State.NO_ROOMS, model.state());
        assertEquals(null, repository.load);
        assertFalse(model.canSend());
    }

    @Test public void deniedSendSaysTheListingIsNotTakingRequestsAndKeepsTheMessage() {
        SendRequestViewModel model = model(null);
        model.message("Hello");
        model.send();
        repository.send.failure(SendRequestRepository.Problem.NOT_ACCEPTING);
        assertEquals(SendRequestViewModel.State.COMPOSE, model.state());
        assertEquals("Hello", model.message());
        assertEquals(SendRequestViewModel.Notice.NOT_ACCEPTING, model.takeNotice());
        assertTrue(model.canSend());
    }

    @Test public void signedOutLeaves() {
        SendRequestViewModel model = new SendRequestViewModel(repository, "listing", "host", true);
        repository.load.failure(SendRequestRepository.Problem.SIGN_IN_REQUIRED);
        assertEquals(SendRequestViewModel.State.AUTH, model.state());
    }
}
