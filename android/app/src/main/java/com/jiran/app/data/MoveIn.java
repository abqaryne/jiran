package com.jiran.app.data;

/** What the person sees before they confirm: their Room, the Unit and the Host. No other occupant is named. */
public final class MoveIn {
    public final String roomId;
    public final String roomType;
    public final long priceSen;
    public final String buildingName;
    /** The exact Unit; null when it could not be read. */
    public final String unit;
    /** First name with a Connection, otherwise initials. */
    public final String hostName;
    public final int occupiedRooms;
    public final int totalRooms;

    public MoveIn(String roomId, String roomType, long priceSen, String buildingName, String unit, String hostName,
            int occupiedRooms, int totalRooms) {
        this.roomId = roomId;
        this.roomType = roomType;
        this.priceSen = priceSen;
        this.buildingName = buildingName;
        this.unit = unit;
        this.hostName = hostName;
        this.occupiedRooms = occupiedRooms;
        this.totalRooms = totalRooms;
    }
}
