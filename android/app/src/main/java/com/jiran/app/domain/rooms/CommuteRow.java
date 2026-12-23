package com.jiran.app.domain.rooms;

import com.jiran.app.data.CommuteSummary;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** E4.2 (FR4.3): what one row of "Getting to [faculty]" says. Order and truthful price labels, no Android types. */
public final class CommuteRow {
    public enum Label {
        NONE,
        /** Lowest fare of every available mode, and every fare is known. */
        CHEAPEST,
        /** Lowest known fare while another mode has no fare, so nothing stronger can be said. */
        CHEAPEST_KNOWN,
        /** A free mode is the lowest; this is the lowest one that costs money. */
        CHEAPEST_PAID
    }

    private static final List<String> ORDER = Arrays.asList("transit", "e_hailing", "walking", "driving");

    public final CommuteSummary.Option option;
    public final Label label;
    /** Blue border: the lowest known fare. */
    public final boolean highlighted;

    private CommuteRow(CommuteSummary.Option option, Label label, boolean highlighted) {
        this.option = option;
        this.label = label;
        this.highlighted = highlighted;
    }

    /** Whole minutes, rounded up so a trip never looks shorter than it is. Only for an available mode. */
    public long minutes() { return (option.durationSeconds + 59) / 60; }

    /** Driving is left out for a student without a car; other missing modes stay, with their reason. */
    public static List<CommuteRow> rows(CommuteSummary summary) {
        CommuteSummary.Option selected = null;
        for (CommuteSummary.Option option : summary.options) {
            if (option.mode.equals(summary.selectedMode)) { selected = option; }
        }
        CommuteSummary.Option paid = selected != null && selected.perTripCostSen == 0 && !summary.comparisonLimited
                ? cheapestPaid(summary) : null;
        List<CommuteRow> rows = new ArrayList<>();
        for (String mode : ORDER) {
            for (CommuteSummary.Option option : summary.options) {
                if (!option.mode.equals(mode) || "vehicle_unavailable".equals(option.reason)) { continue; }
                Label label = option == selected
                        ? summary.comparisonLimited ? Label.CHEAPEST_KNOWN : Label.CHEAPEST
                        : option == paid ? Label.CHEAPEST_PAID : Label.NONE;
                rows.add(new CommuteRow(option, label, option == selected));
            }
        }
        return Collections.unmodifiableList(rows);
    }

    /** Ties go to the shorter trip, then to the server's mode order, as for the selected mode. */
    private static CommuteSummary.Option cheapestPaid(CommuteSummary summary) {
        CommuteSummary.Option best = null;
        for (CommuteSummary.Option option : summary.options) {
            if (option.perTripCostSen == null || option.perTripCostSen == 0) { continue; }
            if (best == null || option.perTripCostSen < best.perTripCostSen
                    || (option.perTripCostSen.equals(best.perTripCostSen)
                    && option.durationSeconds < best.durationSeconds)) {
                best = option;
            }
        }
        return best;
    }
}
