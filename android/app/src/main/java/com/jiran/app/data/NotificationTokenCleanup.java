package com.jiran.app.data;

/**
 * E5.4: Removes the signed-in user's FCM device token(s) before calling {@link AccountService#signOut()}.
 * Deleting the token while still authenticated ensures Firestore owner-only rules permit the delete,
 * and sign-out always proceeds even if token cleanup fails offline.
 */
public final class NotificationTokenCleanup {
    private final NotificationsRepository notifications;
    private final AccountService accounts;

    public NotificationTokenCleanup(NotificationsRepository notifications, AccountService accounts) {
        this.notifications = notifications;
        this.accounts = accounts;
    }

    /** Removes a specific FCM token (if provided) or all tokens for the current user, then signs out. */
    public void signOut(String currentToken, Runnable onComplete) {
        NotificationsRepository.Callback<Void> finish = new NotificationsRepository.Callback<Void>() {
            @Override
            public void success(Void value) {
                completeSignOut(onComplete);
            }

            @Override
            public void failure(NotificationsRepository.Problem problem) {
                completeSignOut(onComplete);
            }
        };
        if (currentToken != null && !currentToken.trim().isEmpty()) {
            notifications.removeFcmToken(currentToken, finish);
        } else {
            notifications.removeAllFcmTokens(finish);
        }
    }

    private void completeSignOut(Runnable onComplete) {
        accounts.signOut();
        if (onComplete != null) {
            onComplete.run();
        }
    }
}
