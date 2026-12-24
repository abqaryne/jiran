package com.jiran.app.ui.group;

import android.content.Context;
import android.view.View;
import com.jiran.app.R;
import com.jiran.app.domain.balance.MoneyFormat;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.RentGroup.MemberStatus;
import com.jiran.app.domain.group.TargetUnit;
import com.jiran.app.ui.common.BadgeView;

/** E9.2 wording used by more than one Group screen. */
public final class GroupText {
    private GroupText() { }

    static String rooms(Context context, TargetUnit unit) {
        int count = unit.roomTypes.size();
        return context.getResources().getQuantityString(R.plurals.group_rooms, count, count);
    }

    static String target(Context context, TargetUnit unit) {
        return context.getString(unit.source == TargetUnit.Source.LISTING ? R.string.group_target_listing
                : R.string.group_target_evaluation, MoneyFormat.ringgit(unit.rentSen), rooms(context, unit));
    }

    /** Status is always a word with an icon, never colour alone. */
    static void badge(BadgeView badge, MemberStatus status) {
        badge.setVisibility(View.VISIBLE);
        badge.setStatus(status == MemberStatus.IN ? BadgeView.Status.SUCCESS
                : status == MemberStatus.NEEDS_CHANGES ? BadgeView.Status.WARNING : BadgeView.Status.NEUTRAL);
        badge.setIcon(status == MemberStatus.IN ? R.drawable.ic_check
                : status == MemberStatus.NEEDS_CHANGES ? R.drawable.ic_edit : R.drawable.ic_help);
        badge.setText(status == MemberStatus.IN ? R.string.group_status_in
                : status == MemberStatus.NEEDS_CHANGES ? R.string.group_status_changes : R.string.group_status_not_sure);
    }

    /** "3 of 5 in · choosing a Unit · 2 spots left" for the card in Housemates. */
    public static String card(Context context, RentGroup group) {
        String stage = group.status == RentGroup.Status.CONFIRMED ? context.getString(R.string.group_card_confirmed)
                : group.target == null ? context.getString(R.string.group_card_choosing) : group.target.name;
        return context.getString(R.string.group_card_status, group.countIn(), group.members.size(), stage) + " · "
                + context.getResources().getQuantityString(R.plurals.group_card_spots, group.spotsLeft(), group.spotsLeft());
    }
}
