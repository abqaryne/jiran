package com.jiran.app.ui.rooms;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.RoomDetailsRepository;
import com.jiran.app.domain.rooms.ReportReason;
import com.jiran.app.domain.rooms.RoomDetails;

/** E4.1 Room details state: load, save or unsave, and report the Listing. */
public final class RoomDetailsViewModel extends ViewModel {
    public enum State { LOADING, READY, ERROR, GONE, AUTH }

    public enum Notice { NONE, SAVED, UNSAVED, SAVE_FAILED, REPORT_SENT, REPORT_ALREADY, REPORT_FAILED }

    private final RoomDetailsRepository repository;
    private final String roomId;
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private State state = State.LOADING;
    private RoomDetails details;
    private Notice notice = Notice.NONE;
    private boolean saving;
    private boolean reporting;
    private boolean reported;

    public RoomDetailsViewModel(String roomId, RoomDetailsRepository repository) {
        this.roomId = roomId;
        this.repository = repository;
        load();
    }

    public LiveData<Integer> changes() { return changes; }
    public State state() { return state; }
    public RoomDetails details() { return details; }
    public boolean saving() { return saving; }
    public boolean reporting() { return reporting; }
    public boolean reported() { return reported; }

    public Notice takeNotice() {
        Notice value = notice;
        notice = Notice.NONE;
        return value;
    }

    public void load() {
        state = State.LOADING;
        changed();
        repository.load(roomId, new RoomDetailsRepository.Callback<RoomDetails>() {
            @Override public void success(RoomDetails value) {
                details = value;
                state = State.READY;
                changed();
            }

            @Override public void failure(RoomDetailsRepository.Problem problem) {
                state = problem == RoomDetailsRepository.Problem.AUTH ? State.AUTH
                        : problem == RoomDetailsRepository.Problem.GONE ? State.GONE : State.ERROR;
                changed();
            }
        });
    }

    /** Saves or unsaves at once, and puts the old state back if the write fails. */
    public void toggleSave() {
        if (details == null || saving) { return; }
        boolean target = !details.saved;
        details = details.withSaved(target);
        saving = true;
        changed();
        repository.setSaved(details.roomId, details.listingId, target, new RoomDetailsRepository.Callback<Void>() {
            @Override public void success(Void value) {
                saving = false;
                notice = target ? Notice.SAVED : Notice.UNSAVED;
                changed();
            }

            @Override public void failure(RoomDetailsRepository.Problem problem) {
                saving = false;
                details = details.withSaved(!target);
                notice = Notice.SAVE_FAILED;
                changed();
            }
        });
    }

    /** Sends the report; returns false without sending when the note is too long or a send is running. */
    public boolean report(ReportReason reason, String note) {
        if (details == null || reporting || reason == null || !details.canReport()) { return false; }
        try {
            ReportReason.cleanNote(note);
        } catch (IllegalArgumentException tooLong) {
            return false;
        }
        reporting = true;
        changed();
        repository.reportListing(details.listingId, reason, note, new RoomDetailsRepository.Callback<Void>() {
            @Override public void success(Void value) {
                reporting = false;
                reported = true;
                notice = Notice.REPORT_SENT;
                changed();
            }

            @Override public void failure(RoomDetailsRepository.Problem problem) {
                reporting = false;
                if (problem == RoomDetailsRepository.Problem.ALREADY) {
                    reported = true;
                    notice = Notice.REPORT_ALREADY;
                } else {
                    notice = Notice.REPORT_FAILED;
                }
                changed();
            }
        });
        return true;
    }

    private void changed() {
        Integer value = changes.getValue();
        changes.setValue(value == null ? 1 : value + 1);
    }
}
