package com.jiran.app.data;

import com.jiran.app.domain.evaluation.UnitEvaluationRoomRule;
import com.jiran.app.domain.unit.UnitEvaluation;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** E9.1: {@code unitEvaluations} documents as in schema.md, no Android and no network. */
final class UnitEvaluationData {
    /** An Evaluation without a Group is deleted after 90 days (FR2.3). */
    static final long KEEP_DAYS = 90;
    private static final List<String> TYPES = Arrays.asList("master", "medium", "small");

    private UnitEvaluationData() { }

    /** A new document without its two times. The place is the centre of the area, never an exact address. */
    static Map<String, Object> create(String id, String uid, UnitEvaluation unit, AreaOption area) {
        Map<String, Object> data = new HashMap<>();
        data.put("evalId", id);
        data.put("createdByUid", uid);
        // The Rules read this field, so it is written even without a Group.
        data.put("groupId", null);
        data.put("buildingName", unit.buildingName);
        data.put("areaId", area.id);
        data.put("lat", area.latitude);
        data.put("lng", area.longitude);
        data.put("totalRentSen", unit.rentSen);
        if (unit.depositSen != null) { data.put("depositSen", unit.depositSen); }
        data.put("rooms", rooms(unit));
        return data;
    }

    /** Refuses prices that do not make the whole rent and one member in two rooms. */
    static List<Map<String, Object>> rooms(UnitEvaluation unit) {
        List<Map<String, Object>> rooms = new ArrayList<>();
        List<UnitEvaluationRoomRule.Room> checked = new ArrayList<>();
        for (UnitEvaluation.Room room : unit.rooms) {
            checked.add(new UnitEvaluationRoomRule.Room("room" + rooms.size(), room.type, room.priceSen, room.assignedUid));
            Map<String, Object> data = new HashMap<>();
            data.put("type", room.type);
            data.put("priceSen", room.priceSen);
            data.put("assignedUid", room.assignedUid);
            rooms.add(data);
        }
        UnitEvaluationRoomRule.validate(unit.rentSen, checked);
        return rooms;
    }

    static UnitEvaluation from(String id, Map<String, Object> data) {
        if (data == null || !(data.get("rooms") instanceof List)) { throw new IllegalArgumentException("Invalid Evaluation"); }
        List<UnitEvaluation.Room> rooms = new ArrayList<>();
        for (Object value : (List<?>) data.get("rooms")) {
            if (!(value instanceof Map)) { throw new IllegalArgumentException("Invalid Evaluation room"); }
            Map<?, ?> room = (Map<?, ?>) value;
            Object type = room.get("type");
            Object uid = room.get("assignedUid");
            if (!TYPES.contains(type)) { throw new IllegalArgumentException("Invalid Evaluation room"); }
            rooms.add(new UnitEvaluation.Room((String) type, sen(room.get("priceSen")),
                    uid instanceof String && !((String) uid).isEmpty() ? (String) uid : null));
        }
        Object areaId = data.get("areaId");
        return new UnitEvaluation(id, text(data.get("buildingName")), areaId instanceof String ? (String) areaId : "",
                sen(data.get("totalRentSen")), data.get("depositSen") == null ? null : (Long) sen(data.get("depositSen")),
                rooms);
    }

    private static String text(Object value) {
        if (!(value instanceof String) || ((String) value).trim().isEmpty()) {
            throw new IllegalArgumentException("Invalid Evaluation text");
        }
        return (String) value;
    }

    private static long sen(Object value) {
        if (!(value instanceof Long) || (Long) value < 0) { throw new IllegalArgumentException("Invalid Evaluation amount"); }
        return (Long) value;
    }
}
