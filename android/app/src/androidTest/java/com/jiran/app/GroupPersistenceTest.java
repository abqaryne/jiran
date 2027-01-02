package com.jiran.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import com.jiran.app.data.FirestoreGroupRepository;
import com.jiran.app.data.FirestoreUnitEvaluationRepository;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.data.GroupRepository.Callback;
import com.jiran.app.data.GroupRepository.Loaded;
import com.jiran.app.data.Household;
import com.jiran.app.data.UnitEvaluationRepository;
import com.jiran.app.domain.group.GroupRules;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.RentGroup.MemberStatus;
import com.jiran.app.domain.group.TargetUnit;
import com.jiran.app.domain.unit.EvaluationRules;
import com.jiran.app.domain.unit.UnitEvaluation;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Run only through the disposable group-fixture.cjs on demo-jiran Auth/Firestore emulators and the local Group route. */
@RunWith(AndroidJUnit4.class)
public final class GroupPersistenceTest {
    private static final String AMY = "group-amy";
    private static final String BEN = "group-ben";

    @Test public void twoStudentsFormAndConfirmAGroup() throws Exception {
        assumeTrue(BuildConfig.USE_FIREBASE_EMULATORS);
        assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("groupEmulator")));
        if (android.os.Build.VERSION.SDK_INT >= 37) {
            InstrumentationRegistry.getInstrumentation().getUiAutomation().grantRuntimePermission(
                    InstrumentationRegistry.getInstrumentation().getTargetContext().getPackageName(),
                    "android.permission.ACCESS_LOCAL_NETWORK");
        }
        signIn(AMY);
        GroupRepository amy = new FirestoreGroupRepository();
        Loaded data = call(amy::load);
        assertNull(data.group);
        assertEquals("Ben", data.connections.get(0).name);
        assertFalse(data.connections.get(0).study.isEmpty());
        data = call(back -> amy.create("Fictional group", 2, back));
        assertEquals("Fictional group", data.group.name);
        assertEquals("ALREADY_IN_GROUP", failure(back -> amy.create("", 3, back)));
        String code = data.group.inviteCode;
        data = call(back -> amy.invite(BEN, back));
        assertEquals(Collections.singletonList(BEN), data.invitedUids);

        // Only the Unit with every room free can be chosen.
        List<TargetUnit> units = call(amy::units);
        assertEquals(1, units.size());
        RentGroup empty = data.group;
        data = call(back -> amy.save(GroupRules.target(empty, units.get(0)), back));
        assertEquals("Fictional group-unit", data.group.target.name);

        signIn(BEN);
        GroupRepository ben = new FirestoreGroupRepository();
        assertNull(this.<Loaded>call(ben::load).group);
        assertTrue(Tasks.await(FirebaseFirestore.getInstance().collection("chats/group-amy_group-ben/messages")
                .get(Source.SERVER), 30, TimeUnit.SECONDS).getDocuments().get(0).getString("text").contains(code));
        assertEquals("WRONG_CODE", failure(back -> ben.requestToJoin("ZZZZZ9", back)));
        assertEquals("Amy", this.<Loaded>call(back -> ben.requestToJoin(code, back)).waitingFor);
        // The wait survives a new start, and another code can still be entered.
        assertEquals("Amy", this.<Loaded>call(new FirestoreGroupRepository()::load).waitingFor);
        assertNull(this.<Loaded>call(ben::anotherCode).waitingFor);

        signIn(AMY);
        assertEquals(BEN, this.<Loaded>call(amy::load).group.joinRequests.get(0).uid);
        data = call(back -> amy.answer(BEN, true, back));
        assertEquals(2, data.group.members.size());
        assertTrue("Everyone starts from a split that makes the rent", GroupRules.addsUp(data.group));
        RentGroup old = data.group;
        data = call(back -> amy.save(GroupRules.accept(old, AMY), back));
        assertTrue(data.group.member(AMY).accepted);
        RentGroup accepted = data.group;
        this.<Loaded>call(back -> amy.save(GroupRules.status(accepted, AMY, MemberStatus.IN, ""), back));

        signIn(BEN);
        data = call(ben::load);
        assertEquals("Amy", data.group.member(AMY).person.name);
        assertTrue(data.group.member(AMY).accepted);
        RentGroup seen = data.group;
        data = call(back -> ben.save(GroupRules.swapRooms(seen, AMY, BEN), back));
        assertFalse("New prices void every acceptance", data.group.member(AMY).accepted);
        // What Ben saw before the swap is old now.
        GroupRepository second = new FirestoreGroupRepository();
        RentGroup swapped = this.<Loaded>call(second::load).group;
        data = call(back -> ben.save(GroupRules.swapRooms(swapped, AMY, BEN), back));
        assertEquals("CHANGED", failure(back -> second.save(GroupRules.accept(swapped, BEN), back)));
        RentGroup back2 = data.group;
        data = call(back -> ben.save(GroupRules.status(GroupRules.accept(back2, BEN), BEN, MemberStatus.IN, "Ready"), back));
        assertTrue(data.group.member(BEN).accepted);
        assertEquals("Ready", data.group.member(BEN).note);

        signIn(AMY);
        RentGroup fresh = this.<Loaded>call(amy::load).group;
        data = call(back -> amy.save(GroupRules.accept(fresh, AMY), back));
        assertTrue(GroupRules.canConfirm(data.group));
        RentGroup ready = data.group;
        data = call(back -> amy.save(GroupRules.confirm(ready, BEN), back));
        assertEquals(RentGroup.Status.CONFIRMED, data.group.status);
        assertEquals(BEN, data.group.signerUid);

        assertNull(this.<Loaded>call(amy::leave).group);
        signIn(BEN);
        assertNull("A Group of one dissolves", this.<Loaded>call(ben::load).group);
        anEvaluationOpensForTheGroupThatChoosesIt(amy, ben);
        theGroupBecomesAHousehold(amy, ben);
        FirebaseAuth.getInstance().signOut();
        assertEquals("AUTH", failure(new FirestoreGroupRepository()::load));
    }

    /** E9.1: an Evaluation is private until its owner makes it the Target Unit of the Group. */
    private void anEvaluationOpensForTheGroupThatChoosesIt(GroupRepository amy, GroupRepository ben) throws Exception {
        signIn(AMY);
        RentGroup empty = this.<Loaded>call(back -> amy.create("", 3, back)).group;
        String id = evaluate();
        UnitEvaluation unit = evaluation(id);
        RentGroup chosen = this.<Loaded>call(back -> amy.save(GroupRules.target(empty, unit), back)).group;
        assertEquals(TargetUnit.Source.EVALUATION, chosen.target.source);
        signIn(BEN);
        this.<Loaded>call(back -> ben.requestToJoin(chosen.inviteCode, back));
        signIn(AMY);
        this.<Loaded>call(amy::load);
        this.<Loaded>call(back -> amy.answer(BEN, true, back));
        signIn(BEN);
        RentGroup shared = this.<Loaded>call(ben::load).group;
        assertEquals("Fictional evaluated", shared.target.name);
        assertTrue(GroupRules.addsUp(shared));
        UnitEvaluationRepository.Loaded seen = evaluations(ben);
        assertTrue("Not Ben's own", seen.evaluations.isEmpty());
        assertTrue(seen.isShared(id));
        assertEquals(shared.member(BEN).priceSen, seen.evaluation(id).roomOf(BEN).priceSen);

        // When Ben picks another Unit, only Amy still reads her Evaluation, although she did nothing.
        TargetUnit other = this.<List<TargetUnit>>call(ben::units).get(0);
        this.<Loaded>call(back -> ben.save(GroupRules.target(shared, other), back));
        assertThrows(ExecutionException.class, () -> chosenGroup(id));
        assertNull(evaluations(ben).evaluation(id));
        signIn(AMY);
        assertNotNull(chosenGroup(id));
        RentGroup without = this.<Loaded>call(amy::load).group;
        this.<Loaded>call(back -> amy.save(GroupRules.target(without, unit), back));

        // Another Target Unit chosen by Amy also removes the link, and so does leaving.
        RentGroup now = this.<Loaded>call(amy::load).group;
        assertEquals(now.target.id, id);
        assertNotNull(chosenGroup(id));
        TargetUnit listing = this.<List<TargetUnit>>call(amy::units).get(0);
        RentGroup moved = this.<Loaded>call(back -> amy.save(GroupRules.target(now, listing), back)).group;
        assertNull(chosenGroup(id));
        this.<Loaded>call(back -> amy.save(GroupRules.target(moved, unit), back));
        assertNotNull(chosenGroup(id));
        this.<Loaded>call(amy::leave);
        assertNull(chosenGroup(id));
    }

    /** E7.2: the same members and prices, without typing anything again. */
    private void theGroupBecomesAHousehold(GroupRepository amy, GroupRepository ben) throws Exception {
        signIn(AMY);
        RentGroup empty = this.<Loaded>call(back -> amy.create("", 2, back)).group;
        TargetUnit listing = this.<List<TargetUnit>>call(amy::units).get(0);
        String code = this.<Loaded>call(back -> amy.save(GroupRules.target(empty, listing), back)).group.inviteCode;
        signIn(BEN);
        this.<Loaded>call(back -> ben.requestToJoin(code, back));
        signIn(AMY);
        this.<Loaded>call(amy::load);
        RentGroup both = this.<Loaded>call(back -> amy.answer(BEN, true, back)).group;
        assertEquals("CHANGED", failure(amy::startHousehold));
        this.<Loaded>call(back -> amy.save(GroupRules.status(GroupRules.accept(both, AMY), AMY, MemberStatus.IN, ""), back));
        signIn(BEN);
        RentGroup seen = this.<Loaded>call(ben::load).group;
        RentGroup ready = this.<Loaded>call(back -> ben.save(
                GroupRules.status(GroupRules.accept(seen, BEN), BEN, MemberStatus.IN, ""), back)).group;
        RentGroup confirmed = this.<Loaded>call(back -> ben.save(GroupRules.confirm(ready, AMY), back)).group;
        assertNull(this.<Loaded>call(ben::startHousehold).group);
        for (String uid : new String[] {AMY, BEN}) {
            signIn(uid);
            String id = Tasks.await(FirebaseFirestore.getInstance().document("users/" + uid + "/private/membership")
                    .get(Source.SERVER), 30, TimeUnit.SECONDS).getString("householdId");
            Household household = Tasks.await(FirebaseFirestore.getInstance().document("households/" + id)
                    .get(Source.SERVER), 30, TimeUnit.SECONDS).toObject(Household.class);
            assertEquals(AMY, household.hostUid);
            assertEquals("Fictional group-unit", household.name);
            assertNull("The Listing stays with its Host", household.listingId);
            assertEquals(2, household.memberUids.size());
            assertEquals(Long.valueOf(confirmed.member(uid).priceSen), household.roomPrices.get(uid));
        }
    }

    private static String chosenGroup(String evaluationId) throws Exception {
        return Tasks.await(FirebaseFirestore.getInstance().document("unitEvaluations/" + evaluationId)
                .get(Source.SERVER), 30, TimeUnit.SECONDS).getString("groupId");
    }

    private static UnitEvaluationRepository.Loaded evaluations(GroupRepository groups) throws Exception {
        CompletableFuture<UnitEvaluationRepository.Loaded> loaded = new CompletableFuture<>();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> new FirestoreUnitEvaluationRepository(groups).load(
                new UnitEvaluationRepository.Callback<UnitEvaluationRepository.Loaded>() {
                    @Override public void success(UnitEvaluationRepository.Loaded value) { loaded.complete(value); }
                    @Override public void failure(UnitEvaluationRepository.Problem problem) {
                        loaded.completeExceptionally(new AssertionError(problem));
                    }
                }));
        return loaded.get(30, TimeUnit.SECONDS);
    }

    private static UnitEvaluation evaluation(String id) {
        UnitEvaluation made = EvaluationRules.create("Fictional evaluated", "fictional-area", 120000, null, 1, 1, 0);
        return new UnitEvaluation(id, made.buildingName, made.areaId, made.rentSen, made.depositSen, made.rooms);
    }

    private static String evaluate() throws Exception {
        CompletableFuture<String> id = new CompletableFuture<>();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                new FirestoreUnitEvaluationRepository(new GroupRepository.Unavailable()).create(evaluation(""),
                        new UnitEvaluationRepository.Callback<String>() {
                            @Override public void success(String value) { id.complete(value); }
                            @Override public void failure(UnitEvaluationRepository.Problem problem) {
                                id.completeExceptionally(new AssertionError(problem));
                            }
                        }));
        return id.get(30, TimeUnit.SECONDS);
    }

    private static void signIn(String uid) throws Exception {
        Tasks.await(FirebaseAuth.getInstance().signInWithEmailAndPassword(uid + "@siswa.um.edu.my",
                "fictional-local-test-password"), 30, TimeUnit.SECONDS);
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
            @Override public void failure(GroupRepository.Problem problem) {
                failure.complete(problem.name());
                result.completeExceptionally(new AssertionError(problem));
            }
        }));
    }
}
