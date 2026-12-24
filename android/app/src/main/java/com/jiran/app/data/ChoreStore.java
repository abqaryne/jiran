package com.jiran.app.data;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.Transaction;
import com.jiran.app.domain.chore.ChoreRotation;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Map;

/** Binds each write to the signed-in member, current roster and displayed turn. */
public final class ChoreStore {
    public static final ZoneId ZONE = ZoneId.of("Asia/Kuala_Lumpur");
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final String uid;
    private final DocumentReference home;

    public ChoreStore(String householdId, String uid) {
        HouseholdData.id(householdId);
        this.uid = uid;
        home = db.collection("households").document(householdId);
    }

    public static ChoreRotation schedule(Chore chore) {
        return new ChoreRotation(chore.rotation, chore.currentUid, chore.frequency,
                chore.displayDate().toInstant().atZone(ZONE).toLocalDate(), chore.done);
    }

    private Household active(Transaction tx) throws FirebaseFirestoreException {
        Household h = tx.get(home).toObject(Household.class);
        if (h == null || !"active".equals(h.status) || !h.memberUids.contains(uid)
                || !uid.equals(FirebaseAuth.getInstance().getUid())) {
            throw new IllegalStateException("Unavailable Household");
        }
        return h;
    }

    public Task<Void> add(String task, String frequency, List<String> order, LocalDate due) {
        DocumentReference ref = db.collection("chores").document();
        return db.runTransaction(tx -> {
            Household h = active(tx);
            if (due.isBefore(LocalDate.now(ZONE)) || !order.containsAll(h.memberUids)
                    || !h.memberUids.containsAll(order)) {
                throw new IllegalStateException("Check date and roster");
            }
            Chore c = new Chore();
            c.choreId = ref.getId();
            c.householdId = home.getId();
            c.task = task.trim();
            c.frequency = frequency;
            c.rotation = order;
            c.currentUid = order.get(0);
            c.dueDate = Date.from(due.atStartOfDay(ZONE).toInstant());
            Map<String, Object> data = HouseholdData.chore(c);
            data.put("createdAt", FieldValue.serverTimestamp());
            data.put("updatedAt", FieldValue.serverTimestamp());
            tx.set(ref, data);
            return null;
        });
    }

    public Task<Void> complete(Chore displayed) {
        DocumentReference ref = db.collection("chores").document(displayed.choreId);
        return db.runTransaction(tx -> {
            Household h = active(tx);
            Chore c = tx.get(ref).toObject(Chore.class);
            if (c == null || !home.getId().equals(c.householdId) || !c.dueDate.equals(displayed.dueDate)
                    || !c.currentUid.equals(displayed.currentUid) || c.done != displayed.done) {
                throw new IllegalStateException("Turn changed");
            }
            LocalDate today = LocalDate.now(ZONE);
            ChoreRotation next = schedule(c).refresh(h.memberUids, today).complete(uid, today);
            tx.update(ref, "rotation", next.rotation, "currentUid", next.currentUid, "done", true,
                    "dueDate", Date.from(next.dueDate.atStartOfDay(ZONE).toInstant()),
                    "updatedAt", FieldValue.serverTimestamp());
            return null;
        });
    }
}
