package com.jiran.app.ui.unit;

import com.jiran.app.R;
import com.jiran.app.data.Expense;
import com.jiran.app.domain.balance.MoneyFormat;
import com.jiran.app.domain.balance.Transfer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Small decisions of the first view of the Unit tab, kept out of the Fragment so they are tested. */
final class UnitOverview {
    private UnitOverview() { }

    /** An icon guessed from the title; a receipt when nothing fits. */
    static int icon(String title) {
        String text = title == null ? "" : title.toLowerCase(Locale.ROOT);
        if (text.contains("wifi") || text.contains("wi-fi") || text.contains("internet") || text.contains("unifi")) {
            return R.drawable.ic_wifi;
        }
        if (text.contains("electric") || text.contains("tnb")) { return R.drawable.ic_bolt; }
        if (text.contains("grocer")) { return R.drawable.ic_shopping_basket; }
        if (text.contains("rent")) { return R.drawable.ic_home; }
        return R.drawable.ic_receipt_long;
    }

    /** Equal shares differ by at most one sen (rounding). */
    static boolean equalSplit(Expense expense) {
        if (expense.splitAmong == null || expense.splitAmong.isEmpty()) { return false; }
        long least = Long.MAX_VALUE;
        long most = Long.MIN_VALUE;
        for (Expense.Share share : expense.splitAmong) {
            least = Math.min(least, share.shareSen);
            most = Math.max(most, share.shareSen);
        }
        return most - least <= 1L;
    }

    /** Who still pays me, or whom I still pay. */
    static List<String> others(List<Transfer> transfers, String me) {
        return others(transfers, me, null);
    }

    static List<String> others(List<Transfer> transfers, String me, Map<String, String> anonymousLabels) {
        List<String> names = new ArrayList<>();
        for (Transfer transfer : transfers) {
            if (transfer.toUid.equals(me)) {
                names.add(MoneyFormat.memberLabel(transfer.fromUid, me, anonymousLabels));
            } else if (transfer.fromUid.equals(me)) {
                names.add(MoneyFormat.memberLabel(transfer.toUid, me, anonymousLabels));
            }
        }
        return names;
    }

    /** The avatar letter: Y for me, the Room for an Occupant without an account ("Occupant of the Master room": M). */
    static String initial(String uid, String me) {
        return initial(uid, me, null);
    }

    static String initial(String uid, String me, Map<String, String> anonymousLabels) {
        String label = MoneyFormat.memberLabel(uid, me, anonymousLabels);
        String room = "Occupant of the ";
        return label.startsWith(room) ? label.substring(room.length()) : label;
    }
}
