package com.jiran.app.ui.evaluate;

import android.view.View;
import android.widget.LinearLayout;
import com.jiran.app.R;
import com.jiran.app.data.CommuteSummary;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.data.UnitEvaluationRepository;
import com.jiran.app.databinding.ItemGroupRowBinding;
import com.jiran.app.domain.balance.MoneyFormat;
import com.jiran.app.domain.group.GroupRules;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.unit.EvaluationRules;
import com.jiran.app.domain.unit.UnitEvaluation;
import com.jiran.app.ui.common.BadgeView;
import com.jiran.app.ui.common.InfoBannerView;

/** E9.1 Evaluation result (Figma 39:901): a price per room, who picks it, and the student's own rent and commute. */
public class EvaluationFragment extends UnitScreenFragment {
    @Override protected int title() { return R.string.evaluate_prices; }

    @Override protected void render(GroupRepository.Loaded group, UnitEvaluationRepository.Loaded data) {
        UnitEvaluation unit = data.evaluation(evaluationId());
        if (unit == null) {
            showOnly(R.string.evaluate_missing, InfoBannerView.Kind.INFO);
            return;
        }
        units.loadCommute(unit.id);
        LinearLayout content = screen.groupContent;
        content.removeAllViews();
        text(content, unit.buildingName, R.style.TextAppearance_Jiran_Section, R.dimen.spacing_4);
        addTotal(content, unit);
        for (int i = 0; i < unit.rooms.size(); i++) { addRoom(content, data, unit, i); }
        text(content, data.isShared(unit.id) ? getString(R.string.evaluate_shared_note)
                : getString(R.string.evaluate_note, MoneyFormat.ringgit(unit.rentSen)),
                R.style.TextAppearance_Jiran_Meta, R.dimen.spacing_12);
        if (!data.isShared(unit.id) && !EvaluationRules.addsUp(unit)) {
            banner(content, getString(R.string.evaluate_not_saved), InfoBannerView.Kind.WARNING);
        }
        addMine(content, data, unit);
        addCompare(content, data, unit);
        addFooter(group, data, unit);
    }

    private void addCompare(LinearLayout content, UnitEvaluationRepository.Loaded data, UnitEvaluation unit) {
        int others = data.comparison.size() - (data.comparison.contains(unit.id) ? 1 : 0);
        ItemGroupRowBinding row = iconRow(card(content), R.drawable.ic_swap_horiz, getString(R.string.compare_title),
                others == 0 ? getString(R.string.compare_no_others)
                        : getResources().getQuantityString(R.plurals.compare_others, others, others));
        row.getRoot().setBackground(null);
        row.rowEndIcon.setVisibility(View.VISIBLE);
        tap(row, this::openCompare);
    }

    private void addTotal(LinearLayout content, UnitEvaluation unit) {
        long total = EvaluationRules.totalSen(unit);
        long left = unit.rentSen - total;
        ItemGroupRowBinding row = row(content, getString(R.string.evaluate_total, MoneyFormat.ringgit(total),
                MoneyFormat.ringgit(unit.rentSen)), "");
        row.getRoot().setBackground(null);
        row.rowTexts.setPadding(0, 0, 0, 0);
        row.rowBadge.setVisibility(View.VISIBLE);
        row.rowBadge.setStatus(left == 0 ? BadgeView.Status.SUCCESS : BadgeView.Status.DANGER);
        row.rowBadge.setIcon(left == 0 ? R.drawable.ic_check : R.drawable.ic_error);
        row.rowBadge.setText(left == 0 ? getString(R.string.evaluate_adds_up) : left > 0
                ? getString(R.string.evaluate_short, MoneyFormat.ringgit(left))
                : getString(R.string.evaluate_over, MoneyFormat.ringgit(-left)));
    }

    private void addRoom(LinearLayout content, UnitEvaluationRepository.Loaded data, UnitEvaluation unit, int index) {
        UnitEvaluation.Room room = unit.rooms.get(index);
        String holder = holder(data, room.assignedUid);
        boolean mine = data.myUid.equals(room.assignedUid);
        if (data.isShared(unit.id)) {
            ItemGroupRowBinding fixed = row(content, roomName(room.type),
                    mine ? getString(R.string.evaluate_your_room) : holder);
            fixed.rowTexts.setPadding(0, 0, 0, 0);
            fixed.rowAmount.setVisibility(View.VISIBLE);
            fixed.rowAmount.setText(MoneyFormat.ringgit(room.priceSen));
            return;
        }
        ItemGroupRowBinding row = iconRow(content, mine ? R.drawable.ic_radio_button_checked
                : R.drawable.ic_radio_button_unchecked, roomName(room.type), mine
                ? getString(R.string.evaluate_you_pick) : holder == null ? getString(R.string.evaluate_free)
                : getString(R.string.evaluate_other_picks, holder));
        row.rowIcon.setBackground(null);
        if (mine) { row.rowIcon.setColorFilter(requireContext().getColor(R.color.color_brand_primary)); }
        String price = MoneyFormat.ringgit(room.priceSen);
        row.rowPrice.setVisibility(View.VISIBLE);
        row.rowPrice.setText(price);
        row.rowPrice.setContentDescription(getString(R.string.evaluate_edit_price, roomName(room.type), price));
        row.rowPrice.setOnClickListener(button -> askAmount(roomName(room.type), room.priceSen, unit.rentSen, null,
                value -> units.save(EvaluationRules.price(current(), index, value))));
        tap(row, () -> {
            if (EvaluationRules.taken(current(), index, data.myUid)) {
                toast(getString(R.string.evaluate_taken, holder));
            } else {
                units.save(EvaluationRules.pick(current(), index, data.myUid));
            }
        });
    }

    private UnitEvaluation current() { return units.data().evaluation(evaluationId()); }

    private String holder(UnitEvaluationRepository.Loaded data, String uid) {
        for (RentGroup.Person person : data.people) {
            if (person.uid.equals(uid)) { return person.name; }
        }
        return uid == null ? null : getString(R.string.group_waiting_someone);
    }

    private void addMine(LinearLayout content, UnitEvaluationRepository.Loaded data, UnitEvaluation unit) {
        text(content, getString(R.string.evaluate_yours), R.style.TextAppearance_Jiran_Label, R.dimen.spacing_20);
        LinearLayout card = card(content);
        UnitEvaluation.Room room = unit.roomOf(data.myUid);
        ItemGroupRowBinding rent = row(card, room == null ? getString(R.string.evaluate_no_room) : roomName(room.type), "");
        rent.rowTexts.setPadding(0, 0, 0, 0);
        if (room != null) {
            rent.rowAmount.setVisibility(View.VISIBLE);
            rent.rowAmount.setText(getString(R.string.evaluate_month, MoneyFormat.ringgit(room.priceSen)));
        }
        ItemGroupRowBinding trip = row(card, getString(R.string.evaluate_transit),
                units.commuteLoading(unit.id) ? getString(R.string.evaluate_trip_loading)
                        : tripText(data.commute(unit.id, data.myUid)));
        trip.getRoot().setBackground(null);
        trip.rowTexts.setPadding(0, 0, 0, 0);
    }

    private String tripText(CommuteSummary summary) {
        CommuteSummary.Option transit = TripText.transit(summary);
        return transit == null ? getString(R.string.evaluate_no_trip) : transit.perTripCostSen == null
                ? getString(R.string.evaluate_trip_no_fare, TripText.minutes(transit))
                : getString(R.string.evaluate_trip, TripText.minutes(transit), MoneyFormat.ringgit(transit.perTripCostSen));
    }

    private void addFooter(GroupRepository.Loaded groups, UnitEvaluationRepository.Loaded data, UnitEvaluation unit) {
        RentGroup group = groups.group;
        screen.groupPrimary.setVisibility(groupsUnavailable() ? View.GONE : View.VISIBLE);
        if (groupsUnavailable()) {
            screen.groupFooter.setVisibility(View.VISIBLE);
        } else if (group == null) {
            primary(getString(R.string.evaluate_need_group), true, () -> open(R.id.groupCreateFragment));
        } else if (data.isShared(unit.id)) {
            if (group.status == RentGroup.Status.FORMING) {
                primary(getString(R.string.group_review_prices), true, () -> open(R.id.groupPricesFragment));
            } else {
                screen.groupPrimary.setVisibility(View.GONE);
            }
        } else {
            primary(getString(R.string.evaluate_attach), group.status == RentGroup.Status.FORMING && EvaluationRules.addsUp(unit),
                    () -> model.save(GroupRules.target(model.data().group, current()), this::openGroup));
        }
        secondary(getString(R.string.evaluate_directions),
                () -> open(R.id.evaluationCommuteFragment, args(unit.id)));
    }
}
