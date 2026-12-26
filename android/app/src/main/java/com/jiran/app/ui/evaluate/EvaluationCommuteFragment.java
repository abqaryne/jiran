package com.jiran.app.ui.evaluate;

import com.jiran.app.R;
import com.jiran.app.data.CommuteSummary;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.data.UnitEvaluationRepository;
import com.jiran.app.domain.unit.UnitEvaluation;
import com.jiran.app.ui.common.InfoBannerView;
import com.jiran.app.ui.rooms.CommuteRowsView;

/** E9.1 "See how to get there": the student's own commute card for an evaluated Unit, the same rows as Room details. */
public class EvaluationCommuteFragment extends UnitScreenFragment {
    @Override protected int title() { return R.string.evaluate_commute_title; }

    @Override protected void render(GroupRepository.Loaded group, UnitEvaluationRepository.Loaded data) {
        UnitEvaluation unit = data.evaluation(evaluationId());
        if (unit != null) { units.loadCommute(unit.id); }
        CommuteSummary summary = data.commute(evaluationId(), data.myUid);
        if (unit == null || summary == null) {
            showOnly(unit == null ? R.string.evaluate_missing : units.commuteLoading(unit.id)
                    ? R.string.evaluate_trip_loading : R.string.evaluate_commute_none, InfoBannerView.Kind.INFO);
            return;
        }
        screen.groupContent.removeAllViews();
        text(screen.groupContent, getString(R.string.evaluate_commute_body, unit.buildingName),
                R.style.TextAppearance_Jiran_Body, R.dimen.spacing_4);
        CommuteRowsView rows = new CommuteRowsView(requireContext());
        rows.show(summary);
        screen.groupContent.addView(rows, below(R.dimen.spacing_16));
    }
}
