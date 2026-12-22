package com.jiran.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeTrue;

import android.os.Bundle;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.jiran.app.data.AiReportRepository;
import com.jiran.app.data.FirestoreAiReportRepository;
import com.jiran.app.domain.ai.AiFeature;
import com.jiran.app.domain.ai.AiReport;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;

/** E8.4: a report against the Firestore emulator and its Rules, online and offline. Needs a verified UM test account. */
@RunWith(AndroidJUnit4.class)
public final class AiReportIntegrationTest {
    private final BlockingQueue<String> answers = new LinkedBlockingQueue<>();

    private void send(String outputId) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> new FirestoreAiReportRepository().send(
                new AiReport(AiFeature.CONTRACT_CHECK, outputId, "Fictional note: clause 4 is marked OK."),
                new AiReportRepository.Callback() {
                    @Override public void sent() { answers.add("sent"); }

                    @Override public void queued() { answers.add("queued"); }

                    @Override public void failed(AiReportRepository.Problem problem) { answers.add("failed " + problem); }
                }));
    }

    private String answer() throws InterruptedException { return answers.poll(30, TimeUnit.SECONDS); }

    @Test public void sendsOnlineQueuesOfflineAndReportsARefusal() throws Exception {
        assumeTrue(BuildConfig.USE_FIREBASE_EMULATORS);
        Bundle args = InstrumentationRegistry.getArguments();
        String email = args.getString("umEmail");
        String password = args.getString("umPassword");
        assumeTrue(email != null && password != null);
        Tasks.await(FirebaseAuth.getInstance().signInWithEmailAndPassword(email, password), 30, TimeUnit.SECONDS);
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        // The first connection after a cold start can take longer than the 5 s wait, so "queued" may come first.
        send(null);
        String first = answer();
        assertEquals("sent", "queued".equals(first) ? answer() : first);

        send("missing-check");
        assertEquals("failed FAILED", answer());

        Tasks.await(db.disableNetwork(), 10, TimeUnit.SECONDS);
        try {
            send(null);
            assertEquals("queued", answer());
        } finally {
            Tasks.await(db.enableNetwork(), 10, TimeUnit.SECONDS);
        }
        assertEquals("sent", answer());
    }
}
