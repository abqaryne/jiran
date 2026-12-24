package com.jiran.app.ui.gallery;

import android.os.Handler;
import android.os.Looper;
import com.jiran.app.data.AiReportRepository;
import com.jiran.app.domain.ai.AiReport;

/** E8.4 offline preview only (debug build): nothing is sent or stored. {@code -e report} picks the answer. */
final class SampleAiReportRepository implements AiReportRepository {
    static final SampleAiReportRepository INSTANCE = new SampleAiReportRepository();

    /** Long enough to see "Sending…". */
    private static final long DELAY_MS = 1500;
    private final Handler main = new Handler(Looper.getMainLooper());
    private String answer = "sent";

    void use(String value) { answer = value == null ? "sent" : value; }

    @Override public void send(AiReport report, Callback callback) {
        main.postDelayed(() -> {
            switch (answer) {
                case "queued":
                    callback.queued();
                    break;
                case "failed":
                    callback.failed(Problem.FAILED);
                    break;
                case "sign_in":
                    callback.failed(Problem.SIGN_IN);
                    break;
                default:
                    callback.sent();
                    break;
            }
        }, DELAY_MS);
    }
}
