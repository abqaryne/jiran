package com.jiran.app.data;

import com.jiran.app.domain.ai.AiReport;

/** E8.4: sends a report about a wrong AI result to {@code aiReports} (schema 2.17). Create only; the app never reads one. */
public interface AiReportRepository {

    enum Problem { SIGN_IN, FAILED, UNCONFIRMED, LOCAL_DISCARD }

    /**
     * {@link #sent} or {@link #failed} is the server's answer. {@link #queued} may come first, when there is no answer
     * yet: the report is on the phone and is sent later, and the server's answer still follows if the app stays open.
     */
    interface Callback {
        void sent();

        void queued();

        void failed(Problem problem);
    }

    /** Only the real repository provides an account and a reusable document ID. */
    default String account() { return null; }

    default String newId() { return null; }

    default void submit(String id, AiReport report, Callback callback) { send(report, callback); }

    void send(AiReport report, Callback callback);
}
