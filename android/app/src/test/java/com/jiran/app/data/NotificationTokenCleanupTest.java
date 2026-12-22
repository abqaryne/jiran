package com.jiran.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.jiran.app.domain.notification.AppNotification;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class NotificationTokenCleanupTest {

    @Test
    public void signOutRemovesSpecificTokenBeforeSigningOut() {
        List<String> events = new ArrayList<>();
        RecordingNotificationsRepository repo = new RecordingNotificationsRepository(events, false);
        AccountService accounts = new RecordingAccountService(events);

        NotificationTokenCleanup cleanup = new NotificationTokenCleanup(repo, accounts);
        cleanup.signOut("device-token-1", () -> events.add("onComplete"));

        assertEquals(3, events.size());
        assertEquals("removeToken:device-token-1", events.get(0));
        assertEquals("accountSignOut", events.get(1));
        assertEquals("onComplete", events.get(2));
    }

    @Test
    public void signOutRemovesAllTokensWhenCurrentTokenIsMissing() {
        List<String> events = new ArrayList<>();
        RecordingNotificationsRepository repo = new RecordingNotificationsRepository(events, false);
        AccountService accounts = new RecordingAccountService(events);

        NotificationTokenCleanup cleanup = new NotificationTokenCleanup(repo, accounts);
        cleanup.signOut(null, () -> events.add("onComplete"));

        assertEquals(3, events.size());
        assertEquals("removeAllTokens", events.get(0));
        assertEquals("accountSignOut", events.get(1));
        assertEquals("onComplete", events.get(2));
    }

    @Test
    public void signOutStillCompletesIfTokenRemovalFailsOffline() {
        List<String> events = new ArrayList<>();
        RecordingNotificationsRepository repo = new RecordingNotificationsRepository(events, true);
        AccountService accounts = new RecordingAccountService(events);

        NotificationTokenCleanup cleanup = new NotificationTokenCleanup(repo, accounts);
        cleanup.signOut("device-token-2", () -> events.add("onComplete"));

        assertTrue(events.contains("removeToken:device-token-2"));
        assertTrue(events.contains("accountSignOut"));
        assertTrue(events.contains("onComplete"));
    }

    private static final class RecordingAccountService implements AccountService {
        private final List<String> events;

        RecordingAccountService(List<String> events) {
            this.events = events;
        }

        @Override
        public void signUp(String fullName, String email, String password, Callback callback) {
        }

        @Override
        public void signIn(String email, String password, VerifiedCallback callback) {
        }

        @Override
        public void sendPasswordReset(String email, Callback callback) {
        }

        @Override
        public Session session() {
            return Session.VERIFIED;
        }

        @Override
        public void resendVerification(Callback callback) {
        }

        @Override
        public void checkVerified(VerifiedCallback callback) {
        }

        @Override
        public String currentEmail() {
            return "student@siswa.um.edu.my";
        }

        @Override
        public void signOut() {
            events.add("accountSignOut");
        }
    }

    private static final class RecordingNotificationsRepository implements NotificationsRepository {
        private final List<String> events;
        private final boolean failTokenRemoval;

        RecordingNotificationsRepository(List<String> events, boolean failTokenRemoval) {
            this.events = events;
            this.failTokenRemoval = failTokenRemoval;
        }

        @Override
        public void listLatest(int limit, Callback<List<AppNotification>> callback) {
        }

        @Override
        public ListenerHandle observeLatest(int limit, Callback<List<AppNotification>> callback) {
            return () -> { };
        }

        @Override
        public void markAsRead(String notificationId, Callback<Void> callback) {
        }

        @Override
        public void writeNewRequestNotification(String recipientUid, String requestId, Callback<Void> callback) {
        }

        @Override
        public void writeRequestDecisionNotification(String recipientUid, String requestId, boolean accepted,
                Callback<Void> callback) {
        }

        @Override
        public void writeNewChatMessageNotification(String recipientUid, String chatId, Callback<Void> callback) {
        }

        @Override
        public void saveFcmToken(String token, Callback<Void> callback) {
        }

        @Override
        public void removeFcmToken(String token, Callback<Void> callback) {
            events.add("removeToken:" + token);
            if (failTokenRemoval) {
                callback.failure(Problem.NETWORK);
            } else {
                callback.success(null);
            }
        }

        @Override
        public void removeAllFcmTokens(Callback<Void> callback) {
            events.add("removeAllTokens");
            if (failTokenRemoval) {
                callback.failure(Problem.NETWORK);
            } else {
                callback.success(null);
            }
        }
    }
}
