package com.jiran.app.ui.ai;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.AiReportRepository;
import com.jiran.app.domain.ai.AiFeature;
import com.jiran.app.domain.ai.AiReport;
import java.util.HashMap;
import java.util.Map;

/**
 * "Report a wrong result" (FR6.3). Activity scope, so the note outlives the sheet: it is cleared only when the server
 * accepts the report or the phone has stored it, and it comes back when the server refuses it later. Each AI output
 * has its own draft, so a note about one result is never sent for another.
 */
public final class AiReportViewModel extends ViewModel {

    /** One-time message after which the sheet closes. */
    public enum Notice { NONE, SENT, QUEUED }

    private static final class Draft {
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

    public AiReportViewModel(AiReportRepository repository) { this.repository = repository; }

    public LiveData<Integer> changes() { return changes; }

    public AiFeature feature() { return draft.feature; }

    public String note() { return draft.note; }

    public boolean sending() { return sending; }

    /** Why the last send failed, or null. The note is still there. */
    public AiReportRepository.Problem problem() { return draft.problem; }

    public boolean canSend() { return !sending && AiReport.validNote(draft.note); }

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
        if (existing == null) {
            existing = new Draft(from, outputId);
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
        sending = true;
        mine.problem = null;
        changed();
        repository.send(report, new AiReportRepository.Callback() {
            private boolean waiting = true;

            @Override public void sent() { finish(Notice.SENT); }

            @Override public void queued() { finish(Notice.QUEUED); }

            private void finish(Notice value) {
                if (!waiting) { return; }
                waiting = false;
                sending = false;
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
