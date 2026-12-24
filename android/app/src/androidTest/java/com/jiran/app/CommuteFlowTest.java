package com.jiran.app;

import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.hasChildCount;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;

import android.view.View;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.google.android.gms.tasks.Tasks;
import com.jiran.app.ui.CommutePreviewActivity;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;

/** C01/C03: synthetic one-way journeys through the Android preview and local callable. */
@RunWith(AndroidJUnit4.class)
public final class CommuteFlowTest extends DemoStudentFixture {
    @Test public void signedOutStudentCannotCalculate() {
        checkLoginRequired();
    }

    @Test public void unverifiedStudentCannotCalculate() throws Exception {
        Tasks.await(auth.createUserWithEmailAndPassword(
                "pending" + System.nanoTime() + "@siswa.um.edu.my", PASSWORD), 15, TimeUnit.SECONDS);
        checkLoginRequired();
    }

    private void checkLoginRequired() {
        try (ActivityScenario<CommutePreviewActivity> screen = ActivityScenario.launch(CommutePreviewActivity.class)) {
            onView(withId(R.id.commute_calculate)).perform(click());
            onView(withId(R.id.commute_status)).check(matches(withText(R.string.commute_sign_in)));
            onView(withId(R.id.commute_options)).check(matches(hasChildCount(0)));
        }
    }

    @Test public void comparesOneWayTripsAndClearsOldFaresWhenScenarioChanges() throws Exception {
        createVerifiedStudent("commute" + System.nanoTime() + "@siswa.um.edu.my");
        try (ActivityScenario<CommutePreviewActivity> screen = ActivityScenario.launch(CommutePreviewActivity.class)) {
            calculate(R.string.commute_timing);
            row("Walking\n67 min · RM 0.00 / trip (one way)");
            row("Public transport\n30 min · RM 2.50 / trip (one way)\n300 g CO₂/trip · Synthetic fixture only");
            row("E-hailing estimate\n15 min · RM 12.00 / trip (one way)");
            row("Driving alone\n17 min · RM 5.00 / trip (one way)");

            choose("No known fare");
            calculate(R.string.commute_timing);
            row("Walking\nRoute data unavailable");
            row("Public transport\n30 min · fare unknown (one way)\nCO₂ factor not configured");
            row("E-hailing estimate\n15 min · fare unknown (one way)");
            row("Driving alone\nVehicle unavailable for this profile");
        }
    }

    @Test public void distinguishesMissingScheduleFromUnavailableProvider() throws Exception {
        createVerifiedStudent("route" + System.nanoTime() + "@siswa.um.edu.my");
        try (ActivityScenario<CommutePreviewActivity> screen = ActivityScenario.launch(CommutePreviewActivity.class)) {
            choose("Missing data");
            calculate(R.string.commute_timing_limited);
            row("Walking\n67 min · RM 0.00 / trip (one way)");
            row("Public transport\nScheduled service data unavailable");
            row("E-hailing estimate\n15 min · fare unknown (one way)");
            row("Driving alone\nRoute provider unavailable");
        }
    }

    private void choose(String scenario) {
        onView(withId(R.id.commute_scenario)).perform(click());
        onData(equalTo(scenario)).perform(click());
    }

    private void calculate(int expectedStatus) {
        onView(withId(R.id.commute_calculate)).perform(click());
        awaitView(R.id.commute_calculate, View::isEnabled);
        onView(withId(R.id.commute_status)).check(matches(withText(expectedStatus)));
        onView(withId(R.id.commute_options)).check(matches(hasChildCount(4)));
    }

    private void row(String text) {
        onView(withText(containsString(text))).check(matches(isDescendantOfA(withId(R.id.commute_options))));
    }
}
