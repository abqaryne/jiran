package com.jiran.app;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBackUnconditionally;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static androidx.test.espresso.matcher.ViewMatchers.withTagValue;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.Source;
import com.jiran.app.data.EmailPasswordRepository;
import com.jiran.app.data.FirestoreProfileRepository;
import com.jiran.app.data.ProfileRepository;
import com.jiran.app.ui.auth.AuthActivity;
import com.jiran.app.ui.auth.LauncherActivity;
import com.jiran.app.ui.profile.ProfileSetupActivity;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Collections;
import java.util.Scanner;
import java.util.function.Consumer;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/** FR1.1–FR1.3. Run only against the disposable demo-jiran Auth and Firestore emulators. */
@RunWith(AndroidJUnit4.class)
public final class StudentAccountFlowTest {
    private static final String PASSWORD = "Test1234";
    private final Instrumentation runner = InstrumentationRegistry.getInstrumentation();
    private FirebaseAuth auth;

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

    @Test public void rejectsStaffAndExternalEmail() {
        try (ActivityScenario<AuthActivity> screen = ActivityScenario.launch(AuthActivity.class)) {
            onView(withId(R.id.sign_up)).perform(click());
            enter(R.id.name, "Test Student");
            enter(R.id.password, PASSWORD);
            for (String address : new String[]{"student@example.org", "staff@um.edu.my"}) {
                enter(R.id.email, address);
                onView(withId(R.id.create_account)).perform(click());
                onView(withText(R.string.auth_error_email_not_um)).perform(scrollTo()).check(matches(isDisplayed()));
                assertNull(auth.getCurrentUser());
            }
        }
    }

    @Test public void studentRegistersVerifiesAndSignsInAgain() throws Exception {
        String email = "qa" + System.nanoTime() + "@siswa.um.edu.my";
        try (ActivityScenario<AuthActivity> screen = ActivityScenario.launch(AuthActivity.class)) {
            onView(withId(R.id.sign_up)).perform(click());
            enter(R.id.name, "Test Student");
            enter(R.id.email, email);
            enter(R.id.password, PASSWORD);
            onView(withId(R.id.create_account)).perform(click());
            expectVerification(email);
        }
        String uid = auth.getCurrentUser().getUid();
        auth.signOut();
        try (ActivityScenario<AuthActivity> screen = ActivityScenario.launch(AuthActivity.class)) {
            onView(withId(R.id.log_in)).perform(click());
            enter(R.id.email, email);
            enter(R.id.password, "Wrong123");
            onView(withId(R.id.log_in)).perform(click());
            awaitShown(R.id.error_banner);
            onView(withId(R.id.error_banner)).check(matches(hasDescendant(withText(R.string.auth_error_credentials))));
            assertNull(auth.getCurrentUser());
            enter(R.id.password, PASSWORD);
            onView(withId(R.id.log_in)).perform(click());
            expectVerification(email);
            // Simulate leaving for the inbox and returning after consuming the actual local link.
            screen.moveToState(Lifecycle.State.CREATED);
            Tasks.await(auth.applyActionCode(actionCode(email, "VERIFY_EMAIL")), 15, TimeUnit.SECONDS);
            screen.moveToState(Lifecycle.State.RESUMED);
            expectProfile(uid);
        }
        auth.signOut();
        try (ActivityScenario<AuthActivity> screen = ActivityScenario.launch(AuthActivity.class)) {
            onView(withId(R.id.log_in)).perform(click());
            enter(R.id.email, email);
            enter(R.id.password, PASSWORD);
            onView(withId(R.id.log_in)).perform(click());
            expectProfile(uid);
        }
    }

    @Test public void unknownEmailGetsSameResetConfirmation() {
        try (ActivityScenario<AuthActivity> screen = ActivityScenario.launch(AuthActivity.class)) {
            requestReset("missing" + System.nanoTime() + "@siswa.um.edu.my");
            assertNull(auth.getCurrentUser());
        }
    }

    @Test public void resetReplacesPasswordAndLogoutClearsHistory() throws Exception {
        String email = "reset" + System.nanoTime() + "@siswa.um.edu.my";
        String replacement = "Changed5678";
        String uid = createReturningStudent(email);
        try (ActivityScenario<AuthActivity> screen = ActivityScenario.launch(AuthActivity.class)) {
            requestReset(email);
            String code = actionCode(email, "PASSWORD_RESET");
            assertEquals(email, Tasks.await(auth.verifyPasswordResetCode(code), 15, TimeUnit.SECONDS));
            Tasks.await(auth.confirmPasswordReset(code, replacement), 15, TimeUnit.SECONDS);
            onView(withId(R.id.back)).perform(scrollTo(), click());
            enter(R.id.email, email);
            enter(R.id.password, PASSWORD);
            onView(withId(R.id.log_in)).perform(click());
            awaitShown(R.id.error_banner);
            onView(withId(R.id.error_banner)).check(matches(hasDescendant(withText(R.string.auth_error_credentials))));
            assertNull(auth.getCurrentUser());

            enter(R.id.password, replacement);
            onView(withId(R.id.log_in)).perform(click());
            Activity home = awaitShown(R.id.log_out);
            assertEquals(uid, auth.getCurrentUser().getUid());
            onView(withId(R.id.log_out)).perform(click());
            Activity welcome = awaitShown(R.id.sign_up);
            assertTrue(welcome instanceof AuthActivity);
            assertNull(auth.getCurrentUser());
            assertTrue(home.isFinishing() || home.isDestroyed());
            pressBackUnconditionally();
            runner.waitForIdleSync();
            runner.runOnMainSync(() -> {
                for (Activity current : ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(Stage.RESUMED)) {
                    assertTrue(current instanceof AuthActivity);
                }
            });
        }
        try (ActivityScenario<LauncherActivity> launch = ActivityScenario.launch(LauncherActivity.class)) {
            Activity welcome = awaitShown(R.id.sign_up);
            assertTrue(welcome instanceof AuthActivity);
            assertNull(auth.getCurrentUser());
            runner.runOnMainSync(welcome::finish);
        }
    }

    @Test public void profileResumesValidatesAndPersistsPreferences() throws Exception {
        String uid = createVerifiedStudent("first" + System.nanoTime() + "@siswa.um.edu.my");
        try (ActivityScenario<LauncherActivity> launch = ActivityScenario.launch(LauncherActivity.class)) {
            Activity basics = awaitShown(R.id.faculty_search);
            assertTrue(basics instanceof ProfileSetupActivity);
            enter(R.id.name, "Test Student");
            pick("fsktm");
            pick("1");
            onView(withId(R.id.next)).perform(click());
            onView(withId(R.id.gender_error)).perform(scrollTo()).check(matches(isDisplayed()));
            pick("female");
            onView(withId(R.id.next)).perform(click());
            Activity preferences = awaitShown(R.id.budget_min);
            runner.runOnMainSync(preferences::finish);
            runner.waitForIdleSync();
        }
        try (ActivityScenario<LauncherActivity> launch = ActivityScenario.launch(LauncherActivity.class)) {
            awaitShown(R.id.budget_min);
            enter(R.id.budget_min, "700");
            enter(R.id.budget_max, "600");
            onView(withId(R.id.next)).perform(click());
            onView(withText(R.string.profile_error_budget_min_above_max)).perform(scrollTo())
                    .check(matches(isDisplayed()));
            enter(R.id.budget_min, "300");
            onView(withContentDescription(R.string.profile_has_car)).perform(scrollTo(), click());
            pick("tidy");
            onView(withId(R.id.next)).perform(click());
            awaitShown(R.id.phone_row);
            // UI switches mean "hide", whereas Firestore fields mean "show to Connections".
            onView(withContentDescription(R.string.profile_privacy_phone)).check(matches(isChecked()));
            onView(withContentDescription(R.string.profile_privacy_budget)).check(matches(isChecked()));
            onView(withContentDescription(R.string.profile_privacy_budget)).perform(scrollTo(), click());
            onView(withId(R.id.next)).perform(click());
            closeHome();
        }
        try (ActivityScenario<LauncherActivity> launch = ActivityScenario.launch(LauncherActivity.class)) {
            closeHome();
        }
        DocumentSnapshot profile = read(user(uid).collection("private").document("profile"));
        assertEquals("Test Student", profile.getString("fullName"));
        assertEquals(Long.valueOf(30000), profile.getLong("budgetMinSen"));
        assertEquals(Long.valueOf(60000), profile.getLong("budgetMaxSen"));
        assertEquals(Boolean.TRUE, profile.getBoolean("hasCar"));
        assertEquals(Boolean.FALSE, profile.getBoolean("privacy.showPhoneToConnections"));
        assertEquals(Boolean.TRUE, profile.getBoolean("privacy.showBudgetToConnections"));
        assertEquals(Boolean.TRUE, profile.getBoolean("privacy.showPhotoToHouseholdOnly"));
        assertEquals(Collections.singletonList("tidy"), read(user(uid)).get("lifestyleTags"));
    }

    @Test public void unrelatedStudentSeesOnlyPublicProfile() throws Exception {
        String uid = createReturningStudent("owner" + System.nanoTime() + "@siswa.um.edu.my");
        createVerifiedStudent("other" + System.nanoTime() + "@siswa.um.edu.my");
        DocumentReference owner = user(uid);
        DocumentSnapshot visible = read(owner);
        assertEquals("T.S.", visible.getString("initials"));
        assertEquals("fsktm", visible.getString("faculty"));
        assertEquals("female", visible.getString("gender"));
        assertEquals(Long.valueOf(2), visible.getLong("year"));
        for (String key : new String[]{"fullName", "firstName", "phone", "photoUrl", "budgetMinSen",
                "budgetMaxSen", "hasCar", "privacy"}) {
            assertFalse(key + " must remain private", visible.contains(key));
        }
        for (String path : new String[]{"profile", "contact"}) {
            try {
                read(owner.collection("private").document(path));
                throw new AssertionError("Unrelated student could read private/" + path);
            } catch (ExecutionException denied) {
                assertTrue(denied.getCause() instanceof FirebaseFirestoreException);
                assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED,
                        ((FirebaseFirestoreException) denied.getCause()).getCode());
            }
        }
    }

    private static DocumentReference user(String uid) {
        return FirebaseFirestore.getInstance().collection("users").document(uid);
    }

    private static DocumentSnapshot read(DocumentReference reference) throws Exception {
        // A cached owner snapshot cannot prove the second student's access rights.
        return Tasks.await(reference.get(Source.SERVER), 15, TimeUnit.SECONDS);
    }

    private static void pick(String key) {
        onView(withTagValue(equalTo((Object) key))).perform(scrollTo(), click());
    }

    private void closeHome() {
        Activity home = awaitShown(R.id.log_out);
        for (int tab : new int[]{R.id.tab_home, R.id.tab_rooms, R.id.tab_match, R.id.tab_unit}) {
            onView(withId(tab)).check(matches(isDisplayed()));
        }
        runner.runOnMainSync(home::finish);
        runner.waitForIdleSync();
    }

    private void requestReset(String email) {
        onView(withId(R.id.log_in)).perform(click());
        onView(withId(R.id.forgot_password)).perform(scrollTo(), click());
        enter(R.id.email, email);
        onView(withId(R.id.send)).perform(click());
        awaitShown(R.id.banner);
        onView(withId(R.id.banner)).perform(scrollTo())
                .check(matches(hasDescendant(withText(R.string.auth_reset_link_sent))));
    }

    private String createVerifiedStudent(String email) throws Exception {
        EmailPasswordRepository accounts = new EmailPasswordRepository();
        Tasks.await(accounts.register(email, PASSWORD), 15, TimeUnit.SECONDS);
        Tasks.await(auth.applyActionCode(actionCode(email, "VERIFY_EMAIL")), 15, TimeUnit.SECONDS);
        assertTrue(Tasks.await(accounts.refreshVerifiedStatus(), 15, TimeUnit.SECONDS));
        return auth.getCurrentUser().getUid();
    }

    private String createReturningStudent(String email) throws Exception {
        String uid = createVerifiedStudent(email);
        ProfileRepository profile = new FirestoreProfileRepository();
        save(callback -> profile.saveBasics("Test Student", "female", "fsktm", 2, callback));
        save(callback -> profile.savePreferences(30000, 60000, Collections.singletonList("tidy"), false, callback));
        save(callback -> profile.savePrivacy(false, false, true, callback));
        auth.signOut();
        return uid;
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

    private void expectVerification(String email) {
        awaitShown(R.id.open_email);
        assertEquals(email, auth.getCurrentUser().getEmail());
        assertFalse(auth.getCurrentUser().isEmailVerified());
        onView(withId(R.id.resend)).check(matches(not(isEnabled())));
    }

    private void expectProfile(String uid) {
        Activity profile = awaitShown(R.id.faculty_search);
        try {
            assertTrue(profile instanceof ProfileSetupActivity);
            assertTrue(auth.getCurrentUser().isEmailVerified());
            assertEquals(uid, auth.getCurrentUser().getUid());
        } finally {
            runner.runOnMainSync(profile::finish);
            runner.waitForIdleSync();
        }
    }

    private static void enter(int id, String value) {
        onView(withId(id)).perform(scrollTo(), replaceText(value), closeSoftKeyboard());
    }

    // Firebase callbacks and the profile gate can outlive Espresso's main-thread idle check.
    private Activity awaitShown(int id) {
        AtomicReference<Activity> found = new AtomicReference<>();
        long deadline = SystemClock.elapsedRealtime() + 30000;
        while (SystemClock.elapsedRealtime() < deadline) {
            runner.runOnMainSync(() -> {
                for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(Stage.RESUMED)) {
                    View view = activity.findViewById(id);
                    if (view != null && view.isShown()) {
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

    private static String actionCode(String email, String type) throws Exception {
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
