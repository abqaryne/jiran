package com.jiran.app.ui.contract;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.ContractCheckRepository;
import com.jiran.app.domain.contract.ContractFile;
import com.jiran.app.domain.contract.ContractFlag;
import com.jiran.app.domain.contract.ContractProblem;
import com.jiran.app.domain.contract.ContractResult;
import java.util.Collections;
import org.junit.Rule;
import org.junit.Test;

public final class ContractCheckViewModelTest {
    @Rule public InstantTaskExecutorRule instant = new InstantTaskExecutorRule();

    private static final class Fake implements ContractCheckRepository {
        Callback<ContractResult> check;
        Callback<Void> delete;
        int checks;
        String deletedId;

        @Override public void check(ContractFile file, Callback<ContractResult> callback) {
            checks++;
            check = callback;
        }

        @Override public void delete(String checkId, Callback<Void> callback) {
            deletedId = checkId;
            delete = callback;
        }
    }

    private static final ContractFile PDF = new ContractFile("content://a", "Sample.pdf", "application/pdf", 2_100_000, 9);
    private static final ContractFile BIG = new ContractFile("content://b", "Big.pdf", "application/pdf", 6_000_000, 0);
    private static final ContractResult RESULT = new ContractResult("check1", "Summary.",
            Collections.singletonList(new ContractFlag(ContractFlag.Level.RED_FLAG, "4. Advance rent", "Text.")), true);

    private final Fake repository = new Fake();
    private final ContractCheckViewModel model = new ContractCheckViewModel(repository);

    @Test
    public void startsWithNoFileAndCannotCheck() {
        assertEquals(ContractCheckViewModel.FileState.NONE, model.fileState());
        assertFalse(model.canCheck());
        assertFalse(model.check());
        assertEquals(0, repository.checks);
    }

    @Test
    public void aTooLargeFileIsRefusedBeforeUpload() {
        model.choose(BIG);
        assertEquals(ContractCheckViewModel.FileState.REJECTED, model.fileState());
        assertEquals(ContractProblem.TOO_LARGE, model.problem());
        assertFalse(model.check());
        assertEquals(0, repository.checks);
    }

    @Test
    public void checkShowsLoadingThenTheResult() {
        model.choose(PDF);
        assertTrue(model.check());
        assertEquals(ContractCheckViewModel.State.LOADING, model.state());
        repository.check.success(RESULT);
        assertEquals(ContractCheckViewModel.State.RESULT, model.state());
        assertEquals(RESULT, model.result());
    }

    @Test
    public void aDoubleTapSendsTheFileOnce() {
        model.choose(PDF);
        model.check();
        assertFalse(model.check());
        assertEquals(1, repository.checks);
    }

    @Test
    public void noClausesIsTheEmptyState() {
        model.choose(PDF);
        model.check();
        repository.check.success(new ContractResult("c", "", Collections.emptyList(), true));
        assertEquals(ContractCheckViewModel.State.EMPTY, model.state());
    }

    @Test
    public void aFailureShowsTheErrorAndTryAgainSendsTheSameFile() {
        model.choose(PDF);
        model.check();
        repository.check.failure(ContractProblem.UNAVAILABLE);
        assertEquals(ContractCheckViewModel.State.ERROR, model.state());
        assertEquals(ContractProblem.UNAVAILABLE, model.problem());
        assertNull(model.result());
        model.retry();
        assertEquals(2, repository.checks);
        assertEquals(ContractCheckViewModel.State.LOADING, model.state());
    }

    @Test
    public void noSessionSendsTheStudentToSignIn() {
        model.choose(PDF);
        model.check();
        repository.check.failure(ContractProblem.SIGN_IN_REQUIRED);
        assertEquals(ContractCheckViewModel.State.AUTH, model.state());
    }

    @Test
    public void anAnswerToAnOlderRequestIsIgnored() {
        model.choose(PDF);
        model.check();
        ContractCheckRepository.Callback<ContractResult> first = repository.check;
        first.failure(ContractProblem.UNAVAILABLE);
        model.retry();
        first.success(RESULT);
        assertEquals(ContractCheckViewModel.State.LOADING, model.state());
    }

    @Test
    public void deleteRemovesTheOwnResultById() {
        model.choose(PDF);
        model.check();
        repository.check.success(RESULT);
        model.delete();
        assertEquals(ContractCheckViewModel.State.DELETING, model.state());
        assertEquals("check1", repository.deletedId);
        repository.delete.success(null);
        assertEquals(ContractCheckViewModel.State.DELETED, model.state());
        assertNull(model.result());
        assertNull(model.file());
    }

    @Test
    public void aFailedDeleteKeepsTheResultAndSaysSo() {
        model.choose(PDF);
        model.check();
        repository.check.success(RESULT);
        model.delete();
        repository.delete.failure(ContractProblem.UNAVAILABLE);
        assertEquals(ContractCheckViewModel.State.RESULT, model.state());
        assertEquals(ContractCheckViewModel.Notice.DELETE_FAILED, model.takeNotice());
        assertEquals(ContractCheckViewModel.Notice.NONE, model.takeNotice());
    }

    @Test
    public void unreadableMetadataRefusesUploadUntilAnotherFileIsChosen() {
        model.choose(new ContractFile("content://sample", "Sample", null, -1, 0));
        assertEquals(ContractProblem.INVALID_INPUT, model.problem());
        assertFalse(model.check());
        assertEquals(0, repository.checks);
        model.choose(PDF);
        assertTrue(model.canCheck());
    }

    @Test
    public void pendingDeleteCannotOverlapACheckOrClearTheNextVisit() {
        model.choose(PDF);
        model.check();
        repository.check.success(RESULT);
        model.delete();
        assertFalse(model.check());
        model.reset();
        model.choose(PDF);
        model.check();
        repository.delete.success(null);
        assertEquals(PDF, model.file());
        assertEquals(ContractCheckViewModel.State.LOADING, model.state());
    }

    @Test
    public void lateDeleteFailureCannotRestorePrivateState() {
        model.choose(PDF);
        model.check();
        repository.check.success(RESULT);
        model.delete();
        model.reset();
        repository.delete.failure(ContractProblem.UNAVAILABLE);
        assertEquals(ContractCheckViewModel.State.IDLE, model.state());
        assertNull(model.result());
        assertNull(model.file());
        assertEquals(ContractCheckViewModel.Notice.NONE, model.takeNotice());
    }

    @Test
    public void losingTheSessionDuringDeleteClearsPrivateData() {
        model.choose(PDF);
        model.check();
        repository.check.success(RESULT);
        model.delete();
        repository.delete.failure(ContractProblem.SIGN_IN_REQUIRED);
        assertEquals(ContractCheckViewModel.State.AUTH, model.state());
        assertNull(model.file());
        assertNull(model.result());
    }

    @Test
    public void deleteDoesNothingWithoutAResult() {
        model.choose(PDF);
        model.delete();
        assertNull(repository.deletedId);
    }

    @Test
    public void choosingIsLockedWhileChecking() {
        model.choose(PDF);
        model.check();
        model.choose(BIG);
        assertEquals(PDF, model.file());
    }
}
