package com.jiran.app.data;

import java.util.Date;
import java.util.List;

/** E7.2 Firestore document using the agreed schema names. */
public final class Expense {
    public String expenseId;
    public String householdId;
    public String description;
    public long amountSen;
    public String paidByUid;
    public List<Share> splitAmong;
    public Date date;
    public boolean settled;
    public Date createdAt;

    /** Required by Firestore deserialization. */
    public Expense() { }

    /** Exact integer-sen share; the sum must equal amountSen. */
    public static final class Share {
        public String uid;
        public String roomId;
        public long shareSen;

        public Share() { }

        public Share(String uid, long shareSen) {
            this.uid = uid;
            this.shareSen = shareSen;
        }

        public Share(String uid, String roomId, long shareSen) {
            this.uid = uid;
            this.roomId = roomId;
            this.shareSen = shareSen;
        }
    }
}
