package com.jiran.app.ui.request;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.SendRequestRepository;
import com.jiran.app.domain.request.RequestMessage;

/**
 * E4.3 Send request. One request per Listing: when one exists the sheet shows its status, and a pending one
 * can be cancelled. A Listing with no vacant Room cannot receive requests.
 */
public final class SendRequestViewModel extends ViewModel {
    public enum State { LOADING, COMPOSE, SENDING, PENDING, CANCELLING, CLOSED_REQUEST, NO_ROOMS, LOAD_ERROR, AUTH }
    public enum Notice { NONE, SENT, CANCELLED, FAILED, NOT_ACCEPTING }

    private final SendRequestRepository repository;
    private final String listingId;
    private final String hostUid;
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private State state;
    private String message = "";
    private String storedStatus;
    private Notice notice = Notice.NONE;

    public SendRequestViewModel(SendRequestRepository repository, String listingId, String hostUid, boolean hasVacantRoom) {
        this.repository = repository;
        this.listingId = listingId;
        this.hostUid = hostUid;
        if (hasVacantRoom) {
            reload();
        } else {
            state = State.NO_ROOMS;
        }
    }

    public LiveData<Integer> changes() { return changes; }
    public State state() { return state; }
    public String message() { return message; }
    public String storedStatus() { return storedStatus; }
    public boolean canSend() { return state == State.COMPOSE && RequestMessage.valid(message); }
    public int remaining() { return RequestMessage.MAX - RequestMessage.clean(message).length(); }

    public Notice takeNotice() {
        Notice value = notice;
        notice = Notice.NONE;
        return value;
    }

    public void reload() {
        state = State.LOADING;
        changed();
        repository.load(listingId, new SendRequestRepository.Callback<String>() {
            @Override public void success(String status) { show(status); }
            @Override public void failure(SendRequestRepository.Problem problem) {
                state = problem == SendRequestRepository.Problem.SIGN_IN_REQUIRED ? State.AUTH : State.LOAD_ERROR;
                changed();
            }
        });
    }

    public void message(String typed) {
        if (state != State.COMPOSE) { return; }
        message = typed == null ? "" : typed;
        changed();
    }

    /** A quick reply replaces the message, as the Figma chips do. */
    public void quickReply(String text) { message(text); }

    public void send() {
        if (!canSend()) { return; }
        state = State.SENDING;
        changed();
        repository.send(listingId, hostUid, RequestMessage.clean(message), new SendRequestRepository.Callback<Void>() {
            @Override public void success(Void ignored) {
                notice = Notice.SENT;
                show("pending");
            }
            @Override public void failure(SendRequestRepository.Problem problem) { failed(problem, State.COMPOSE); }
        });
    }

    public void cancel() {
        if (state != State.PENDING) { return; }
        state = State.CANCELLING;
        changed();
        repository.cancel(listingId, new SendRequestRepository.Callback<Void>() {
            @Override public void success(Void ignored) {
                notice = Notice.CANCELLED;
                show("cancelled");
            }
            @Override public void failure(SendRequestRepository.Problem problem) { failed(problem, State.PENDING); }
        });
    }

    private void failed(SendRequestRepository.Problem problem, State back) {
        if (problem == SendRequestRepository.Problem.SIGN_IN_REQUIRED) {
            state = State.AUTH;
        } else {
            notice = problem == SendRequestRepository.Problem.NETWORK ? Notice.FAILED : Notice.NOT_ACCEPTING;
            state = back;
        }
        changed();
    }

    private void show(String status) {
        storedStatus = status;
        state = status == null ? State.COMPOSE : "pending".equals(status) ? State.PENDING : State.CLOSED_REQUEST;
        changed();
    }

    private void changed() { changes.setValue(changes.getValue() + 1); }
}
