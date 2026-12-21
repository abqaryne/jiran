package com.jiran.app.ui.match;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.MatchListRepository;
import com.jiran.app.domain.match.MatchCandidate;
import com.jiran.app.domain.match.MatchCandidate.Side;
import com.jiran.app.domain.match.MatchRanking;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Rule;
import org.junit.Test;

public final class MatchListViewModelTest {
    @Rule public InstantTaskExecutorRule instant = new InstantTaskExecutorRule();

    private static final class Fake implements MatchListRepository {
        Callback<Loaded> load;
        Callback<Void> write;
        String message;
        int loads;
        int connects;
        int passes;
        @Override public void load(Callback<Loaded> callback) {
            loads++;
            load = callback;
        }
        @Override public void connect(MatchCandidate match, String text, Callback<Void> callback) {
            connects++;
            message = text;
            write = callback;
        }
        @Override public void pass(MatchCandidate match, Callback<Void> callback) {
            passes++;
            write = callback;
        }
    }

    private final Fake repository = new Fake();

    private static MatchCandidate match(String uid, Integer score) {
        return new MatchCandidate("m-" + uid, uid, "SA", "FSKTM", 2, null, score, null, null, Side.NONE, Side.NONE,
                null, 0);
    }

    private MatchListViewModel loaded(MatchCandidate... matches) {
        MatchListViewModel model = new MatchListViewModel(repository);
        model.load();
        assertEquals(MatchListViewModel.State.LOADING, model.state());
        repository.load.success(new MatchListRepository.Loaded("FSKTM", Arrays.asList(matches)));
        return model;
    }

    @Test public void loadShowsTheRankedListOrEmpty() {
        MatchListViewModel model = loaded(match("b", 7000), match("a", 9000));
        assertEquals(MatchListViewModel.State.LIST, model.state());
        assertEquals("a", model.visible().get(0).otherUid);
        assertEquals(MatchListViewModel.State.EMPTY, loaded().state());
    }

    @Test public void loadFailureShowsErrorOrSignIn() {
        MatchListViewModel model = new MatchListViewModel(repository);
        model.load();
        repository.load.failure(MatchListRepository.Problem.NETWORK);
        assertEquals(MatchListViewModel.State.ERROR, model.state());
        model.load();
        repository.load.failure(MatchListRepository.Problem.SIGN_IN_REQUIRED);
        assertEquals(MatchListViewModel.State.AUTH, model.state());
    }

    @Test public void connectNeedsAMessageAndSendsOnce() {
        MatchListViewModel model = loaded(match("a", 9000));
        assertFalse(model.connect("m-a", "   "));
        assertTrue(model.connect("m-a", "  Hi!   Want to chat?  "));
        assertFalse(model.connect("m-a", "Again"));
        assertEquals(1, repository.connects);
        assertEquals("Hi! Want to chat?", repository.message);
        assertTrue(model.busy("m-a"));
        repository.write.success(null);
        assertEquals(MatchCandidate.State.REQUESTED, model.find("m-a").state());
        assertEquals(MatchListViewModel.Notice.SENT, model.takeNotice());
        assertFalse(model.connect("m-a", "Hello"));
    }

    @Test public void passHidesTheMatchAndTheLastOneLeavesEmpty() {
        MatchListViewModel model = loaded(match("a", 9000));
        model.pass("m-a");
        repository.write.success(null);
        assertTrue(model.visible().isEmpty());
        assertEquals(MatchListViewModel.State.EMPTY, model.state());
        assertEquals(MatchListViewModel.Notice.PASSED, model.takeNotice());
    }

    @Test public void deniedWriteReloadsAndNetworkKeepsTheMatch() {
        MatchListViewModel model = loaded(match("a", 9000));
        model.connect("m-a", "Hi");
        repository.write.failure(MatchListRepository.Problem.NETWORK);
        assertEquals(MatchListViewModel.Notice.FAILED, model.takeNotice());
        assertEquals(MatchCandidate.State.OPEN, model.find("m-a").state());
        assertFalse(model.busy("m-a"));
        model.pass("m-a");
        repository.write.failure(MatchListRepository.Problem.CHANGED);
        assertEquals(MatchListViewModel.Notice.CHANGED, model.takeNotice());
        assertEquals(2, repository.loads);
    }

    @Test public void filterWithNoResultKeepsTheListState() {
        MatchListViewModel model = loaded(match("a", 9000));
        model.filter(MatchRanking.Filter.SIMILAR_BUDGET);
        assertEquals(MatchListViewModel.State.LIST, model.state());
        assertTrue(model.filteredOut());
        model.filter(MatchRanking.Filter.ALL);
        assertEquals(Collections.singletonList(model.find("m-a")), model.visible());
    }
}
