package com.jiran.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.jiran.app.data.Chore;
import com.jiran.app.data.Expense;
import com.jiran.app.data.FirestoreHouseholdRepository;
import com.jiran.app.data.Household;
import com.jiran.app.data.HouseholdRepository;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;

/** E7.2 persistence. Seed t21-household-fixture.cjs before the suite. */
@RunWith(AndroidJUnit4.class)
public final class HouseholdFlowTest extends DemoStudentFixture {
    private static final String HOME = "t21-household";
    private static final String HOST = "t21-host";
    private static final String MEMBER = "t21-member";

    @Test public void standaloneMembershipIsExclusiveUntilClosure() throws Exception {
        String uid = createVerifiedStudent("solo" + System.nanoTime() + "@siswa.um.edu.my");
        HouseholdRepository repo = new FirestoreHouseholdRepository();
        String id = await(repo.createStandalone("First Unit", null));
        Household first = await(repo.load(id));
        assertEquals(uid, first.hostUid);
        assertEquals(Collections.singletonList(uid), first.memberUids);
        assertTrue(first.inviteCode.matches("[A-Z0-9]{6}"));
        denied(repo.createStandalone("Duplicate", null));
        await(repo.close(id));
        Household closed = await(repo.load(id));
        assertEquals("closed", closed.status);
        assertNotNull(closed.closedAt);
        denied(repo.close(id));
        String next = await(repo.createStandalone("Next Unit", null));
        assertEquals(next, read(FirebaseFirestore.getInstance()
                .document("users/" + uid + "/private/membership")).getString("householdId"));
    }

    @Test public void bothMembersReadOneExactSplitAndSettlement() throws Exception {
        HouseholdRepository host = login(HOST);
        Expense bill = new Expense();
        bill.householdId = HOME;
        bill.expenseId = "t21-groceries";
        bill.description = "Groceries";
        bill.date = new Date();
        bill.amountSen = 6000;
        bill.paidByUid = HOST;
        bill.splitAmong = Arrays.asList(new Expense.Share(HOST, 3000), new Expense.Share(MEMBER, 3000));
        await(host.createExpense(bill));
        denied(host.createExpense(bill));
        HouseholdRepository member = login(MEMBER);
        List<Expense> bills = await(member.expenses(HOME));
        assertEquals(1, bills.size());
        Expense saved = bills.get(0);
        assertEquals(HOST, saved.paidByUid);
        assertEquals(6000, saved.amountSen);
        assertEquals(2, saved.splitAmong.size());
        assertEquals(HOST, saved.splitAmong.get(0).uid);
        assertEquals(MEMBER, saved.splitAmong.get(1).uid);
        for (Expense.Share share : saved.splitAmong) {
            assertEquals(3000, share.shareSen);
        }
        saved.settled = true;
        await(member.updateExpense(saved));
        assertTrue(await(login(HOST).expenses(HOME)).get(0).settled);
    }

    @Test public void weeklyChorePersistsAcrossMemberSessions() throws Exception {
        HouseholdRepository host = login(HOST);
        Chore chore = new Chore();
        chore.householdId = HOME;
        chore.choreId = "t21-kitchen";
        chore.task = "Clean kitchen";
        chore.rotation = Arrays.asList(HOST, MEMBER);
        chore.currentUid = MEMBER;
        chore.frequency = "weekly";
        chore.dueDate = new Date(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(7));
        await(host.createChore(chore));
        HouseholdRepository member = login(MEMBER);
        Chore saved = await(member.chores(HOME)).get(0);
        assertEquals(chore.rotation, saved.rotation);
        assertEquals(MEMBER, saved.currentUid);
        assertEquals("weekly", saved.frequency);
        assertEquals(chore.dueDate, saved.dueDate);
        saved.done = true;
        await(member.updateChore(saved));
        assertTrue(await(login(HOST).chores(HOME)).get(0).done);
    }

    @Test public void memberChoosesTheAreaAndTheOtherMemberSeesIt() throws Exception {
        await(login(MEMBER).setArea(HOME, "kerinchi"));
        assertEquals("kerinchi", await(login(HOST).load(HOME)).areaId);
        createVerifiedStudent("area" + System.nanoTime() + "@siswa.um.edu.my");
        denied(new FirestoreHouseholdRepository().setArea(HOME, "pantai_dalam"));
        assertEquals("kerinchi", await(login(HOST).load(HOME)).areaId);
    }

    @Test public void outsiderCannotReadHouseholdOrSharedRecords() throws Exception {
        createVerifiedStudent("outside" + System.nanoTime() + "@siswa.um.edu.my");
        HouseholdRepository outsider = new FirestoreHouseholdRepository();
        denied(outsider.load(HOME));
        denied(outsider.expenses(HOME));
        denied(outsider.chores(HOME));
    }

    @Test public void memberCannotCloseOrReplaceRulesDirectly() throws Exception {
        HouseholdRepository member = login(MEMBER);
        denied(member.close(HOME));
        denied(FirebaseFirestore.getInstance().document("households/" + HOME).update(
                "rules", Collections.singletonList(Collections.singletonMap("text", "Quiet after 10 pm")),
                "updatedAt", FieldValue.serverTimestamp()));
        Household home = await(member.load(HOME));
        assertTrue(home.rules.isEmpty());
        assertEquals("active", home.status);
    }

    private HouseholdRepository login(String uid) throws Exception {
        auth.signOut();
        assertEquals(uid, await(auth.signInWithEmailAndPassword(uid + "@siswa.um.edu.my", PASSWORD))
                .getUser().getUid());
        return new FirestoreHouseholdRepository();
    }

    private static <T> T await(Task<T> task) throws Exception {
        return Tasks.await(task, 15, TimeUnit.SECONDS);
    }

    private static void denied(Task<?> task) throws Exception {
        try {
            await(task);
            fail("Expected permission denial");
        } catch (ExecutionException error) {
            assertTrue(error.toString(), error.getCause() instanceof FirebaseFirestoreException);
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    ((FirebaseFirestoreException) error.getCause()).getCode());
        }
    }
}
