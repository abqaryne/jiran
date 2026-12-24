package com.jiran.app.data;

import java.util.Date;
import java.util.List;

/** E7.2 Firestore document using the agreed schema names. */
public final class Chore {
    public String choreId;
    public String householdId;
    public String task;
    public String frequency;
    public List<String> rotation;
    public String currentUid;
    public Date dueDate;
    // Server archives the original date when a closed Household leaves the reminder queue.
    public Date closedDueDate;
    public boolean done;
    public Date createdAt;
    public Date updatedAt;

    /** Read-only history keeps the same date after the server retires a reminder. */
    public Date displayDate() {
        return dueDate != null ? dueDate : closedDueDate;
    }

    /** Required by Firestore deserialization. */
    public Chore() { }
}
