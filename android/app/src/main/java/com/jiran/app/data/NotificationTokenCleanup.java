package com.jiran.app.data;

import java.util.function.Consumer;

/**
 * E5.4: Removes the signed-in user's FCM device token(s) before calling {@link AccountService#signOut()}.
 * Deleting the token while still authenticated ensures Firestore owner-only rules permit the delete.
 * Offline, Firestore queues the delete and never reports back, so a time limit makes sure sign-out always proceeds.
 */
public final class NotificationTokenCleanup {
    /** Runs the action once, after the time limit. */
    public interface Timer {
        void start(Runnable action);
    }

    /** Finds this device's token; null when the device never registered one. */
    public interface DeviceToken {
        void find(Consumer<String> found);
    }

    private final NotificationsRepository notifications;
    private final AccountService accounts;
    private final Timer timer;

    public NotificationTokenCleanup(NotificationsRepository notifications, AccountService accounts, Timer timer) {
        this.notifications = notifications;
        this.accounts = accounts;
        this.timer = timer;
    }

    /** Removes only this device's token, so reminders on the student's other devices keep working. */
    public void signOutThisDevice(DeviceToken device, Runnable onComplete) {
        SignOutOnce end = new SignOutOnce(onComplete);
        timer.start(end);
        device.find(token -> {
            if (end.done) {
                return; // Too late: somebody else may be signed in now.
            }
            if (token == null || token.trim().isEmpty()) {
                end.run();
            } else {
                notifications.removeFcmToken(token, end);
            }
        });
    }

    /** Removes a specific FCM token (if provided) or all tokens for the current user, then signs out. */
    public void signOut(String currentToken, Runnable onComplete) {
        SignOutOnce end = new SignOutOnce(onComplete);
        timer.start(end);
        if (currentToken != null && !currentToken.trim().isEmpty()) {
            notifications.removeFcmToken(currentToken, end);
        } else {
            notifications.removeAllFcmTokens(end);
        }
    }

    /** The time limit and the answer both end here; the second one must not sign out the next student. */
    private final class SignOutOnce implements Runnable, NotificationsRepository.Callback<Void> {
        private final Runnable onComplete;
        private boolean done;

        SignOutOnce(Runnable onComplete) {
            this.onComplete = onComplete;
        }

        @Override
        public void success(Void value) {
            run();
        }

        @Override
        public void failure(NotificationsRepository.Problem problem) {
            run();
        }

        @Override
        public void run() {
            if (done) {
                return;
            }
            done = true;
            accounts.signOut();
            if (onComplete != null) {
                onComplete.run();
            }
        }
    }
}
