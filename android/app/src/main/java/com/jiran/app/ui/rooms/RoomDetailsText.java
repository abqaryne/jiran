package com.jiran.app.ui.rooms;

import android.content.Context;
import com.jiran.app.R;
import com.jiran.app.domain.rooms.RoomDetails;
import com.jiran.app.domain.rooms.VacantRoomCard;
import java.util.ArrayList;
import java.util.List;

/** E4.1 display text for Room details; shared by the screen and its tests' expectations. */
final class RoomDetailsText {
    private static final long DAY_MILLIS = 24L * 60L * 60L * 1000L;

    private RoomDetailsText() { }

    static String roomType(Context context, String type) {
        if ("master".equals(type)) { return context.getString(R.string.rooms_type_master); }
        if ("medium".equals(type)) { return context.getString(R.string.rooms_type_medium); }
        if ("small".equals(type)) { return context.getString(R.string.rooms_type_small); }
        return type;
    }

    static String typeBadge(Context context, RoomDetails details) {
        String type = roomType(context, details.roomType);
        int count = details.unitRooms.size();
        return count > 1 ? context.getString(R.string.room_details_type_badge, type, count)
                : context.getString(R.string.room_details_type_badge_single, type);
    }

    static String price(Context context, long sen) {
        return context.getString(R.string.room_details_price, VacantRoomCard.formatRinggit(sen));
    }

    static String hostMeta(Context context, RoomDetails details, long now) {
        long days = details.listedAtMillis <= 0L || now <= details.listedAtMillis ? 0L
                : (now - details.listedAtMillis) / DAY_MILLIS;
        return days == 0L ? context.getString(R.string.room_details_host_meta_today, details.areaName)
                : context.getString(R.string.room_details_host_meta_days, details.areaName, (int) days);
    }

    /** "For: …" and the deposit, one line. */
    static String terms(Context context, RoomDetails details) {
        int gender = "male_only".equals(details.genderPref) ? R.string.room_details_for_male
                : "female_only".equals(details.genderPref) ? R.string.room_details_for_female
                : R.string.room_details_for_any;
        return context.getString(gender) + " · " + context.getString(R.string.room_details_deposit,
                VacantRoomCard.formatRinggit(details.depositSen));
    }

    static List<String> amenities(Context context, List<String> ids) {
        List<String> names = new ArrayList<>();
        for (String id : ids) {
            int res = amenity(id);
            names.add(res == 0 ? id : context.getString(res));
        }
        return names;
    }

    private static int amenity(String id) {
        switch (id) {
            case "wifi":
                return R.string.amenity_wifi;
            case "aircon":
                return R.string.amenity_aircon;
            case "washing_machine":
                return R.string.amenity_washer;
            case "cooking_allowed":
                return R.string.amenity_cooking;
            case "parking":
                return R.string.amenity_parking;
            default:
                return 0;
        }
    }

    static String unitStatus(Context context, RoomDetails.UnitRow row) {
        if (row.current) {
            return context.getString(row.room.vacant ? R.string.room_details_unit_viewing
                    : R.string.room_details_unit_viewing_occupied);
        }
        return context.getString(row.room.vacant ? R.string.room_details_unit_vacant
                : R.string.room_details_unit_occupied);
    }

    static String shareText(Context context, RoomDetails details) {
        return context.getString(R.string.room_details_share_text, roomType(context, details.roomType),
                details.buildingName, details.areaName, VacantRoomCard.formatRinggit(details.priceSen));
    }
}
