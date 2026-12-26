package com.jiran.app.ui.unit;

import android.Manifest;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import com.jiran.app.BuildConfig;
import com.jiran.app.R;
import com.jiran.app.data.Chore;
import com.jiran.app.data.ChoreStore;
import com.jiran.app.data.FirestoreNotificationsRepository;
import com.jiran.app.data.Household;
import com.jiran.app.data.HouseholdData;
import com.jiran.app.data.NotificationsRepository;
import com.jiran.app.domain.notification.NotificationType;
import java.time.LocalDate;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Data-only push. Recheck on the device so a stale token never exposes a previous user's chore. */
public final class ChoreMessagingService extends FirebaseMessagingService {
    private static final String CHANNEL = "chore_reminder";

    static void register(Activity activity) {
        if (BuildConfig.USE_FIREBASE_EMULATORS) {
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            if (!activity.getPreferences(0).getBoolean("asked", false)) {
                activity.getPreferences(0).edit().putBoolean("asked", true).apply();
                activity.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 75);
            }
        }
        FirebaseMessaging messaging = FirebaseMessaging.getInstance();
        messaging.setAutoInitEnabled(true);
        messaging.getToken().addOnSuccessListener(ChoreMessagingService::save);
    }

    /** This device's token for log out; null when it never registered for reminders. Answers on the main thread. */
    public static void currentToken(Consumer<String> found) {
        if (BuildConfig.USE_FIREBASE_EMULATORS || !FirebaseMessaging.getInstance().isAutoInitEnabled()) {
            found.accept(null);
            return;
        }
        FirebaseMessaging.getInstance().getToken()
                .addOnCompleteListener(task -> found.accept(task.isSuccessful() ? task.getResult() : null));
    }

    @Override public void onNewToken(String token) {
        if (!BuildConfig.USE_FIREBASE_EMULATORS) {
            save(token);
        }
    }

    private static void save(String token) {
        if (FirebaseAuth.getInstance().getUid() != null) {
            new FirestoreNotificationsRepository().saveFcmToken(token, new NotificationsRepository.Callback<Void>() {
                @Override public void success(Void value) { }
                @Override public void failure(NotificationsRepository.Problem problem) {
                    Log.w(CHANNEL, "Token registration unavailable");
                }
            });
        }
    }

    @Override public void onMessageReceived(RemoteMessage message) {
        if (BuildConfig.USE_FIREBASE_EMULATORS || !NotificationType.CHORE_REMINDER.stored()
                .equals(message.getData().get("type"))) {
            return;
        }
        String uid = FirebaseAuth.getInstance().getUid();
        String id = message.getData().get("targetId");
        if (uid == null || id == null) {
            return;
        }
        try {
            HouseholdData.id(id);
            FirebaseFirestore db = FirebaseFirestore.getInstance();
            Chore c = Tasks.await(db.collection("chores").document(id).get(Source.SERVER),
                    5, TimeUnit.SECONDS).toObject(Chore.class);
            if (c == null) {
                return;
            }
            Household h = Tasks.await(db.collection("households").document(c.householdId).get(Source.SERVER),
                    5, TimeUnit.SECONDS).toObject(Household.class);
            LocalDate today = LocalDate.now(ChoreStore.ZONE);
            if (h != null && "active".equals(h.status) && h.memberUids.contains(uid)
                    && ChoreStore.schedule(c).refresh(h.memberUids, today).shouldRemind(uid, today)
                    && uid.equals(FirebaseAuth.getInstance().getUid())) {
                display(c);
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (Exception unavailable) {
            Log.w(CHANNEL, "Unable to verify current turn");
        }
    }

    private void display(Chore c) {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL, getString(R.string.chores_reminders),
                NotificationManager.IMPORTANCE_DEFAULT));
        Intent open = new Intent(this, ChoresActivity.class).putExtra(ChoresActivity.HOME, c.householdId);
        PendingIntent action = PendingIntent.getActivity(this, c.choreId.hashCode(), open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        manager.notify(c.choreId, 75, new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_cleaning_services).setContentTitle(getString(R.string.unit_tab_chores))
                .setContentText(getString(R.string.chores_reminder_text)).setContentIntent(action)
                .setAutoCancel(true).build());
    }
}
