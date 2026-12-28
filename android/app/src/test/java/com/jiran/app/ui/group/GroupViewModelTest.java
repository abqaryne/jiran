package com.jiran.app.ui.group;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.domain.group.GroupRules;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.TargetUnit;
import java.util.Collections;
import java.util.List;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

/** E9.2: loading, a refused change and double taps. */
public class GroupViewModelTest {
    @Rule public final InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private static final class Fake implements GroupRepository {
        Callback<Loaded> last;
        int calls;
        private void keep(Callback<Loaded> callback) {
            last = callback;
            calls++;
        }
        @Override public boolean sample() { return true; }
        @Override public void load(Callback<Loaded> callback) { keep(callback); }
        @Override public void create(String name, int max, Callback<Loaded> callback) { keep(callback); }
        @Override public void newCode(Callback<Loaded> callback) { keep(callback); }
        @Override public void requestToJoin(String code, Callback<Loaded> callback) { keep(callback); }
        @Override public void anotherCode(Callback<Loaded> callback) { keep(callback); }
        @Override public void invite(String uid, Callback<Loaded> callback) { keep(callback); }
        @Override public void answer(String uid, boolean accept, Callback<Loaded> callback) { keep(callback); }
        @Override public void leave(Callback<Loaded> callback) { keep(callback); }
        @Override public void startHousehold(Callback<Loaded> callback) { keep(callback); }
        @Override public void save(RentGroup group, Callback<Loaded> callback) { keep(callback); }
        @Override public void units(Callback<List<TargetUnit>> callback) { callback.success(Collections.emptyList()); }
    }

    private Fake fake;
    private GroupViewModel model;

    @Before public void setUp() {
        fake = new Fake();
        model = new GroupViewModel(fake);
    }

    private static GroupRepository.Loaded loaded(int max) {
        return new GroupRepository.Loaded("me", GroupRules.create(new RentGroup.Person("me", "You", ""), "", max), null,
                Collections.emptyList(), Collections.emptyList());
    }

    @Test public void startingTheHouseholdOpensTheUnitTabOnlyAfterTheServerSaidYes() {
        model.load();
        fake.last.success(loaded(4));
        int[] opened = {0};
        model.startHousehold(() -> opened[0]++);
        model.startHousehold(() -> opened[0]++);
        assertEquals("A double tap sends one request", 2, fake.calls);
        fake.last.failure(GroupRepository.Problem.IN_HOUSEHOLD);
        assertEquals(0, opened[0]);
        assertEquals(GroupRepository.Problem.IN_HOUSEHOLD, model.takeProblem());
        assertNotNull(model.data().group);
        model.startHousehold(() -> opened[0]++);
        fake.last.success(new GroupRepository.Loaded("me", null, null, Collections.emptyList(), Collections.emptyList()));
        assertEquals(1, opened[0]);
        assertNull(model.data().group);
    }

    @Test public void failedFirstLoadShowsAnErrorAndRetryWorks() {
        model.load();
        assertEquals(GroupViewModel.State.LOADING, model.state());
        fake.last.failure(GroupRepository.Problem.NETWORK);
        assertEquals(GroupViewModel.State.ERROR, model.state());
        model.load();
        fake.last.success(loaded(4));
        assertEquals(GroupViewModel.State.READY, model.state());
    }

    @Test public void releaseBuildSaysNotAvailable() {
        GroupViewModel release = new GroupViewModel(new GroupRepository.Unavailable());
        release.load();
        assertEquals(GroupViewModel.State.UNAVAILABLE, release.state());
    }

    @Test public void refusedChangeKeepsTheOldGroupAndReportsOnce() {
        model.load();
        fake.last.success(loaded(4));
        boolean[] done = {false};
        model.save(GroupRules.changeMax(model.data().group, 6), () -> done[0] = true);
        assertTrue(model.busy());
        fake.last.failure(GroupRepository.Problem.NETWORK);
        assertFalse(done[0]);
        assertEquals(4, model.data().group.maxMembers);
        assertEquals(GroupRepository.Problem.NETWORK, model.takeProblem());
        assertNull(model.takeProblem());
    }

    @Test public void aGroupChangedByAnotherMemberIsLoadedAgain() {
        model.load();
        fake.last.success(loaded(4));
        model.save(GroupRules.changeMax(model.data().group, 6));
        fake.last.failure(GroupRepository.Problem.CHANGED);
        assertEquals(3, fake.calls);
        assertEquals(GroupRepository.Problem.CHANGED, model.takeProblem());
        fake.last.success(loaded(5));
        assertEquals(5, model.data().group.maxMembers);
    }

    @Test public void secondTapWhileSavingIsIgnored() {
        model.create("", 4, null);
        model.create("", 4, null);
        assertEquals(1, fake.calls);
        fake.last.success(loaded(4));
        assertNotNull(model.data().group);
        assertFalse(model.busy());
    }
}
