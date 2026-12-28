package com.jiran.app.domain.unit;

import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.TargetUnit;
import com.jiran.app.domain.listing.RoomPriceRule;
import com.jiran.app.domain.unit.UnitEvaluation.Room;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** E9.1 rules, no Android and no network: the suggested prices, picking a room and the exact total. */
public final class EvaluationRules {
    public static final int MAX_ROOMS = 8;

    private EvaluationRules() { }

    /** The Target Unit of a Group as an Evaluation: one room per member at the agreed price. Null for a Listing. */
    public static UnitEvaluation shared(RentGroup group) {
        TargetUnit target = group == null ? null : group.target;
        if (target == null || target.source != TargetUnit.Source.EVALUATION) { return null; }
        List<Room> rooms = new ArrayList<>();
        for (RentGroup.Member member : group.members) {
            rooms.add(new Room(member.roomType, member.priceSen, member.person.uid));
        }
        return new UnitEvaluation(target.id, target.name, "", target.rentSen, target.depositSen, rooms);
    }

    /** Prices follow the room types with the same weights as a Listing and always add up to the rent. */
    public static UnitEvaluation create(String buildingName, String areaId, long rentSen, Long depositSen,
            int master, int medium, int small) {
        List<RoomPriceRule.Room> requests = new ArrayList<>();
        add(requests, "master", master);
        add(requests, "medium", medium);
        add(requests, "small", small);
        if (requests.isEmpty() || requests.size() > MAX_ROOMS || buildingName == null || buildingName.trim().isEmpty()) {
            throw new IllegalArgumentException("An Evaluation needs a building and 1 to 8 rooms");
        }
        Map<String, Long> prices = new RoomPriceRule().splitRoomPrices(rentSen, requests).pricesSen;
        List<Room> rooms = new ArrayList<>();
        for (RoomPriceRule.Room request : requests) {
            rooms.add(new Room(request.type, prices.get(request.id), null));
        }
        return new UnitEvaluation("", buildingName.trim(), areaId, rentSen, depositSen, rooms);
    }

    private static void add(List<RoomPriceRule.Room> rooms, String type, int count) {
        for (int i = 0; i < count; i++) { rooms.add(new RoomPriceRule.Room(type + i, type)); }
    }

    public static UnitEvaluation price(UnitEvaluation unit, int index, long priceSen) {
        if (priceSen < 0 || priceSen > unit.rentSen) {
            throw new IllegalArgumentException("A price is between zero and the Unit rent");
        }
        List<Room> rooms = new ArrayList<>(unit.rooms);
        Room old = rooms.get(index);
        rooms.set(index, new Room(old.type, priceSen, old.assignedUid));
        return unit.withRooms(rooms);
    }

    public static boolean taken(UnitEvaluation unit, int index, String uid) {
        String holder = unit.rooms.get(index).assignedUid;
        return holder != null && !holder.equals(uid);
    }

    /** Picks a room and gives up the old one; picking the same room again gives it up. */
    public static UnitEvaluation pick(UnitEvaluation unit, int index, String uid) {
        if (taken(unit, index, uid)) { throw new IllegalStateException("Another member picked this room"); }
        boolean release = uid.equals(unit.rooms.get(index).assignedUid);
        List<Room> rooms = new ArrayList<>();
        for (int i = 0; i < unit.rooms.size(); i++) {
            Room room = unit.rooms.get(i);
            String holder = uid.equals(room.assignedUid) ? null : room.assignedUid;
            rooms.add(new Room(room.type, room.priceSen, i == index && !release ? uid : holder));
        }
        return unit.withRooms(rooms);
    }

    public static long totalSen(UnitEvaluation unit) {
        long total = 0;
        for (Room room : unit.rooms) { total += room.priceSen; }
        return total;
    }

    public static boolean addsUp(UnitEvaluation unit) { return totalSen(unit) == unit.rentSen; }

    public static TargetUnit target(UnitEvaluation unit) {
        List<String> types = new ArrayList<>();
        for (Room room : unit.rooms) { types.add(room.type); }
        return new TargetUnit(TargetUnit.Source.EVALUATION, unit.id, unit.buildingName, unit.rentSen, types, types.size(),
                unit.depositSen);
    }
}
