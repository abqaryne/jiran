package com.jiran.app;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.jiran.app.ui.unit.HouseRulesActivity;
import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** Seed backend/scripts/rules-fixture.cjs first. */
public class HouseRulesFlowTest {
    private final Instrumentation runner = InstrumentationRegistry.getInstrumentation();
    private static final String HOME = "rules-demo";

    private boolean shown(View view, int id) {
        if (view.getId() == id && view.isShown() && view.isEnabled()) {
            return true;
        }
        if (view instanceof android.view.ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                if (shown(group.getChildAt(i), id)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void visible(ActivityScenario<HouseRulesActivity> screen, int id) {
        AtomicBoolean shown = new AtomicBoolean();
        long limit = SystemClock.elapsedRealtime() + 15000;
        while (!shown.get() && SystemClock.elapsedRealtime() < limit) {
            screen.onActivity(activity -> {
                shown.set(shown(activity.getWindow().getDecorView(), id));
            });
            SystemClock.sleep(50);
        }
        assertTrue("View " + id, shown.get());
    }

    private void capture(String name) throws Exception {
        runner.waitForIdleSync();
        Bitmap image = runner.getUiAutomation().takeScreenshot();
        try (FileOutputStream out = new FileOutputStream(new File(
                runner.getTargetContext().getExternalFilesDir(null), name + ".png"))) {
            image.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        image.recycle();
    }

    @Before public void signIn() throws Exception {
        assumeTrue(BuildConfig.USE_FIREBASE_EMULATORS && "true".equals(
                InstrumentationRegistry.getArguments().getString("rulesFixture")));
        assertEquals("demo-jiran", FirebaseApp.getInstance().getOptions().getProjectId());
        if (Build.VERSION.SDK_INT >= 37) {
            runner.getUiAutomation().grantRuntimePermission("jiran.com", "android.permission.ACCESS_LOCAL_NETWORK");
        }
        FirebaseAuth auth = FirebaseAuth.getInstance();
        Tasks.await(auth.signInWithEmailAndPassword("maya-rules-test@siswa.um.edu.my", "fictional-rules"),
                15, TimeUnit.SECONDS);
    }

    @After public void signOut() {
        if (BuildConfig.USE_FIREBASE_EMULATORS && "true".equals(
                InstrumentationRegistry.getArguments().getString("rulesFixture"))) {
            FirebaseAuth.getInstance().signOut();
        }
    }

    @Test public void unavailableHouseholdShowsLoadingThenRetry() throws Exception {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        Intent intent = new Intent(runner.getTargetContext(), HouseRulesActivity.class)
                .putExtra(HouseRulesActivity.HOME, "rules-not-a-member");
        Tasks.await(db.disableNetwork(), 10, TimeUnit.SECONDS);
        try (ActivityScenario<HouseRulesActivity> screen = ActivityScenario.launch(intent)) {
            visible(screen, R.id.loading);
            capture("rules-loading");
            Tasks.await(db.enableNetwork(), 10, TimeUnit.SECONDS);
            visible(screen, R.id.retry);
            screen.onActivity(a -> assertTrue(!a.findViewById(R.id.add).isEnabled()));
            capture("rules-error");
        } finally {
            Tasks.await(db.enableNetwork(), 10, TimeUnit.SECONDS);
        }
    }

    @Test public void rosterAndReadOnly() throws Exception {
        Intent intent = new Intent(runner.getTargetContext(), HouseRulesActivity.class);
        try (ActivityScenario<HouseRulesActivity> screen = ActivityScenario.launch(
                intent.putExtra(HouseRulesActivity.HOME, "rules-active"))) {
            visible(screen, R.id.accept);
            onView(withId(R.id.waiting)).check(androidx.test.espresso.assertion.ViewAssertions.matches(
                    androidx.test.espresso.matcher.ViewMatchers.withText("Waiting for You")));
            capture("rules-list");
        }
        try (ActivityScenario<HouseRulesActivity> screen = ActivityScenario.launch(
                intent.putExtra(HouseRulesActivity.HOME, "rules-closed"))) {
            visible(screen, R.id.waiting);
            screen.onActivity(a -> {
                assertTrue(!a.findViewById(R.id.edit).isEnabled());
                assertTrue(!a.findViewById(R.id.add).isEnabled());
                assertTrue(!a.findViewById(R.id.remove).isEnabled());
                assertTrue(!a.findViewById(R.id.accept).isShown());
            });
            capture("rules-closed");
        }
    }

    private void submit(String text) {
        onView(withId(R.id.rule_input)).perform(replaceText(text), closeSoftKeyboard());
        onView(withId(android.R.id.button1)).perform(click());
    }

    @Test public void addAcceptEditRemove() throws Exception {
        Intent intent = new Intent(runner.getTargetContext(), HouseRulesActivity.class)
                .putExtra(HouseRulesActivity.HOME, HOME);
        try (ActivityScenario<HouseRulesActivity> screen = ActivityScenario.launch(intent)) {
            visible(screen, R.id.add);
            capture("rules-empty");
            onView(withId(R.id.add)).perform(click());
            submit("Quiet hours 11 pm to 7 am");
            visible(screen, R.id.accept);
            capture("rules-pending");
            onView(withId(R.id.accept)).perform(click());
            visible(screen, R.id.accepted);
            visible(screen, R.id.edit);
            capture("rules-accepted");
            onView(withId(R.id.edit)).perform(click());
            submit("Quiet hours after 10 pm");
            visible(screen, R.id.accept);
            onView(withId(R.id.remove)).perform(click());
            onView(withId(android.R.id.button1)).perform(click());
            visible(screen, R.id.add);
            onView(withId(R.id.status)).check(androidx.test.espresso.assertion.ViewAssertions.matches(
                    androidx.test.espresso.matcher.ViewMatchers.withText(R.string.rules_empty)));
        }
    }
}
