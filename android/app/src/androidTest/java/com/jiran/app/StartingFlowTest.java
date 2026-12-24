package com.jiran.app;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.jiran.app.ui.auth.AuthActivity;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Starting Flow navigation only. No credentials or email delivery required. */
@RunWith(AndroidJUnit4.class)
public final class StartingFlowTest {
    @Test
    public void signUpBackReturnsToWelcome() {
        try (ActivityScenario<AuthActivity> scenario = ActivityScenario.launch(AuthActivity.class)) {
            onView(withId(R.id.sign_up)).perform(click());
            onView(withId(R.id.create_account)).check(matches(isDisplayed()));
            onView(withId(R.id.back)).perform(scrollTo(), click());
            onView(withId(R.id.log_in)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void resetPasswordReturnsToLoginAndSignupOpensFromLogin() {
        try (ActivityScenario<AuthActivity> scenario = ActivityScenario.launch(AuthActivity.class)) {
            onView(withId(R.id.log_in)).perform(click());
            onView(withId(R.id.forgot_password)).perform(scrollTo(), click());
            onView(withId(R.id.send)).check(matches(isDisplayed()));
            onView(withId(R.id.back)).perform(scrollTo(), click());
            onView(withId(R.id.forgot_password)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.sign_up)).perform(click());
            onView(withId(R.id.create_account)).check(matches(isDisplayed()));
        }
    }
}
