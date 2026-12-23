package com.jiran.app.ui.ai;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.AiReportRepository;
import com.jiran.app.domain.ai.AiFeature;
import com.jiran.app.domain.ai.AiReport;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Objects;
import java.util.Map;

/**
 * "Report a wrong result" (FR6.3). Activity scope, so the note outlives the sheet: it is cleared only when the server
 * accepts the report or the phone has stored it, and it comes back when the server refuses it later. Each AI output
 * has its own draft, so a note about one result is never sent for another.
 */
public final class AiReportViewModel extends ViewModel {

    /** One-time message after which the sheet closes. */
    public enum Notice { NONE, SENT, QUEUED }

    static final class Draft {
        boolean queued;
        String id;
        ReportNotes notes;
        final String outputId;
        AiFeature feature;
        String note = "";
        AiReportRepository.Problem problem;

        Draft(AiFeature feature, String outputId) {
            this.feature = feature;
            this.outputId = outputId;
        }
    }

    private final AiReportRepository repository;
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private final Map<String, Draft> drafts = new HashMap<>();
    private Draft draft = new Draft(AiFeature.CONTRACT_CHECK, null);
    private boolean sending;
    private Notice notice = Notice.NONE;

    private final Path root;
    private final String account;

    public AiReportViewModel(AiReportRepository repository) { this(repository, null); }

    AiReportViewModel(AiReportRepository repository, Path root) {
        this.repository = repository;
        this.root = root;
        account = repository.account();
    }

    boolean currentAccount() { return Objects.equals(account, repository.account()); }

    public LiveData<Integer> changes() { return changes; }

    public AiFeature feature() { return draft.feature; }

    public String note() { return draft.note; }

    public boolean sending() { return sending; }

    /** Why the last send failed, or null. The note is still there. */
    public AiReportRepository.Problem problem() { return draft.problem; }

    public boolean canSend() { return !sending && AiReport.validNote(draft.note); }

    public boolean canDiscard() {
        return !sending && draft.id != null && draft.notes != null && currentAccount();
    }

    /** Explicitly forgets only this phone's saved copy. It never deletes a Firestore report. */
    public boolean discard() {
        if (!canDiscard()) { return false; }
        if (draft.notes != null && !draft.notes.discard(draft.id)) {
            draft.problem = AiReportRepository.Problem.LOCAL_DISCARD;
            changed();
            return false;
        }
        draft.id = null;
        draft.note = "";
        draft.problem = null;
        draft.queued = false;
        changed();
        return true;
    }

    public Notice takeNotice() {
        Notice value = notice;
        notice = Notice.NONE;
        return value;
    }

    /** Opens the report for one AI output; an unsent note about the same output is still there. */
    public void open(AiFeature from, String outputId) {
        if (sending) { return; }
        String key = from.stored + "/" + (outputId == null ? "" : outputId);
        Draft existing = drafts.get(key);
        if (existing == null || (existing.note.isEmpty() && existing.id == null && !existing.queued)) {
            existing = new Draft(from, outputId);
            if (root != null && account != null) {
                existing.notes = new ReportNotes(root, account, key);
                try {
                    existing.notes.restore(existing);
                } catch (IOException error) {
                    existing.problem = AiReportRepository.Problem.FAILED;
                }
            }
            drafts.put(key, existing);
        }
        draft = existing;
        changed();
    }

    public void choose(AiFeature feature) {
        if (sending || feature == draft.feature) { return; }
        draft.feature = feature;
        changed();
    }

    public void type(String note) {
        if (sending || note.equals(draft.note)) { return; }
        draft.note = note;
        changed();
    }

    /** Returns false (and does nothing) when there is no valid note or a report is on its way. */
    public boolean send() {
        if (!canSend()) { return false; }
        Draft mine = draft;
        AiReport report = new AiReport(mine.feature, mine.outputId, mine.note);
        if (!currentAccount()) {
            mine.problem = AiReportRepository.Problem.SIGN_IN;
            changed();
            return false;
        }
        String id = mine.id == null ? repository.newId() : mine.id;
        if (mine.notes != null) {
            try {
                mine.notes.save(id, mine.feature, report.reason);
            } catch (IOException error) {
                mine.problem = AiReportRepository.Problem.FAILED;
                changed();
                return false;
            }
        }
        sending = true;
        mine.problem = null;
        changed();
        repository.submit(id, report, new AiReportRepository.Callback() {
            private boolean waiting = true;

            @Override public void sent() {
                mine.queued = false;
                if (mine.notes != null) { mine.notes.accepted(id); }
                finish(Notice.SENT);
            }

            @Override public void queued() {
                mine.queued = true;
                finish(Notice.QUEUED);
            }

            private void finish(Notice value) {
                if (!waiting) { return; }
                waiting = false;
                sending = false;
                mine.id = null;
                mine.note = "";
                notice = value;
                changed();
            }

            @Override public void failed(AiReportRepository.Problem problem) {
                if (waiting) {
                    waiting = false;
                    sending = false;
                } else {
                    // Refused after it was queued: give the note back, above anything typed since.
                    mine.note = mine.note.trim().isEmpty() ? report.reason : report.reason + "\n" + mine.note;
                }
                mine.queued = false;
                if (mine.id == null) { mine.id = id; }
                mine.problem = problem;
                changed();
            }
        });
        return true;
    }

    private void changed() {
        Integer count = changes.getValue();
        changes.setValue(count == null ? 1 : count + 1);
    }
}
