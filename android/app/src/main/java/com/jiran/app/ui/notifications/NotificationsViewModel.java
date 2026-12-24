package com.jiran.app.ui.notifications;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.NotificationsRepository;
import com.jiran.app.domain.notification.AppNotification;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** E5.4: the latest notifications, live while the app is open, and marking one as read. */
public final class NotificationsViewModel extends ViewModel {
    public enum State { LOADING, READY, ERROR, AUTH }

    private static final int LIMIT = 50;
    private final NotificationsRepository repository;
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private NotificationsRepository.ListenerHandle handle;
    private State state = State.LOADING;
    private List<AppNotification> items = Collections.emptyList();
    private int generation;

    public NotificationsViewModel(NotificationsRepository repository) {
        this.repository = repository;
        load();
    }

    public LiveData<Integer> changes() { return changes; }

    public State state() { return state; }

    /** Newest first. */
    public List<AppNotification> items() { return items; }

    public boolean hasUnread() {
        for (AppNotification item : items) {
            if (!item.read) { return true; }
        }
        return false;
    }

    public void load() {
        int mine = ++generation;
        stop();
        state = State.LOADING;
        changed();
        handle = repository.observeLatest(LIMIT, new NotificationsRepository.Callback<List<AppNotification>>() {
            @Override public void success(List<AppNotification> value) {
                if (mine != generation) { return; }
                items = new ArrayList<>(value);
                items.sort((a, b) -> Long.compare(b.createdAtMillis, a.createdAtMillis));
                state = State.READY;
                changed();
            }

            @Override public void failure(NotificationsRepository.Problem problem) {
                if (mine != generation) { return; }
                state = problem == NotificationsRepository.Problem.SIGN_IN_REQUIRED ? State.AUTH : State.ERROR;
                changed();
            }
        });
    }

    /** Shown as read at once. If saving fails it is unread again; opening the target never waits for it. */
    public void markAsRead(AppNotification item) {
        if (item.read) { return; }
        replace(item.markRead());
        repository.markAsRead(item.id, new NotificationsRepository.Callback<Void>() {
            @Override public void success(Void ignored) { }

            @Override public void failure(NotificationsRepository.Problem problem) { replace(item); }
        });
    }

    private void replace(AppNotification next) {
        List<AppNotification> changed = new ArrayList<>(items);
        changed.replaceAll(old -> old.id.equals(next.id) ? next : old);
        items = changed;
        changed();
    }

    private void stop() {
        if (handle != null) {
            handle.remove();
            handle = null;
        }
    }

    private void changed() { changes.setValue(changes.getValue() + 1); }

    @Override protected void onCleared() {
        generation++;
        stop();
    }
}
