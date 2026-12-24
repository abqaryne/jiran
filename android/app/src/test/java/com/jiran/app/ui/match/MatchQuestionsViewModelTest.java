package com.jiran.app.ui.match;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.MatchProfileRepository;
import com.jiran.app.domain.match.MatchAnswers;
import org.junit.Rule;
import org.junit.Test;

public final class MatchQuestionsViewModelTest {
    @Rule public InstantTaskExecutorRule instant = new InstantTaskExecutorRule();

    private static final class Fake implements MatchProfileRepository {
        MatchProfileRepository.Callback<Loaded> load;
        MatchProfileRepository.Callback<Void> save;
        MatchAnswers saved;
        int saves;
        int finished;
        @Override public void answersFinished() { finished++; }
        @Override public void load(Callback<Loaded> callback) { load = callback; }
        @Override public void save(MatchAnswers answers, Callback<Void> callback) {
            saved = answers;
            saves++;
            save = callback;
        }
    }

    private final Fake repository = new Fake();

    private MatchQuestionsViewModel loaded(MatchAnswers answers, boolean exists) {
        MatchQuestionsViewModel model = new MatchQuestionsViewModel(repository);
        repository.load.success(new MatchProfileRepository.Loaded(answers, exists, 40000L, 60000L));
        return model;
    }

    @Test public void eachNextSavesTheDraftAndMovesOn() {
        MatchQuestionsViewModel model = loaded(new MatchAnswers(), false);
        assertFalse(model.canNext());
        model.sleep(MatchAnswers.Sleep.AFTER_1AM);
        model.next();
        assertEquals(MatchQuestionsViewModel.State.SAVING, model.state());
        assertEquals(Integer.valueOf(120), repository.saved.sleep);
        repository.save.success(null);
        assertEquals(1, model.index());
        model.scale(5);
        assertFalse(model.canNext());
        model.scale(4);
        assertTrue(model.canNext());
    }

    @Test public void leavingKeepsADraftAndResumesAtTheFirstGap() {
        MatchQuestionsViewModel model = loaded(new MatchAnswers(), false);
        model.sleep(MatchAnswers.Sleep.BEFORE_11PM);
        model.close();
        assertEquals(1, repository.saves);
        repository.save.success(null);
        assertEquals(MatchQuestionsViewModel.State.CLOSED, model.state());
        MatchQuestionsViewModel resumed = loaded(repository.saved, true);
        assertEquals(1, resumed.index());
        MatchQuestionsViewModel untouched = loaded(new MatchAnswers(), false);
        untouched.close();
        assertEquals(MatchQuestionsViewModel.State.CLOSED, untouched.state());
        assertEquals(1, repository.saves);
    }

    @Test public void budgetDefaultsToTheProfileAndRejectsAWrongRange() {
        MatchQuestionsViewModel model = loaded(new MatchAnswers(), false);
        assertEquals("400", model.budgetMinText());
        assertEquals("600", model.budgetMaxText());
        model.budget("700", "600");
        assertTrue(model.budgetRangeError());
        assertNull(model.answers().budgetMinSen);
        model.budget("450.50", "600");
        assertFalse(model.budgetRangeError());
        assertEquals(Long.valueOf(45050), model.answers().budgetMinSen);
    }

    @Test public void retakeStartsAtTheFirstQuestionAndReplacesAllAnswers() {
        MatchAnswers previous = new MatchAnswers();
        previous.sleep = 0;
        previous.cleanliness = 1;
        previous.noise = 1;
        previous.cooking = 1;
        previous.smoking = true;
        previous.pets = false;
        previous.budgetMinSen = 30000L;
        previous.budgetMaxSen = 50000L;
        MatchQuestionsViewModel model = loaded(previous, true);
        assertEquals(0, model.index());
        model.sleep(MatchAnswers.Sleep.BEFORE_11PM);
        model.next();
        assertEquals(Integer.valueOf(1350), repository.saved.sleep);
        assertEquals(Long.valueOf(30000), repository.saved.budgetMinSen);
    }

    @Test public void failedSaveStaysOnTheQuestionAndCanRetry() {
        MatchQuestionsViewModel model = loaded(new MatchAnswers(), false);
        model.sleep(MatchAnswers.Sleep.AFTER_1AM);
        model.next();
        repository.save.failure(MatchProfileRepository.Problem.NETWORK);
        assertEquals(MatchQuestionsViewModel.State.SAVE_ERROR, model.state());
        assertEquals(0, model.index());
        assertTrue(model.canNext());
        model.next();
        repository.save.success(null);
        assertEquals(1, model.index());
    }

    @Test public void lastQuestionFinishesAndSignOutLeaves() {
        MatchAnswers almost = new MatchAnswers();
        almost.sleep = 0;
        almost.cleanliness = 2;
        almost.noise = 2;
        almost.cooking = 2;
        almost.smoking = false;
        almost.pets = false;
        MatchQuestionsViewModel model = loaded(almost, true);
        assertEquals(6, model.index());
        assertTrue(model.last());
        model.next();
        repository.save.success(null);
        assertEquals(MatchQuestionsViewModel.State.DONE, model.state());
        MatchQuestionsViewModel signedOut = new MatchQuestionsViewModel(repository);
        repository.load.failure(MatchProfileRepository.Problem.SIGN_IN_REQUIRED);
        assertEquals(MatchQuestionsViewModel.State.AUTH, signedOut.state());
    }

    private static MatchAnswers all() {
        MatchAnswers answers = new MatchAnswers();
        answers.sleep = 0;
        answers.cleanliness = 1;
        answers.noise = 2;
        answers.cooking = 3;
        answers.smoking = false;
        answers.pets = true;
        answers.budgetMinSen = 40000L;
        answers.budgetMaxSen = 60000L;
        return answers;
    }

    @Test public void aRetakeAsksForNewScoresOnceAtTheEnd() {
        MatchQuestionsViewModel model = loaded(all(), true);
        for (int i = 0; i < MatchAnswers.QUESTIONS; i++) {
            assertEquals(0, repository.finished);
            model.next();
            repository.save.success(null);
        }
        assertEquals(MatchQuestionsViewModel.State.DONE, model.state());
        assertEquals(1, repository.finished);
    }

    @Test public void leavingARetakeEarlyStillAsksForNewScores() {
        MatchQuestionsViewModel model = loaded(all(), true);
        model.sleep(MatchAnswers.Sleep.AFTER_1AM);
        model.next();
        repository.save.success(null);
        model.close();
        assertEquals(1, repository.finished);
    }

    @Test public void aDraftOrAnUnchangedVisitAsksForNothing() {
        MatchQuestionsViewModel draft = loaded(new MatchAnswers(), false);
        draft.sleep(MatchAnswers.Sleep.AFTER_1AM);
        draft.close();
        repository.save.success(null);
        loaded(all(), true).close();
        assertEquals(0, repository.finished);
    }
}
