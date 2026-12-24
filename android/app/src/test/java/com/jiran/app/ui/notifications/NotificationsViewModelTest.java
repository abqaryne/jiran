package com.jiran.app.ui.notifications;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.R;
import com.jiran.app.data.NotificationsRepository;
import com.jiran.app.domain.notification.AppNotification;
import com.jiran.app.domain.notification.NotificationType;
import java.util.Arrays;
import java.util.List;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

public class NotificationsViewModelTest {
    @Rule public final InstantTaskExecutorRule instant = new InstantTaskExecutorRule();

    private static final class Fake implements NotificationsRepository {
        Callback<List<AppNotification>> latest;
        Callback<Void> read;
        int removed;

        @Override public void listLatest(int limit, Callback<List<AppNotification>> callback) { latest = callback; }

        @Override public ListenerHandle observeLatest(int limit, Callback<List<AppNotification>> callback) {
            latest = callback;
            return () -> removed++;
        }

        @Override public void markAsRead(String id, Callback<Void> callback) { read = callback; }

        @Override public void saveFcmToken(String token, Callback<Void> callback) { }

        @Override public void removeFcmToken(String token, Callback<Void> callback) { }

        @Override public void removeAllFcmTokens(Callback<Void> callback) { }
    }

    private final Fake repository = new Fake();
    private NotificationsViewModel model;

    @Before public void create() { model = new NotificationsViewModel(repository); }

    private static AppNotification item(String id, boolean read, long at) {
        return new AppNotification(id, "me", "Title", "Body", NotificationType.CHAT_MESSAGE, "chat", read, at);
    }

    @Test public void showsTheNewestFirst() {
        assertEquals(NotificationsViewModel.State.LOADING, model.state());
        repository.latest.success(Arrays.asList(item("old", true, 1), item("new", false, 2)));
        assertEquals(NotificationsViewModel.State.READY, model.state());
        assertEquals("new", model.items().get(0).id);
        assertTrue(model.hasUnread());
    }

    @Test public void markingAsReadIsUndoneWhenItIsNotSaved() {
        repository.latest.success(Arrays.asList(item("a", false, 1)));
        model.markAsRead(model.items().get(0));
        assertFalse(model.hasUnread());
        repository.read.failure(NotificationsRepository.Problem.NETWORK);
        assertTrue(model.hasUnread());
    }

    @Test public void aRetryDropsTheOldListener() {
        NotificationsRepository.Callback<List<AppNotification>> old = repository.latest;
        old.failure(NotificationsRepository.Problem.NETWORK);
        assertEquals(NotificationsViewModel.State.ERROR, model.state());
        model.load();
        assertEquals(1, repository.removed);
        old.success(Arrays.asList(item("late", false, 1)));
        assertEquals(NotificationsViewModel.State.LOADING, model.state());
    }

    @Test public void noSessionIsItsOwnState() {
        repository.latest.failure(NotificationsRepository.Problem.SIGN_IN_REQUIRED);
        assertEquals(NotificationsViewModel.State.AUTH, model.state());
    }

    @Test public void everyTypeOpensAScreen() {
        assertEquals(R.id.messagesFragment, NotificationTarget.destination(NotificationType.CONNECTION_REQUEST));
        assertEquals(R.id.messagesFragment, NotificationTarget.destination(NotificationType.REQUEST_ACCEPTED));
        assertEquals(R.id.messagesFragment, NotificationTarget.destination(NotificationType.REQUEST_DECLINED));
        assertEquals(R.id.chatFragment, NotificationTarget.destination(NotificationType.CHAT_MESSAGE));
        assertEquals(R.id.unitFragment, NotificationTarget.destination(NotificationType.CHORE_REMINDER));
        assertEquals(R.id.unitFragment, NotificationTarget.destination(NotificationType.RULE_CHANGE));
    }
}
