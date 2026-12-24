package com.jiran.app.ui.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.AiReportRepository;
import com.jiran.app.domain.ai.AiFeature;
import com.jiran.app.domain.ai.AiReport;
import org.junit.rules.TemporaryFolder;
import org.junit.Rule;
import org.junit.Test;
import java.nio.file.Files;
import java.nio.file.Path;

public final class AiReportViewModelTest {
    @Rule public InstantTaskExecutorRule instant = new InstantTaskExecutorRule();

    private static final class Fake implements AiReportRepository {
        AiReport report;
        Callback callback;
        int sends;
        String account = "student-a";
        String lastId;

        @Override public String account() { return account; }

        @Override public String newId() { return "report" + sends; }

        @Override public void submit(String id, AiReport value, Callback answer) {
            lastId = id;
            send(value, answer);
        }

        @Override public void send(AiReport value, Callback answer) {
            sends++;
            report = value;
            callback = answer;
        }
    }

    private final Fake repository = new Fake();
    private final AiReportViewModel model = new AiReportViewModel(repository);

    @Rule public TemporaryFolder phone = new TemporaryFolder();

    private AiReportViewModel restart() {
        AiReportViewModel fresh = new AiReportViewModel(repository, phone.getRoot().toPath());
        fresh.open(AiFeature.CONTRACT_CHECK, "check1");
        return fresh;
    }

    @Test public void rejectedQueueSurvivesRestartAndRetryUsesSameDocument() {
        AiReportViewModel first = restart();
        first.choose(AiFeature.MATCH_REASONS);
        first.type("Wrong reason");
        first.send();
        String original = repository.lastId;
        repository.callback.queued();
        AiReportViewModel reopened = restart();
        repository.callback.failed(AiReportRepository.Problem.FAILED);
        assertEquals(AiReportRepository.Problem.UNCONFIRMED, reopened.problem());
        assertEquals("Wrong reason", reopened.note());
        assertEquals(AiFeature.MATCH_REASONS, reopened.feature());
        assertTrue(reopened.send());
        assertEquals(original, repository.lastId);
        assertNull(repository.report.outputId);
        repository.callback.failed(AiReportRepository.Problem.FAILED);
        AiReportViewModel retry = restart();
        assertEquals("Wrong reason", retry.note());
        assertTrue(retry.send());
        repository.callback.sent();
        assertEquals("", restart().note());
    }

    @Test public void accountChangeBlocksReadingAndSendingEvenWithoutRestart() {
        AiReportViewModel first = restart();
        first.type("Wrong clause");
        first.send();
        repository.callback.queued();
        AiReportViewModel recovered = restart();
        recovered.open(AiFeature.CONTRACT_CHECK, "check2");
        assertEquals("", recovered.note());
        recovered.open(AiFeature.CONTRACT_CHECK, "check1");
        repository.account = "student-b";
        assertFalse(recovered.currentAccount());
        assertFalse(recovered.send());
        assertEquals("", restart().note());
        repository.account = null;
        assertEquals("", restart().note());
        assertFalse(recovered.send());
        assertEquals(1, repository.sends);
        repository.account = "student-a";
        assertEquals("Wrong clause", restart().note());
    }

    @Test public void lateSuccessDeletesOnlyItsOwnCopy() {
        AiReportViewModel first = restart();
        first.type("First");
        first.send();
        AiReportRepository.Callback earlier = repository.callback;
        earlier.queued();
        first.type("Second");
        first.send();
        repository.callback.queued();
        earlier.sent();
        assertEquals("Second", restart().note());
    }

    private void openContract() { model.open(AiFeature.CONTRACT_CHECK, "check1"); }

    @Test public void nothingIsSentWithoutANote() {
        openContract();
        assertFalse(model.canSend());
        assertFalse(model.send());
        model.type("   ");
        assertFalse(model.send());
        assertEquals(0, repository.sends);
    }

    @Test public void aTooLongNoteIsKeptButNotSent() {
        openContract();
        String longNote = new String(new char[501]).replace('\0', 'x');
        model.type(longNote);
        assertFalse(model.send());
        assertEquals(longNote, model.note());
    }

    @Test public void theReportCarriesTheFeatureTheIdAndTheNote() {
        openContract();
        model.type("Clause 4 is marked OK");
        assertTrue(model.send());
        assertTrue(model.sending());
        assertEquals(AiFeature.CONTRACT_CHECK, repository.report.feature);
        assertEquals("check1", repository.report.outputId);
        assertEquals("Clause 4 is marked OK", repository.report.reason);
        assertFalse(model.send());
        assertEquals(1, repository.sends);
    }

    @Test public void choosingAnotherFeatureDropsTheContractId() {
        openContract();
        model.choose(AiFeature.MATCH_REASONS);
        model.type("Wrong reason");
        model.send();
        assertEquals(AiFeature.MATCH_REASONS, repository.report.feature);
        assertNull(repository.report.outputId);
    }

    @Test public void sentClearsTheNoteAndConfirmsOnce() {
        openContract();
        model.type("Wrong");
        model.send();
        repository.callback.sent();
        assertEquals("", model.note());
        assertFalse(model.sending());
        assertEquals(AiReportViewModel.Notice.SENT, model.takeNotice());
        assertEquals(AiReportViewModel.Notice.NONE, model.takeNotice());
    }

    @Test public void aFailedSendKeepsTheNoteAndCanBeTriedAgain() {
        openContract();
        model.type("Wrong");
        model.send();
        repository.callback.failed(AiReportRepository.Problem.FAILED);
        assertEquals("Wrong", model.note());
        assertEquals(AiReportRepository.Problem.FAILED, model.problem());
        assertEquals(AiReportViewModel.Notice.NONE, model.takeNotice());
        assertTrue(model.send());
        assertNull(model.problem());
        assertEquals(2, repository.sends);
    }

    @Test public void offlineSaysQueuedAndALaterSuccessIsSilent() {
        openContract();
        model.type("Wrong");
        model.send();
        repository.callback.queued();
        assertEquals(AiReportViewModel.Notice.QUEUED, model.takeNotice());
        assertEquals("", model.note());
        repository.callback.sent();
        assertEquals(AiReportViewModel.Notice.NONE, model.takeNotice());
    }

    @Test public void aRefusalAfterQueuedGivesTheNoteBack() {
        openContract();
        model.type("First");
        model.send();
        repository.callback.queued();
        model.takeNotice();
        repository.callback.failed(AiReportRepository.Problem.FAILED);
        assertEquals("First", model.note());
        assertEquals(AiReportRepository.Problem.FAILED, model.problem());
    }

    @Test public void aRefusalAfterQueuedKeepsWhatWasTypedSince() {
        openContract();
        model.type("First");
        model.send();
        repository.callback.queued();
        model.type("Second");
        repository.callback.failed(AiReportRepository.Problem.FAILED);
        assertEquals("First\nSecond", model.note());
    }

    @Test public void closingAndReopeningKeepsTheNoteOfEachResult() {
        openContract();
        model.type("About the contract");
        model.open(AiFeature.MATCH_REASONS, null);
        assertEquals("", model.note());
        assertEquals(AiFeature.MATCH_REASONS, model.feature());
        openContract();
        assertEquals("About the contract", model.note());
    }

    @Test public void nothingChangesWhileSending() {
        openContract();
        model.type("Wrong");
        model.send();
        model.type("Other");
        model.choose(AiFeature.SEARCH_FILTERS);
        model.open(AiFeature.MATCH_REASONS, null);
        repository.callback.failed(AiReportRepository.Problem.SIGN_IN);
        assertEquals("Wrong", model.note());
        assertEquals(AiFeature.CONTRACT_CHECK, model.feature());
    }

    @Test public void discardRemovesOnlyTheSavedCopyAndAllowsANewReport() {
        openContract();
        model.type("Fresh draft");
        assertFalse(model.canDiscard());
        AiReportViewModel first = restart();
        first.type("Accepted before confirmation");
        first.send();
        repository.callback.queued();
        AiReportViewModel reopened = restart();
        assertTrue(reopened.discard());
        assertEquals("", reopened.note());
        assertEquals("", restart().note());
        reopened.type("A new report");
        assertTrue(reopened.send());
        assertEquals(2, repository.sends);
    }

    @Test public void clearedSavedTextStillAllowsDiscardAndWrongAccountCannotDiscard() {
        AiReportViewModel first = restart();
        first.type("Saved note");
        first.send();
        repository.callback.queued();
        AiReportViewModel reopened = restart();
        reopened.type("");
        assertTrue(reopened.canDiscard());
        repository.account = "student-b";
        assertFalse(reopened.canDiscard());
        assertFalse(reopened.discard());
    }

    @Test public void discardAfterDeniedRetryDoesNotDeleteRemoteReport() {
        AiReportViewModel first = restart();
        first.type("Wrong result");
        first.send();
        repository.callback.queued();
        AiReportViewModel reopened = restart();
        reopened.send();
        repository.callback.failed(AiReportRepository.Problem.FAILED);
        assertTrue(reopened.discard());
        assertEquals("", restart().note());
        assertEquals(2, repository.sends);
    }

    @Test public void discardKeepsNoteWhenItsSavedFileCannotBeRemoved() throws Exception {
        AiReportViewModel first = restart();
        first.type("Keep this note");
        first.send();
        repository.callback.queued();
        AiReportViewModel reopened = restart();
        Path folder = Files.list(phone.getRoot().toPath().resolve("ai-reports")).findFirst().get();
        Path saved = Files.list(folder).findFirst().get();
        Files.move(saved, folder.resolve("moved"));
        Files.createDirectory(saved);
        Files.writeString(saved.resolve("child"), "busy");
        assertFalse(reopened.discard());
        assertEquals(AiReportRepository.Problem.LOCAL_DISCARD, reopened.problem());
        assertEquals("Keep this note", reopened.note());
    }

    @Test public void discardIsUnavailableWhileRetryIsInFlight() {
        AiReportViewModel first = restart();
        first.type("Retry me");
        first.send();
        repository.callback.queued();
        AiReportViewModel reopened = restart();
        assertTrue(reopened.send());
        assertFalse(reopened.canDiscard());
        assertFalse(reopened.discard());
        repository.callback.failed(AiReportRepository.Problem.FAILED);
        assertTrue(reopened.canDiscard());
    }
}
