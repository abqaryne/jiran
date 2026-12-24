package com.jiran.app;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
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
import com.jiran.app.data.Chore;
import com.jiran.app.data.ChoreStore;
import com.jiran.app.data.FirestoreHouseholdRepository;
import com.jiran.app.ui.unit.ChoresActivity;
import java.io.File;
import java.io.FileOutputStream;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** Seed backend/scripts/chores-fixture.cjs first. */
public class ChoresFlowTest {
    private final Instrumentation runner = InstrumentationRegistry.getInstrumentation();
    private static final String HOME = "chores-demo";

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

    private void visible(ActivityScenario<ChoresActivity> screen, int id) {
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
                InstrumentationRegistry.getArguments().getString("choresFixture")));
        assertEquals("demo-jiran", FirebaseApp.getInstance().getOptions().getProjectId());
        if (Build.VERSION.SDK_INT >= 37) {
            runner.getUiAutomation().grantRuntimePermission("jiran.com", "android.permission.ACCESS_LOCAL_NETWORK");
        }
        FirebaseAuth auth = FirebaseAuth.getInstance();
        Tasks.await(auth.signInWithEmailAndPassword("maya-test@siswa.um.edu.my", "fictional-chores"),
                15, TimeUnit.SECONDS);
    }

    @After public void signOut() {
        if (BuildConfig.USE_FIREBASE_EMULATORS && "true".equals(
                InstrumentationRegistry.getArguments().getString("choresFixture"))) {
            FirebaseAuth.getInstance().signOut();
        }
    }

    @Test public void unavailableHouseholdShowsLoadingThenRetry() throws Exception {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        Intent intent = new Intent(runner.getTargetContext(), ChoresActivity.class)
                .putExtra(ChoresActivity.HOME, "chores-not-a-member");
        Tasks.await(db.disableNetwork(), 10, TimeUnit.SECONDS);
        try (ActivityScenario<ChoresActivity> screen = ActivityScenario.launch(intent)) {
            visible(screen, R.id.loading);
            capture("chores-loading");
            Tasks.await(db.enableNetwork(), 10, TimeUnit.SECONDS);
            visible(screen, R.id.retry);
            screen.onActivity(a -> assertTrue(!a.findViewById(R.id.add).isEnabled()));
            capture("chores-error");
        } finally {
            Tasks.await(db.enableNetwork(), 10, TimeUnit.SECONDS);
        }
    }

    @Test public void archivedChoreIsStillReadableAfterClosure() {
        Intent intent = new Intent(runner.getTargetContext(), ChoresActivity.class)
                .putExtra(ChoresActivity.HOME, "chores-closed");
        try (ActivityScenario<ChoresActivity> screen = ActivityScenario.launch(intent)) {
            visible(screen, R.id.name);
            screen.onActivity(a -> {
                assertEquals("Archived task", ((android.widget.TextView) a.findViewById(R.id.name)).getText().toString());
                assertTrue(!a.findViewById(R.id.mark).isShown());
                assertTrue(!a.findViewById(R.id.add).isEnabled());
            });
        }
    }

    @Test public void memberAddsAndCompletesExactlyOnce() throws Exception {
        FirebaseAuth auth = FirebaseAuth.getInstance();
        ChoreStore store = new ChoreStore(HOME, auth.getUid());
        Intent intent = new Intent(runner.getTargetContext(), ChoresActivity.class).putExtra(ChoresActivity.HOME, HOME);
        try (ActivityScenario<ChoresActivity> screen = ActivityScenario.launch(intent)) {
            visible(screen, R.id.add);
            screen.onActivity(a -> assertTrue(((android.view.ViewGroup) a.findViewById(R.id.rows)).getChildCount() == 1));
            capture("chores-empty");
            onView(withId(R.id.add)).perform(click());
            onView(withId(R.id.task)).perform(replaceText("Take out the rubbish"), closeSoftKeyboard());
            onView(withId(android.R.id.button1)).perform(click());
            visible(screen, R.id.mark);
            Chore displayed = Tasks.await(new FirestoreHouseholdRepository().chores(HOME), 10, TimeUnit.SECONDS).get(0);
            assertEquals("Take out the rubbish", displayed.task);
            List<String> order = Arrays.asList("Rina-test", "Aisy-test", "Maya-test");
            Tasks.await(store.add("Clean the bathroom", "weekly", order, LocalDate.now(ChoreStore.ZONE).plusDays(2)),
                    10, TimeUnit.SECONDS);
            Tasks.await(store.add("Wipe the kitchen", "daily", order, LocalDate.now(ChoreStore.ZONE).plusDays(3)),
                    10, TimeUnit.SECONDS);
            visible(screen, R.id.member);
            capture("chores-active");
            onView(org.hamcrest.Matchers.allOf(withId(R.id.mark), androidx.test.espresso.matcher.ViewMatchers.isDisplayed())).perform(click());
            visible(screen, R.id.done);
            capture("chores-done");
            try {
                Tasks.await(store.complete(displayed), 10, TimeUnit.SECONDS);
                fail("Duplicate turn accepted");
            } catch (ExecutionException stale) {
                assertTrue(stale.getCause() instanceof IllegalStateException);
            }
        }
        try {
            Tasks.await(auth.signInWithEmailAndPassword("rina-test@siswa.um.edu.my", "fictional-chores"),
                    15, TimeUnit.SECONDS);
            List<Chore> saved = Tasks.await(new FirestoreHouseholdRepository().chores(HOME), 10, TimeUnit.SECONDS);
            assertEquals(3, saved.size());
            Chore done = saved.stream().filter(c -> c.done).findFirst().get();
            assertEquals("Rina-test", done.currentUid);
            assertEquals(LocalDate.now(ChoreStore.ZONE).plusWeeks(1), ChoreStore.schedule(done).dueDate);
        } finally {
            auth.signOut();
        }
    }
}
