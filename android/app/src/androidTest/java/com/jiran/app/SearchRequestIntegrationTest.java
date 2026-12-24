package com.jiran.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeTrue;

import android.os.Bundle;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.jiran.app.data.SearchRequestRepository;
import com.jiran.app.data.WorkerSearchRequestRepository;
import com.jiran.app.domain.rooms.SearchReading;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * E3.5: the app against the real Worker route with a fake AI (backend/scripts/search-worker-local.cjs) and the Auth
 * emulator. Needs a verified UM test account and {@code -PlistingApiBaseUrl=http://127.0.0.1:8787}.
 */
@RunWith(AndroidJUnit4.class)
public final class SearchRequestIntegrationTest {
    private final BlockingQueue<String> answers = new LinkedBlockingQueue<>();

    private String ask(String text) throws InterruptedException {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> new WorkerSearchRequestRepository().read(text,
                "en", new SearchRequestRepository.Callback() {
                    @Override public void understood(SearchReading reading) {
                        answers.add(reading.filter.maxBudgetSen + " " + reading.filter.roomTypes + " "
                                + reading.filter.maxTravelMinutes + " " + reading.unmatched);
                    }

                    @Override public void failed(SearchRequestRepository.Problem problem) { answers.add("" + problem); }
                }));
        return answers.poll(30, TimeUnit.SECONDS);
    }

    @Test public void readsFiltersReportsAFailureAndNeedsALogin() throws Exception {
        assumeTrue(BuildConfig.USE_FIREBASE_EMULATORS && !BuildConfig.LISTING_API_BASE_URL.isEmpty());
        Bundle args = InstrumentationRegistry.getArguments();
        String email = args.getString("umEmail");
        String password = args.getString("umPassword");
        assumeTrue(email != null && password != null);
        FirebaseAuth.getInstance().signOut();
        assertEquals("SIGN_IN", ask("quiet room under RM550"));

        Tasks.await(FirebaseAuth.getInstance().signInWithEmailAndPassword(email, password), 30, TimeUnit.SECONDS);
        assertEquals("55000 [small, medium] 30 [quiet]", ask("quiet room under RM550"));
        assertEquals("UNAVAILABLE", ask("please fail"));
    }
}
