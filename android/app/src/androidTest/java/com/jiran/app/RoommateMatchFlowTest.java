package com.jiran.app;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.jiran.app.data.FirestoreRequestsRepository;
import com.jiran.app.data.RequestsRepository;
import com.jiran.app.domain.request.ConnectionRequest;
import com.jiran.app.ui.shell.ShellActivity;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.junit.Test;
import org.junit.runner.RunWith;

/** FR3.1–3.3. Run backend/scripts/t21-match-fixture.cjs before each suite. */
@RunWith(AndroidJUnit4.class)
public final class RoommateMatchFlowTest extends DemoStudentFixture {
    private static final String PAIR = "t21-sample-a_t21-sample-self";

    @Test public void draftResumesAndAllSevenAnswersPersist() throws Exception {
        String uid = createVerifiedStudent("questions" + System.nanoTime() + "@siswa.um.edu.my");
        completeProfile();
        DocumentReference profile = document("matchProfiles/" + uid);
        try (ActivityScenario<ShellActivity> screen = ActivityScenario.launch(ShellActivity.class)) {
            openTab();
            tap(R.id.match_start_questions);
            question(R.string.match_q_sleep);
            onView(withId(R.id.questions_next)).check(matches(not(isEnabled())));
            onView(withText(R.string.match_sleep_early)).perform(scrollTo(), click());
            onView(withId(R.id.questions_nav)).perform(click());
            awaitText(R.id.match_start_questions, R.string.match_continue_questions);
            assertEquals(Long.valueOf(1350), read(profile).getLong("answers.sleep"));
            tap(R.id.match_start_questions);
            int[] titles = {R.string.match_q_cleanliness, R.string.match_q_noise, R.string.match_q_cooking};
            for (int i = 0; i < titles.length; i++) {
                question(titles[i]);
                onView(withText(String.valueOf(i + 2))).perform(scrollTo(), click());
                next();
            }
            question(R.string.match_q_smoking);
            onView(withText(R.string.match_no)).perform(scrollTo(), click());
            next();
            question(R.string.match_q_pets);
            onView(withText(R.string.match_yes)).perform(scrollTo(), click());
            next();
            question(R.string.match_q_budget);
            onView(withId(R.id.questions_budget_max)).check(matches(withText("600")));
            onView(withId(R.id.questions_budget_min)).perform(scrollTo(), replaceText("700"), closeSoftKeyboard());
            onView(withId(R.id.questions_next)).check(matches(not(isEnabled())));
            onView(withId(R.id.questions_budget_min)).perform(scrollTo(), replaceText("400"), closeSoftKeyboard());
            next();
            awaitShown(R.id.match_list_empty);
            DocumentSnapshot saved = read(profile);
            assertEquals(Long.valueOf(1350), saved.getLong("answers.sleep"));
            assertEquals(Long.valueOf(1), saved.getLong("answers.cleanliness"));
            assertEquals(Long.valueOf(2), saved.getLong("answers.noise"));
            assertEquals(Long.valueOf(3), saved.getLong("answers.cooking"));
            assertEquals(Boolean.FALSE, saved.getBoolean("answers.smoking"));
            assertEquals(Boolean.TRUE, saved.getBoolean("answers.pets"));
            assertEquals(Long.valueOf(40000), saved.getLong("answers.budget.minSen"));
            assertEquals(Long.valueOf(60000), saved.getLong("answers.budget.maxSen"));
            // Let the previous screen's saved snackbar clear before tapping the footer on retake.
            awaitView(android.R.id.content, root -> root.findViewById(
                    com.google.android.material.R.id.snackbar_text) == null);
            tap(R.id.match_list_retake);
            question(R.string.match_q_sleep);
            onView(withText(R.string.match_sleep_late)).perform(scrollTo(), click());
            next();
            question(R.string.match_q_cleanliness);
            denied(profile.update("answers.cleanliness", 5L, "updatedAt", FieldValue.serverTimestamp()));
            assertEquals(Long.valueOf(1), read(profile).getLong("answers.cleanliness"));
            assertEquals(Long.valueOf(120), read(profile).getLong("answers.sleep"));
            assertEquals(Long.valueOf(40000), read(profile).getLong("answers.budget.minSen"));
        }
    }

    @Test public void ranksAndFiltersBeforeOpeningProfile() throws Exception {
        signIn("self");
        try (ActivityScenario<ShellActivity> screen = ActivityScenario.launch(ShellActivity.class)) {
            openTab();
            cards(screen, "A.A.", "B.B.", "C.C.");
            screen.onActivity(activity -> {
                ViewGroup list = activity.findViewById(R.id.match_list_cards);
                assertEquals("100%", text(list.getChildAt(0), R.id.match_card_score));
                assertEquals("50%", text(list.getChildAt(1), R.id.match_card_score));
                assertEquals(activity.getString(R.string.match_score_none), text(list.getChildAt(2), R.id.match_card_score));
                ViewGroup reasons = list.getChildAt(0).findViewById(R.id.match_card_reasons);
                assertEquals(2, reasons.getChildCount());
                assertEquals(activity.getString(R.string.match_reason_similar,
                        activity.getString(R.string.match_factor_sleep)),
                        text(reasons.getChildAt(0), R.id.match_reason_text));
                ViewGroup differences = list.getChildAt(1).findViewById(R.id.match_card_reasons);
                assertEquals(activity.getString(R.string.match_reason_different,
                        activity.getString(R.string.match_factor_cleanliness)),
                        text(differences.getChildAt(1), R.id.match_reason_text));
            });
            tap(R.id.match_filter_faculty);
            cards(screen, "B.B.");
            tap(R.id.match_filter_budget);
            cards(screen, "A.A.", "C.C.");
            tap(R.id.match_filter_all);
            cards(screen, "A.A.", "B.B.", "C.C.");
            openFirst(screen);
            onView(withId(R.id.match_profile_initials)).check(matches(withText("A.A.")));
            screen.onActivity(activity -> {
                ViewGroup factors = activity.findViewById(R.id.match_profile_factors);
                assertEquals(7, factors.getChildCount());
            });
        }
    }

    @Test public void requestReachesOtherStudentAndOnlyRecipientAccepts() throws Exception {
        signIn("self");
        String message = "Would you like to discuss a shared flat?";
        DocumentReference match = document("matches/" + PAIR);
        denied(document("matchProfiles/t21-sample-a"));
        denied(document("users/t21-sample-a/private/contact"));
        try (ActivityScenario<ShellActivity> screen = ActivityScenario.launch(ShellActivity.class)) {
            openTab();
            cards(screen, "A.A.", "B.B.", "C.C.");
            openFirst(screen);
            onView(withId(R.id.match_profile_connect)).perform(click());
            onView(withId(R.id.match_connect_send)).check(matches(not(isEnabled())));
            onView(withId(R.id.match_connect_message)).perform(replaceText(message), closeSoftKeyboard());
            onView(withId(R.id.match_connect_send)).perform(click());
            awaitShown(R.id.match_profile_state);
            DocumentSnapshot pending = read(match);
            assertEquals("requested", pending.getString("statusB"));
            assertEquals("none", pending.getString("statusA"));
            assertEquals(message, pending.getString("messageB"));
            denied(match.update("statusA", "accepted", "updatedAt", FieldValue.serverTimestamp()));
            denied(document("users/t21-sample-a/private/contact"));
        }
        signIn("a");
        RequestsRepository repository = new FirestoreRequestsRepository();
        RequestsRepository.Inbox inbox = request(repository::load);
        assertEquals(1, inbox.received.size());
        ConnectionRequest incoming = inbox.received.get(0);
        assertEquals(ConnectionRequest.Source.MATCH, incoming.source);
        assertEquals(PAIR, incoming.id);
        assertEquals(message, incoming.message);
        RoommateMatchFlowTest.<Void>request(callback -> repository.decide(incoming, true, callback));
        DocumentSnapshot accepted = read(match);
        assertEquals("accepted", accepted.getString("statusA"));
        assertEquals("requested", accepted.getString("statusB"));
        // No Connection worker runs in this suite. Acceptance alone must not unlock contact.
        denied(document("users/t21-sample-self/private/contact"));
    }

    @Test public void declineKeepsContactPrivateAndCannotBeReopened() throws Exception {
        signIn("b");
        RequestsRepository repository = new FirestoreRequestsRepository();
        RequestsRepository.Inbox inbox = request(repository::load);
        assertEquals(1, inbox.received.size());
        ConnectionRequest incoming = inbox.received.get(0);
        assertEquals("t21-sample-a_t21-sample-b", incoming.id);
        RoommateMatchFlowTest.<Void>request(callback -> repository.decide(incoming, false, callback));
        DocumentReference match = document("matches/" + incoming.id);
        assertEquals("rejected", read(match).getString("statusB"));
        denied(match.update("statusB", "accepted", "updatedAt", FieldValue.serverTimestamp()));
        denied(document("users/t21-sample-a/private/contact"));
    }

    private static <T> T request(Consumer<RequestsRepository.Callback<T>> operation) throws Exception {
        CompletableFuture<T> result = new CompletableFuture<>();
        operation.accept(new RequestsRepository.Callback<T>() {
            @Override public void success(T value) { result.complete(value); }
            @Override public void failure(RequestsRepository.Problem problem) {
                result.completeExceptionally(new AssertionError(problem));
            }
        });
        return result.get(15, TimeUnit.SECONDS);
    }

    private static DocumentReference document(String path) {
        return FirebaseFirestore.getInstance().document(path);
    }

    private static void denied(DocumentReference ref) throws Exception {
        denied(ref.get(Source.SERVER));
    }

    private static void denied(Task<?> operation) throws Exception {
        try {
            Tasks.await(operation, 15, TimeUnit.SECONDS);
            fail("Expected Firestore permission denial");
        } catch (ExecutionException expected) {
            assertTrue(expected.getCause() instanceof FirebaseFirestoreException);
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    ((FirebaseFirestoreException) expected.getCause()).getCode());
        }
    }

    private void signIn(String suffix) throws Exception {
        auth.signOut();
        Tasks.await(auth.signInWithEmailAndPassword("t21-sample-" + suffix + "@siswa.um.edu.my",
                "fictional-match-123"), 15, TimeUnit.SECONDS);
    }

    private void openTab() {
        awaitShown(R.id.tab_match);
        onView(withId(R.id.tab_match)).perform(click());
    }

    private void tap(int id) {
        awaitShown(id);
        onView(withId(id)).perform(scrollTo(), click());
    }

    private void question(int title) {
        awaitText(R.id.questions_title, title);
    }

    private void awaitText(int id, int expected) {
        awaitView(id, v -> v.isShown() && v.getContext().getString(expected).contentEquals(((TextView) v).getText()));
    }

    private static void next() {
        onView(withId(R.id.questions_next)).perform(click());
    }

    private static String text(View parent, int id) {
        return ((TextView) parent.findViewById(id)).getText().toString();
    }

    private void cards(ActivityScenario<ShellActivity> screen, String... expected) {
        awaitView(R.id.match_list_cards, v -> v.isShown() && ((ViewGroup) v).getChildCount() == expected.length);
        screen.onActivity(activity -> {
            ViewGroup list = activity.findViewById(R.id.match_list_cards);
            for (int i = 0; i < expected.length; i++) {
                assertEquals(expected[i], text(list.getChildAt(i), R.id.match_card_initials));
            }
        });
    }

    private void openFirst(ActivityScenario<ShellActivity> screen) {
        screen.onActivity(activity -> activity.findViewById(R.id.match_card_open).performClick());
        awaitShown(R.id.match_profile_initials);
    }
}
