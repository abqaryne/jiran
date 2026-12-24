package com.jiran.app.ui.messages;

import android.content.Context;
import com.jiran.app.R;
import com.jiran.app.domain.request.ConnectionRequest;
import com.jiran.app.ui.common.BadgeView;
import com.jiran.app.ui.profile.ProfileText;

/** Labels shared by the Requests list and the request detail. Only Match-stage fields appear. */
final class RequestText {
    private RequestText() { }

    static String initialsWithDots(ConnectionRequest request) {
        StringBuilder text = new StringBuilder();
        for (char letter : request.initials.toCharArray()) {
            if (Character.isLetter(letter)) { text.append(Character.toUpperCase(letter)).append('.'); }
        }
        return text.length() == 0 ? request.initials : text.toString();
    }

    static String room(Context context, String type) {
        if (type == null) { return null; }
        return context.getString("master".equals(type) ? R.string.room_prices_master
                : "medium".equals(type) ? R.string.room_prices_medium : R.string.room_prices_small);
    }

    /** "S.A. · 86% match", "S.A. · Small room" or "S.A.". */
    static String title(Context context, ConnectionRequest request) {
        String name = initialsWithDots(request);
        if (request.scorePercent() != null) {
            return context.getString(R.string.request_match_score, name, request.scorePercent());
        }
        String room = room(context, request.roomType);
        return room == null ? name : context.getString(R.string.request_for_room, name, room);
    }

    static String facultyYear(Context context, ConnectionRequest request) {
        if (request.faculty.isEmpty()) { return ""; }
        return request.year > 0 ? context.getString(R.string.request_faculty_year, ProfileText.faculty(context, request.faculty), request.year)
                : ProfileText.faculty(context, request.faculty);
    }

    static String sentAgo(Context context, ConnectionRequest request, long now) {
        long days = Math.max(0, (now - request.createdAtMillis) / (24L * 60 * 60 * 1000));
        return days == 0 ? context.getString(R.string.request_sent_ago_today)
                : context.getString(R.string.request_sent_ago_days, (int) days);
    }

    static int statusLabel(ConnectionRequest.Status status) {
        switch (status) {
            case ACCEPTED: return R.string.request_status_accepted;
            case DECLINED: return R.string.request_status_declined;
            case CANCELLED: return R.string.request_status_cancelled;
            case EXPIRED: return R.string.request_status_expired;
            default: return R.string.request_status_pending;
        }
    }

    static void badge(BadgeView badge, ConnectionRequest.Status status) {
        badge.setText(statusLabel(status));
        switch (status) {
            case ACCEPTED:
                badge.setStatus(BadgeView.Status.SUCCESS);
                badge.setIcon(R.drawable.ic_check);
                break;
            case DECLINED:
                badge.setStatus(BadgeView.Status.DANGER);
                badge.setIcon(R.drawable.ic_close);
                break;
            case PENDING:
                badge.setStatus(BadgeView.Status.NEUTRAL);
                badge.setIcon(R.drawable.ic_schedule);
                break;
            default:
                badge.setStatus(BadgeView.Status.NEUTRAL);
                badge.setIcon(R.drawable.ic_info);
                break;
        }
    }
}
