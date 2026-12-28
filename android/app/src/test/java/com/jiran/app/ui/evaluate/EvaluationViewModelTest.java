package com.jiran.app.ui.evaluate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.AreaSource;
import com.jiran.app.data.CommuteSummary;
import com.jiran.app.data.SampleCommutes;
import com.jiran.app.data.UnitEvaluationRepository;
import com.jiran.app.domain.group.TargetUnit;
import com.jiran.app.domain.unit.EvaluationRules;
import com.jiran.app.domain.unit.UnitEvaluation;
import java.util.Collections;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

public class EvaluationViewModelTest {
    @Rule public final InstantTaskExecutorRule instant = new InstantTaskExecutorRule();
    private final Fake repository = new Fake();
    private final UnitEvaluation unit = EvaluationRules.create("B", "a", 150000, null, 1, 1, 1).withId("e");
    private EvaluationViewModel model;

    @Before public void setUp() { model = new EvaluationViewModel(repository); }

    @Test public void aFailedFirstLoadCanBeTriedAgain() {
        model.load();
        repository.loaded.failure(UnitEvaluationRepository.Problem.NETWORK);
        assertTrue(model.failed());
        assertFalse(model.takeSaveFailed());
        model.load();
        repository.loaded.success(loaded(unit));
        assertFalse(model.failed());
    }

    @Test public void aRefusedSaveKeepsTheConfirmedEvaluationAndSaysSoOnce() {
        model.load();
        repository.loaded.success(loaded(unit));
        model.save(EvaluationRules.pick(unit, 0, "me"));
        assertTrue(model.busy());
        repository.loaded.failure(UnitEvaluationRepository.Problem.NETWORK);
        assertSame(unit, model.data().evaluation("e"));
        assertTrue(model.takeSaveFailed());
        assertFalse(model.takeSaveFailed());
    }

    @Test public void aDoubleTapCreatesOneEvaluation() {
        StringBuilder opened = new StringBuilder();
        model.create(unit, opened::append);
        model.create(unit, opened::append);
        assertEquals(1, repository.creates);
        repository.created.success("new");
        assertEquals("new", opened.toString());
    }

    @Test public void theOwnCommuteIsAskedOnceAndSurvivesALaterSave() {
        model.loadCommute("e");
        assertEquals(0, repository.commutes);
        model.load();
        repository.loaded.success(loaded(unit));
        model.loadCommute("e");
        model.loadCommute("e");
        assertEquals(1, repository.commutes);
        assertTrue(model.commuteLoading("e"));
        CommuteSummary summary = SampleCommutes.summary(34);
        repository.commute.success(summary);
        assertFalse(model.commuteLoading("e"));
        assertSame(summary, model.data().commute("e", "me"));
        model.save(unit);
        repository.loaded.success(loaded(unit));
        assertSame(summary, model.data().commute("e", "me"));
    }

    @Test public void aFailedCommuteLeavesTheEvaluationWithoutAnEstimate() {
        model.load();
        repository.loaded.success(loaded(unit));
        model.loadCommute("e");
        repository.commute.failure(UnitEvaluationRepository.Problem.UNAVAILABLE);
        assertFalse(model.commuteLoading("e"));
        assertNull(model.data().commute("e", "me"));
        assertFalse(model.takeSaveFailed());
    }

    @Test public void theGroupVersionReplacesTheOwnOneAndIsListedOnce() {
        UnitEvaluation group = EvaluationRules.pick(unit, 0, "me");
        UnitEvaluationRepository.Loaded mine = shared(Collections.singletonList(unit), group);
        assertSame(group, mine.evaluation("e"));
        assertEquals(Collections.singletonList(group), mine.all());
        UnitEvaluationRepository.Loaded other = shared(Collections.emptyList(), group);
        assertTrue(other.withMine(Collections.emptyMap()).isShared("e"));
        assertEquals(Collections.singletonList(group), other.all());
        assertTrue("Not among the student's own", other.evaluations.isEmpty());
        assertFalse(loaded(unit).isShared("e"));
    }

    private static UnitEvaluationRepository.Loaded shared(java.util.List<UnitEvaluation> own, UnitEvaluation group) {
        return new UnitEvaluationRepository.Loaded("me", Collections.emptyList(), own, group, Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList());
    }

    private static UnitEvaluationRepository.Loaded loaded(UnitEvaluation unit) {
        return new UnitEvaluationRepository.Loaded("me", Collections.emptyList(), Collections.singletonList(unit),
                Collections.emptyMap(), Collections.emptyList(), Collections.emptyList());
    }

    private static final class Fake implements UnitEvaluationRepository {
        Callback<Loaded> loaded;
        Callback<String> created;
        int creates;

        Callback<CommuteSummary> commute;
        int commutes;

        @Override public AreaSource areas() { return null; }
        @Override public void commute(String id, Callback<CommuteSummary> callback) {
            commutes++;
            commute = callback;
        }
        @Override public void load(Callback<Loaded> callback) { loaded = callback; }
        @Override public void create(UnitEvaluation unit, Callback<String> callback) {
            creates++;
            created = callback;
        }
        @Override public void save(UnitEvaluation unit, Callback<Loaded> callback) { loaded = callback; }
        @Override public void compare(String id, TargetUnit listing, boolean add, Callback<Loaded> callback) {
            loaded = callback;
        }
    }
}
