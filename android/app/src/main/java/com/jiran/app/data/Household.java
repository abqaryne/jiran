package com.jiran.app.data;

import java.util.Date;
import java.util.List;
import java.util.Map;

/** E7.2 Firestore document using the agreed schema names. */
public final class Household {
    public String householdId;
    public List<String> memberUids;
    public String hostUid;
    public String name;
    public String areaId;
    public String listingId;
    /** Agreed Room price in sen by UID, when a Group became this Household. Only the server writes it. */
    public Map<String, Long> roomPrices;
    public String inviteCode;
    public List<Map<String, Object>> rules;
    public String status;
    public Date closedAt;
    public Date createdAt;
    public Date updatedAt;

    /** Required by Firestore deserialization. */
    public Household() { }
}
