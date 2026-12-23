package com.jiran.app.ui.evaluate;

import com.jiran.app.data.CommuteSummary;

/** The public transport trip that Evaluations show and compare; null when there is no estimate. */
final class TripText {
    private TripText() { }

    static CommuteSummary.Option transit(CommuteSummary summary) {
        if (summary == null) { return null; }
        for (CommuteSummary.Option option : summary.options) {
            if ("transit".equals(option.mode) && option.reason == null) { return option; }
        }
        return null;
    }

    static int minutes(CommuteSummary.Option option) { return (int) Math.ceil(option.durationSeconds / 60.0); }
}
