package com.jiran.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import com.jiran.app.data.FirestoreUnitEvaluationRepository;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.data.UnitEvaluationRepository;
import com.jiran.app.data.UnitEvaluationRepository.Callback;
import com.jiran.app.data.UnitEvaluationRepository.Loaded;
import com.jiran.app.domain.unit.EvaluationRules;
import com.jiran.app.domain.unit.UnitEvaluation;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Run only with the disposable evaluation-fixture.cjs on demo-jiran Auth/Firestore emulators. */
@RunWith(AndroidJUnit4.class)
public final class UnitEvaluationPersistenceTest {
    @Test public void savesOnlyExactPricesAndRemembersTheComparison() throws Exception {
        assumeTrue(BuildConfig.USE_FIREBASE_EMULATORS);
        assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("evaluationEmulator")));
        if (android.os.Build.VERSION.SDK_INT >= 37) {
            InstrumentationRegistry.getInstrumentation().getUiAutomation().grantRuntimePermission(
                    InstrumentationRegistry.getInstrumentation().getTargetContext().getPackageName(),
                    "android.permission.ACCESS_LOCAL_NETWORK");
        }
        FirebaseAuth auth = FirebaseAuth.getInstance();
        Tasks.await(auth.signInWithEmailAndPassword("evaluation-fixture@siswa.um.edu.my",
                "fictional-local-test-password"), 30, TimeUnit.SECONDS);
        String me = auth.getCurrentUser().getUid();
        try {
            UnitEvaluationRepository first = repository();
            // The Evaluation of another student is not in the answer.
            assertEquals(Collections.emptyList(), this.<Loaded>call(first::load).evaluations);
            String id = create(first, "Fictional A", 30000L);
            String second = create(first, "Fictional B", null);
            Loaded loaded = call(repository()::load);
            assertEquals(2, loaded.evaluations.size());
            assertEquals(Arrays.asList(id, second), loaded.comparison);
            assertNull(loaded.evaluation(second).depositSen);

            DocumentSnapshot saved = document(id);
            assertEquals(me, saved.getString("createdByUid"));
            assertEquals(Double.valueOf(3.11), saved.getDouble("lat"));
            long days = TimeUnit.SECONDS.toDays(saved.getTimestamp("expiresAt").getSeconds()
                    - saved.getTimestamp("createdAt").getSeconds() + 3600);
            assertEquals(90, days);

            UnitEvaluation picked = EvaluationRules.pick(loaded.evaluation(id), 0, me);
            loaded = call(back -> first.save(picked, back));
            assertNotNull(loaded.evaluation(id).roomOf(me));
            Object rooms = document(id).get("rooms");

            // Prices that do not add up stay on this phone and are not in the database.
            long master = picked.rooms.get(0).priceSen;
            UnitEvaluation cheaper = EvaluationRules.price(picked, 0, master - 1000);
            loaded = call(back -> first.save(cheaper, back));
            assertEquals(master - 1000, loaded.evaluation(id).rooms.get(0).priceSen);
            assertEquals(rooms, document(id).get("rooms"));
            UnitEvaluation exact = EvaluationRules.price(cheaper, 1, cheaper.rooms.get(1).priceSen + 1000);
            this.<Loaded>call(back -> first.save(exact, back));
            loaded = call(repository()::load);
            assertEquals(master - 1000, loaded.evaluation(id).rooms.get(0).priceSen);
            assertTrue(EvaluationRules.addsUp(loaded.evaluation(id)));

            // Taking a Unit out of the comparison does not delete it, and a new start remembers it.
            this.<Loaded>call(back -> first.compare(id, null, false, back));
            loaded = call(repository()::load);
            assertEquals(Collections.singletonList(second), loaded.comparison);
            assertEquals(2, loaded.evaluations.size());
        } finally {
            auth.signOut();
        }
        assertEquals("UNAVAILABLE", failure(repository()::load));
    }

    private static UnitEvaluationRepository repository() {
        return new FirestoreUnitEvaluationRepository(new GroupRepository.Unavailable());
    }

    private String create(UnitEvaluationRepository repository, String name, Long deposit) throws Exception {
        return call(back -> repository.create(EvaluationRules.create(name, "fictional-area", 150000, deposit, 1, 1, 1),
                back));
    }

    private static DocumentSnapshot document(String id) throws Exception {
        return Tasks.await(FirebaseFirestore.getInstance().document("unitEvaluations/" + id).get(Source.SERVER),
                30, TimeUnit.SECONDS);
    }

    private <T> T call(Consumer<Callback<T>> action) throws Exception {
        CompletableFuture<T> result = new CompletableFuture<>();
        run(action, result, new CompletableFuture<>());
        return result.get(30, TimeUnit.SECONDS);
    }

    private String failure(Consumer<Callback<Loaded>> action) throws Exception {
        CompletableFuture<String> problem = new CompletableFuture<>();
        run(action, new CompletableFuture<>(), problem);
        return problem.get(30, TimeUnit.SECONDS);
    }

    private static <T> void run(Consumer<Callback<T>> action, CompletableFuture<T> result,
            CompletableFuture<String> failure) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> action.accept(new Callback<T>() {
            @Override public void success(T value) { result.complete(value); }
            @Override public void failure(UnitEvaluationRepository.Problem problem) {
                failure.complete(problem.name());
                result.completeExceptionally(new AssertionError(problem));
            }
        }));
    }
}
