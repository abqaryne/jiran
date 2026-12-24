package com.jiran.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.Source;
import com.jiran.app.data.EmailPasswordRepository;
import com.jiran.app.data.FirestoreProfileRepository;
import com.jiran.app.data.ProfileRepository;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Collections;
import java.util.Scanner;
import java.util.function.Consumer;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;

/** Shared test setup for disposable Android and demo-jiran emulators only. */
public abstract class DemoStudentFixture {
    protected static final String PASSWORD = "Test1234";
    protected final Instrumentation runner = InstrumentationRegistry.getInstrumentation();
    protected FirebaseAuth auth;

    @Before public void startSignedOut() {
        assumeTrue(BuildConfig.USE_FIREBASE_EMULATORS);
        assertEquals("demo-jiran", FirebaseApp.getInstance().getOptions().getProjectId());
        if (Build.VERSION.SDK_INT >= 37) {
            runner.getUiAutomation().grantRuntimePermission(
                    runner.getTargetContext().getPackageName(), "android.permission.ACCESS_LOCAL_NETWORK");
        }
        auth = FirebaseAuth.getInstance();
        auth.signOut();
    }

    @After public void cleanup() {
        if (auth != null) {
            auth.signOut();
        }
    }

    protected static DocumentSnapshot read(DocumentReference reference) throws Exception {
        // A cached owner snapshot cannot prove the second student's access rights.
        return Tasks.await(reference.get(Source.SERVER), 15, TimeUnit.SECONDS);
    }

    protected String createVerifiedStudent(String email) throws Exception {
        EmailPasswordRepository accounts = new EmailPasswordRepository();
        Tasks.await(accounts.register(email, PASSWORD), 15, TimeUnit.SECONDS);
        Tasks.await(auth.applyActionCode(actionCode(email, "VERIFY_EMAIL")), 15, TimeUnit.SECONDS);
        assertTrue(Tasks.await(accounts.refreshVerifiedStatus(), 15, TimeUnit.SECONDS));
        return auth.getCurrentUser().getUid();
    }

    protected String createReturningStudent(String email) throws Exception {
        String uid = createVerifiedStudent(email);
        completeProfile();
        auth.signOut();
        return uid;
    }

    protected void completeProfile() throws Exception {
        ProfileRepository profile = new FirestoreProfileRepository();
        save(callback -> profile.saveBasics("Test Student", "female", "fsktm", 2, callback));
        save(callback -> profile.savePreferences(30000, 60000, Collections.singletonList("tidy"), false, callback));
        save(callback -> profile.savePrivacy(false, false, true, callback));
    }

    private static void save(Consumer<ProfileRepository.Callback> write) throws Exception {
        TaskCompletionSource<Void> saved = new TaskCompletionSource<>();
        write.accept(new ProfileRepository.Callback() {
            @Override public void onSaved() {
                saved.setResult(null);
            }

            @Override public void onError(ProfileRepository.Problem problem) {
                saved.setException(new IllegalStateException("Profile fixture failed: " + problem));
            }
        });
        Tasks.await(saved.getTask(), 15, TimeUnit.SECONDS);
    }

    // Firebase callbacks and the profile gate can outlive Espresso's main-thread idle check.
    protected Activity awaitShown(int id) {
        return awaitView(id, View::isShown);
    }

    protected Activity awaitView(int id, java.util.function.Predicate<View> ready) {
        AtomicReference<Activity> found = new AtomicReference<>();
        long deadline = SystemClock.elapsedRealtime() + 30000;
        while (SystemClock.elapsedRealtime() < deadline) {
            runner.runOnMainSync(() -> {
                for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(Stage.RESUMED)) {
                    View view = activity.findViewById(id);
                    if (view != null && ready.test(view)) {
                        found.set(activity);
                    }
                }
            });
            if (found.get() != null) {
                return found.get();
            }
            SystemClock.sleep(100);
        }
        throw new AssertionError("Timed out waiting for " + runner.getTargetContext().getResources()
                .getResourceEntryName(id));
    }

    protected static String actionCode(String email, String type) throws Exception {
        URL url = new URL("http://10.0.2.2:9099/emulator/v1/projects/demo-jiran/oobCodes");
        HttpURLConnection request = (HttpURLConnection) url.openConnection();
        request.setConnectTimeout(5000);
        request.setReadTimeout(5000);
        try (InputStream input = request.getInputStream(); Scanner scanner = new Scanner(input, "UTF-8")) {
            JSONArray codes = new JSONObject(scanner.useDelimiter("\\A").next()).getJSONArray("oobCodes");
            for (int i = codes.length() - 1; i >= 0; i--) {
                JSONObject code = codes.getJSONObject(i);
                if (email.equals(code.getString("email")) && type.equals(code.getString("requestType"))) {
                    return code.getString("oobCode");
                }
            }
            throw new AssertionError("Auth emulator did not issue the requested " + type + " link");
        } finally {
            request.disconnect();
        }
    }
}
