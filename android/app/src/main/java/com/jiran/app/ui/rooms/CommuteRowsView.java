package com.jiran.app.ui.rooms;

import android.content.Context;
import android.util.AttributeSet;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat;
import androidx.core.widget.TextViewCompat;
import com.jiran.app.R;
import com.jiran.app.data.CommuteSummary;
import com.jiran.app.domain.rooms.CommuteRow;
import com.jiran.app.domain.rooms.VacantRoomCard;
import com.jiran.app.ui.common.CommuteOptionView;
import com.jiran.app.ui.common.FoldTextView;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * E4.2: the mode rows of "Getting to [faculty]" (Figma "Room details" 14:152) and the note with the assumptions and
 * sources. The Unit tab can show the same guide later.
 */
public class CommuteRowsView extends LinearLayout {
    /** Opens the step-by-step route of public transport (E4.4); null leaves the rows as plain text. */
    private Runnable onTransit;

    public CommuteRowsView(Context context) { this(context, null); }

    public CommuteRowsView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
    }

    public void setOnTransit(Runnable action) { onTransit = action; }

    public void show(CommuteSummary summary) {
        removeAllViews();
        Set<String> sources = new LinkedHashSet<>();
        Set<String> warnings = new LinkedHashSet<>();
        for (CommuteRow row : CommuteRow.rows(summary)) {
            addView(row(row), below(R.dimen.spacing_8));
            CommuteSummary.Option option = row.option;
            add(sources, option.routeSource);
            add(sources, option.costSource);
            add(sources, option.emissionSource);
            for (String warning : option.warnings) { add(warnings, warning); }
            if (Boolean.TRUE.equals(option.trafficFallback)) {
                warnings.add(getContext().getString(R.string.commute_fallback));
            }
        }
        StringBuilder note = new StringBuilder(getContext().getString(R.string.commute_card_assumption));
        if (summary.comparisonLimited) { note.append(' ').append(getContext().getString(R.string.commute_card_limited)); }
        TextView text = new TextView(getContext());
        TextViewCompat.setTextAppearance(text, R.style.TextAppearance_Jiran_Caption);
        text.setText(note);
        addView(text, below(R.dimen.spacing_12));
        List<String> about = new ArrayList<>(warnings);
        if (!sources.isEmpty()) {
            about.add(getContext().getString(R.string.commute_card_sources, String.join(", ", sources)));
        }
        FoldTextView fold = new FoldTextView(getContext());
        fold.show(getContext().getString(R.string.fold_about), String.join("\n", about));
        addView(fold, below(R.dimen.spacing_4));
    }

    private CommuteOptionView row(CommuteRow row) {
        CommuteSummary.Option option = row.option;
        CommuteOptionView view = new CommuteOptionView(getContext());
        view.setIcon(icon(option.mode));
        view.setMode(getContext().getString(name(option.mode)));
        if (option.reason != null) {
            view.setNote(getContext().getString(reason(option.reason)));
            view.setTime(getContext().getString(R.string.commute_card_no_time));
            view.setCost("");
        } else {
            view.setNote(note(row));
            view.setTime(getContext().getString(R.string.commute_card_minutes, row.minutes()));
            view.setCost(option.perTripCostSen == null ? getContext().getString(R.string.commute_card_no_fare)
                    : getContext().getString(R.string.commute_card_fare,
                            VacantRoomCard.formatRinggit(option.perTripCostSen)));
        }
        view.setSelected(row.highlighted);
        if (onTransit != null && option.reason == null && "transit".equals(option.mode)) {
            String note = note(row);
            view.setNote((note.isEmpty() ? "" : note + "\n") + getContext().getString(R.string.route_see));
            view.setClickable(true);
            view.setFocusable(true);
            view.setOnClickListener(ignored -> onTransit.run());
            ViewCompat.replaceAccessibilityAction(view, AccessibilityActionCompat.ACTION_CLICK,
                    getContext().getString(R.string.route_see), null);
        }
        return view;
    }

    private String note(CommuteRow row) {
        StringBuilder note = new StringBuilder();
        switch (row.label) {
            case CHEAPEST: note.append(getContext().getString(R.string.commute_card_cheapest));
                break;
            case CHEAPEST_KNOWN: note.append(getContext().getString(R.string.commute_card_cheapest_known));
                break;
            case CHEAPEST_PAID: note.append(getContext().getString(R.string.commute_card_cheapest_paid));
                break;
            default: break;
        }
        if ("e_hailing".equals(row.option.mode)) {
            join(note, getContext().getString(R.string.commute_card_not_live));
        }
        if (row.option.co2GramsPerTrip != null) {
            join(note, getContext().getString(R.string.commute_card_co2, row.option.co2GramsPerTrip));
        }
        return note.toString();
    }

    private static void join(StringBuilder note, String part) {
        if (note.length() > 0) { note.append(" · "); }
        note.append(part);
    }

    private static void add(Set<String> into, String value) {
        if (value != null && !value.trim().isEmpty()) { into.add(value.trim()); }
    }

    private LayoutParams below(int margin) {
        LayoutParams params = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = getChildCount() == 0 ? 0 : getResources().getDimensionPixelSize(margin);
        return params;
    }

    private static int icon(String mode) {
        switch (mode) {
            case "transit": return R.drawable.ic_train;
            case "e_hailing": return R.drawable.ic_local_taxi;
            case "driving": return R.drawable.ic_directions_car;
            default: return R.drawable.ic_directions_walk;
        }
    }

    private static int name(String mode) {
        switch (mode) {
            case "transit": return R.string.commute_transit;
            case "e_hailing": return R.string.commute_card_e_hailing;
            case "driving": return R.string.commute_card_driving;
            default: return R.string.commute_card_walk;
        }
    }

    private static int reason(String reason) {
        switch (reason) {
            case "missing_schedule": return R.string.commute_card_missing_schedule;
            case "missing_fare_assumption": return R.string.commute_card_no_fare;
            case "provider_unavailable": return R.string.commute_card_provider;
            default: return R.string.commute_card_missing_route;
        }
    }
}
