package com.jiran.app.ui.messages;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.ConnectionGateway;
import com.jiran.app.data.RequestsRepository;
import com.jiran.app.domain.request.ConnectionRequest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.LongSupplier;

/**
 * FR3.3 Requests inbox. Accepting saves the decision, then asks the Worker for the Connection (ADR-0007);
 * declining only closes the request. One request is decided at a time.
 */
public final class MessagesViewModel extends ViewModel {
    public enum State { LOADING, READY, LOAD_ERROR, AUTH }

    /** What the last decision led to, shown once as a message. */
    public enum Outcome { NONE, ACCEPTED_CHAT_OPEN, ACCEPTED_CHAT_LATER, DECLINED, FAILED, CHANGED }

    private final RequestsRepository repository;
    private final ConnectionGateway gateway;
    private final LongSupplier clock;
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private List<ConnectionRequest> received = Collections.emptyList();
    private List<ConnectionRequest> sent = Collections.emptyList();
    private State state = State.LOADING;
    private String deciding;
    private Outcome outcome = Outcome.NONE;
    private String openChatId;

    public MessagesViewModel(RequestsRepository repository, ConnectionGateway gateway, LongSupplier clock) {
        this.repository = repository;
        this.gateway = gateway;
        this.clock = clock;
        reload();
    }

    public LiveData<Integer> changes() { return changes; }
    public State state() { return state; }
    public long now() { return clock.getAsLong(); }
    public String deciding() { return deciding; }
    public String openChatId() { return openChatId; }

    /** Received requests still waiting for an answer, newest first. */
    public List<ConnectionRequest> received() {
        List<ConnectionRequest> pending = new ArrayList<>();
        for (ConnectionRequest request : received) {
            if (request.canDecide(now())) { pending.add(request); }
        }
        pending.sort((a, b) -> Long.compare(b.createdAtMillis, a.createdAtMillis));
        return pending;
    }

    /** Requests this student sent, newest first, with their effective status. */
    public List<ConnectionRequest> sent() {
        List<ConnectionRequest> all = new ArrayList<>(sent);
        all.sort((a, b) -> Long.compare(b.createdAtMillis, a.createdAtMillis));
        return all;
    }

    public ConnectionRequest find(String id) {
        for (ConnectionRequest request : received) {
            if (request.id.equals(id)) { return request; }
        }
        for (ConnectionRequest request : sent) {
            if (request.id.equals(id)) { return request; }
        }
        return null;
    }

    /** Reads the last outcome and clears it, so a message shows once. */
    public Outcome takeOutcome() {
        Outcome value = outcome;
        outcome = Outcome.NONE;
        return value;
    }

    public void reload() {
        state = State.LOADING;
        changed();
        repository.load(new RequestsRepository.Callback<RequestsRepository.Inbox>() {
            @Override public void success(RequestsRepository.Inbox value) {
                received = value.received;
                sent = value.sent;
                state = State.READY;
                changed();
            }
            @Override public void failure(RequestsRepository.Problem problem) {
                state = problem == RequestsRepository.Problem.SIGN_IN_REQUIRED ? State.AUTH : State.LOAD_ERROR;
                changed();
            }
        });
    }

    public void accept(String id) { decide(id, true); }

    public void decline(String id) { decide(id, false); }

    private void decide(String id, boolean accept) {
        ConnectionRequest request = find(id);
        if (state != State.READY || deciding != null || request == null || !request.canDecide(now())) { return; }
        deciding = id;
        changed();
        repository.decide(request, accept, new RequestsRepository.Callback<Void>() {
            @Override public void success(Void ignored) {
                if (!accept) {
                    finish(Outcome.DECLINED, null);
                    return;
                }
                gateway.connect(request, new ConnectionGateway.Callback() {
                    @Override public void connected(String chatId) { finish(Outcome.ACCEPTED_CHAT_OPEN, chatId); }
                    @Override public void unavailable() { finish(Outcome.ACCEPTED_CHAT_LATER, null); }
                    @Override public void failed() { finish(Outcome.ACCEPTED_CHAT_LATER, null); }
                });
            }
            @Override public void failure(RequestsRepository.Problem problem) {
                if (problem == RequestsRepository.Problem.SIGN_IN_REQUIRED) {
                    deciding = null;
                    state = State.AUTH;
                    changed();
                    return;
                }
                deciding = null;
                if (problem == RequestsRepository.Problem.CHANGED || problem == RequestsRepository.Problem.DENIED) {
                    // The request or its Listing changed (for example the Listing expired): show the fresh list.
                    outcome = Outcome.CHANGED;
                    reload();
                    return;
                }
                outcome = Outcome.FAILED;
                changed();
            }
        });
    }

    private void finish(Outcome result, String chatId) {
        deciding = null;
        outcome = result;
        openChatId = chatId;
        reload();
    }

    private void changed() { changes.setValue(changes.getValue() + 1); }
}
