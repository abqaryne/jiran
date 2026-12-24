package com.jiran.app.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * E6.2: asks the server to score this student again ({@code POST /matches/refresh}). The app never computes a score.
 * The Match list waits for a running update, so it does not show scores from the old answers. Main thread only.
 */
public final class MatchScores {
    /** UNAVAILABLE: no server address in this build. FAILED: try again later. */
    public enum Outcome { UPDATED, FAILED, UNAVAILABLE }

    interface Listener {
        void done(Outcome outcome);
    }

    interface Sender {
        void send(Listener listener);
    }

    private static final MatchScores SHARED = new MatchScores(MatchScores::post);

    private final Sender sender;
    private final List<Listener> waiting = new ArrayList<>();
    private boolean running;
    private boolean again;
    private boolean changed;

    MatchScores(Sender sender) {
        this.sender = sender;
    }

    static MatchScores shared() { return SHARED; }

    /** Call when all seven answers are saved. */
    public static void answersChanged() { SHARED.update(null); }

    /** True once after the answers changed, so an open list knows that it must load again. */
    public static boolean takeChanged() { return SHARED.take(); }

    void update(Listener listener) {
        if (listener == null) {
            changed = true;
        } else {
            waiting.add(listener);
        }
        if (running) {
            // Answers saved during an update need another one; a waiting list does not.
            again |= listener == null;
            return;
        }
        running = true;
        sender.send(this::finished);
    }

    /** Runs now, or when the update in progress has ended. */
    void whenIdle(Runnable next) {
        if (running) {
            waiting.add(outcome -> next.run());
        } else {
            next.run();
        }
    }

    boolean take() {
        boolean value = changed;
        changed = false;
        return value;
    }

    private void finished(Outcome outcome) {
        if (again) {
            again = false;
            sender.send(this::finished);
            return;
        }
        running = false;
        List<Listener> ready = new ArrayList<>(waiting);
        waiting.clear();
        for (Listener listener : ready) { listener.done(outcome); }
    }

    private static void post(Listener listener) {
        WorkerApi.post("/matches/refresh", Collections.emptyMap(), payload -> payload, new WorkerApi.Callback<Object>() {
            @Override public void success(Object ignored) { listener.done(Outcome.UPDATED); }
            @Override public void failure(WorkerApi.Problem problem) {
                listener.done(problem == WorkerApi.Problem.NOT_CONFIGURED ? Outcome.UNAVAILABLE : Outcome.FAILED);
            }
        });
    }
}
