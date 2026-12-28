package com.jiran.app.data;

import android.content.Context;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import com.jiran.app.R;
import com.jiran.app.domain.auth.VerifiedHostPolicy;
import com.jiran.app.domain.chat.ChatDraft;
import com.jiran.app.domain.group.GroupRules;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.RentGroup.Person;
import com.jiran.app.domain.group.TargetUnit;
import com.jiran.app.domain.unit.EvaluationRules;
import com.jiran.app.ui.profile.ProfileText;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * E9.2 on Firestore and {@code POST /groups}. The Worker decides who is in the Group and makes the codes; a member writes
 * the split, their own answer, the Target Unit and the checklist, always in a transaction that stops when somebody else
 * changed the Group first.
 */
public final class FirestoreGroupRepository implements GroupRepository {
    private static final String GROUPS = "/groups";
    private static final int CONNECTIONS = 50;
    private static final int WHERE_IN = 10;
    private static final long PEOPLE_FRESH_MS = 10 * 60 * 1000;

    /** The student's Group as it was last shown. */
    private static final class Seen {
        String id;
        Map<String, Object> stored;
        RentGroup shown;
    }

    private final FirebaseFirestore db;
    private final FirebaseAuth auth;
    private final Context context;
    private final GroupStore store;
    /** Names change rarely, and every Group screen loads the Group again. */
    private final Map<String, Person> people = new HashMap<>();
    private final Map<String, String> chats = new HashMap<>();
    private long peopleSince;
    private Seen seen;
    /** The account that everything above belongs to. */
    private String owner = "";

    public FirestoreGroupRepository() {
        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
        context = FirebaseApp.getInstance().getApplicationContext();
        store = new GroupStore(context);
    }

    @Override public boolean sample() { return false; }

    /** The signed-in UM student, or an empty text. */
    private String uid() {
        FirebaseUser user = auth.getCurrentUser();
        String uid = user != null && VerifiedHostPolicy.permits(user.getUid(), user.getUid(), user.getEmail(),
                user.isEmailVerified()) ? user.getUid() : "";
        if (!uid.equals(owner)) {
            people.clear();
            chats.clear();
            seen = null;
            owner = uid;
        }
        return uid;
    }

    @Override public void load(Callback<Loaded> callback) {
        String uid = uid();
        if (uid.isEmpty()) {
            callback.failure(Problem.AUTH);
            return;
        }
        if (System.currentTimeMillis() - peopleSince > PEOPLE_FRESH_MS) {
            people.clear();
            peopleSince = System.currentTimeMillis();
        }
        Task<QuerySnapshot> mine = db.collection("groups").whereArrayContains("memberUids", uid).get(Source.SERVER);
        Task<QuerySnapshot> asA = connections("uidA", uid);
        Task<QuerySnapshot> asB = connections("uidB", uid);
        Tasks.whenAllSuccess(mine, asA, asB).onSuccessTask(ignored -> {
            Map<String, String> connected = connected(uid, asA.getResult(), asB.getResult());
            DocumentSnapshot document = current(mine.getResult());
            Map<String, Object> data = document == null ? new HashMap<>() : document.getData();
            List<String> uids = new ArrayList<>(connected.keySet());
            if (document != null) { uids.addAll(GroupData.people(data)); }
            Task<TargetUnit> target = target(data);
            return Tasks.whenAll(people(uids, connected), target).onSuccessTask(done -> {
                Seen now = null;
                if (document != null) {
                    now = new Seen();
                    now.id = document.getId();
                    now.stored = data;
                    now.shown = GroupData.from(data, this::person, target.getResult());
                }
                return Tasks.forResult(new Object[] {now, connected});
            });
        }).addOnCompleteListener(task -> {
            if (!uid.equals(uid())) {
                callback.failure(Problem.AUTH);
            } else if (!task.isSuccessful()) {
                callback.failure(Problem.NETWORK);
            } else {
                callback.success(loaded(uid, (Seen) task.getResult()[0], connected(task.getResult()[1])));
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> connected(Object value) { return (Map<String, String>) value; }

    private Loaded loaded(String uid, Seen now, Map<String, String> connected) {
        seen = now;
        chats.clear();
        chats.putAll(connected);
        List<Person> free = new ArrayList<>();
        for (String other : connected.keySet()) {
            if (now == null || now.shown.member(other) == null) { free.add(person(other)); }
        }
        free.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        if (now == null) { return new Loaded(uid, null, store.waitingFor(uid), free, new ArrayList<>()); }
        store.clearWaiting(uid);
        return new Loaded(uid, now.shown.copy(), null, free, store.invited(uid, now.shown.inviteCode));
    }

    private Task<QuerySnapshot> connections(String side, String uid) {
        return db.collection("connections").whereEqualTo(side, uid).limit(CONNECTIONS).get(Source.SERVER);
    }

    /** The other person of every active Connection, with the ID of their chat. */
    private static Map<String, String> connected(String uid, QuerySnapshot asA, QuerySnapshot asB) {
        Map<String, String> connected = new HashMap<>();
        List<DocumentSnapshot> all = new ArrayList<>(asA.getDocuments());
        all.addAll(asB.getDocuments());
        for (DocumentSnapshot connection : all) {
            String other = uid.equals(connection.getString("uidA")) ? connection.getString("uidB") : connection.getString("uidA");
            if (other != null && !other.contains("/") && "active".equals(connection.getString("status"))) {
                connected.put(other, connection.getId());
            }
        }
        return connected;
    }

    /** A student is in one Group; dissolved ones stay readable for their last member. */
    private static DocumentSnapshot current(QuerySnapshot groups) {
        for (DocumentSnapshot group : groups.getDocuments()) {
            if (!"dissolved".equals(group.getString("status"))) { return group; }
        }
        return null;
    }

    private Person person(String uid) {
        Person known = people.get(uid);
        return known == null ? new Person(uid, "?", "") : known;
    }

    /** Reads the people not known yet. A profile that cannot be read shows as "?"; it never hides the Group. */
    private Task<Void> people(List<String> uids, Map<String, String> connected) {
        List<Task<?>> reads = new ArrayList<>();
        for (String uid : uids) {
            if (people.containsKey(uid) || uid.contains("/")) { continue; }
            DocumentReference user = db.collection("users").document(uid);
            Task<DocumentSnapshot> profile = user.get();
            Task<DocumentSnapshot> contact = connected.containsKey(uid)
                    ? user.collection("private").document("contact").get() : Tasks.forResult(null);
            reads.add(Tasks.whenAllComplete(profile, contact).addOnSuccessListener(done -> {
                if (!profile.isSuccessful()) { return; }
                DocumentSnapshot found = profile.getResult();
                people.put(uid, new Person(uid, GroupData.name(contact.isSuccessful() && contact.getResult() != null
                        ? contact.getResult().getString("firstName") : null, found.getString("initials")), study(found)));
            }));
        }
        return Tasks.whenAll(reads);
    }

    private String study(DocumentSnapshot profile) {
        String faculty = ProfileText.faculty(context, profile.getString("faculty"));
        Object year = profile.get("year");
        return faculty.isEmpty() || !(year instanceof Long) ? faculty
                : context.getString(R.string.request_faculty_year, faculty, ((Long) year).intValue());
    }

    /** Null when there is none, when it is gone, or when its owner keeps it private. */
    private Task<TargetUnit> target(Map<String, Object> group) {
        Object listing = group.get("targetListingId");
        Object evaluation = group.get("targetEvalId");
        Task<TargetUnit> target;
        if (listing instanceof String) {
            String id = (String) listing;
            Task<DocumentSnapshot> unit = db.collection("listings").document(id).get(Source.SERVER);
            Task<QuerySnapshot> rooms = db.collection("rooms").whereEqualTo("listingId", id).get(Source.SERVER);
            target = Tasks.whenAllSuccess(unit, rooms).onSuccessTask(done -> Tasks.forResult(unit.getResult().exists()
                    ? GroupData.listing(id, unit.getResult().getData(), data(rooms.getResult())) : null));
        } else if (evaluation instanceof String) {
            target = db.collection("unitEvaluations").document((String) evaluation).get(Source.SERVER)
                    .onSuccessTask(unit -> Tasks.forResult(unit.exists()
                            ? EvaluationRules.target(UnitEvaluationData.from(unit.getId(), unit.getData())) : null));
        } else {
            return Tasks.forResult(null);
        }
        return target.continueWithTask(done -> done.isSuccessful() || !gone(done.getException()) ? done : Tasks.forResult(null));
    }

    private static boolean gone(Exception error) {
        return error instanceof IllegalArgumentException || (error instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) error).getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED);
    }

    private static List<Map<String, Object>> data(QuerySnapshot documents) {
        List<Map<String, Object>> data = new ArrayList<>();
        for (DocumentSnapshot document : documents.getDocuments()) { data.add(document.getData()); }
        return data;
    }

    @Override public void create(String name, int maxMembers, Callback<Loaded> callback) {
        Map<String, Object> body = body("create");
        body.put("name", name == null ? "" : name.trim());
        body.put("maxMembers", maxMembers);
        send(GROUPS, body, callback);
    }

    @Override public void newCode(Callback<Loaded> callback) { sendForGroup(body("newCode"), callback); }

    @Override public void answer(String uid, boolean accept, Callback<Loaded> callback) {
        Map<String, Object> body = body("answer");
        body.put("uid", uid);
        body.put("accept", accept);
        sendForGroup(body, callback);
    }

    /** Closes the student's own Evaluations to the Group first: a failure then leaves too little open, never too much. */
    @Override public void leave(Callback<Loaded> callback) {
        String uid = uid();
        Seen from = seen;
        if (uid.isEmpty() || from == null) {
            callback.failure(uid.isEmpty() ? Problem.AUTH : Problem.NETWORK);
            return;
        }
        db.collection("unitEvaluations").whereEqualTo("createdByUid", uid).get(Source.SERVER).onSuccessTask(own ->
                db.runTransaction(transaction -> {
                    for (DocumentSnapshot unit : own.getDocuments()) {
                        if (from.id.equals(unit.getString("groupId"))) { transaction.update(unit.getReference(), "groupId", null); }
                    }
                    return null;
                })).addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        sendForGroup(body("leave"), callback);
                    } else {
                        callback.failure(Problem.NETWORK);
                    }
                });
    }

    @Override public void startHousehold(Callback<Loaded> callback) {
        sendForGroup("/households/from-group", new HashMap<>(), callback);
    }

    private static Map<String, Object> body(String action) {
        Map<String, Object> body = new HashMap<>();
        body.put("action", action);
        return body;
    }

    private void sendForGroup(Map<String, Object> body, Callback<Loaded> callback) {
        sendForGroup(GROUPS, body, callback);
    }

    private void sendForGroup(String path, Map<String, Object> body, Callback<Loaded> callback) {
        if (uid().isEmpty() || seen == null) {
            callback.failure(owner.isEmpty() ? Problem.AUTH : Problem.NETWORK);
            return;
        }
        body.put("groupId", seen.id);
        send(path, body, callback);
    }

    private void send(String path, Map<String, Object> body, Callback<Loaded> callback) {
        WorkerApi.post(path, body, answer -> "", new WorkerApi.Callback<String>() {
            @Override public void success(String done) { load(callback); }
            @Override public void failure(WorkerApi.Problem problem) { failure(problem, ""); }
            @Override public void failure(WorkerApi.Problem problem, String reason) {
                Problem found = GroupData.problem(problem, reason);
                callback.failure(found == Problem.ALREADY_IN_GROUP && "answer".equals(body.get("action"))
                        ? Problem.STUDENT_IN_GROUP : found);
            }
        });
    }

    @Override public void requestToJoin(String code, Callback<Loaded> callback) {
        String uid = uid();
        Map<String, Object> body = body("join");
        body.put("code", code);
        WorkerApi.post(GROUPS, body, answer -> GroupData.text(((Map<?, ?>) answer).get("createdByUid")),
                new WorkerApi.Callback<String>() {
                    @Override public void success(String creator) {
                        people(Arrays.asList(creator), chats).addOnCompleteListener(done -> {
                            store.waitFor(uid, person(creator).name);
                            load(callback);
                        });
                    }
                    @Override public void failure(WorkerApi.Problem problem) { failure(problem, ""); }
                    @Override public void failure(WorkerApi.Problem problem, String reason) {
                        callback.failure(GroupData.problem(problem, reason));
                    }
                });
    }

    @Override public void anotherCode(Callback<Loaded> callback) {
        store.clearWaiting(uid());
        load(callback);
    }

    /** Sends the code in the chat with that Connection. They enter it like anyone else, and the creator still accepts. */
    @Override public void invite(String other, Callback<Loaded> callback) {
        String uid = uid();
        String chatId = chats.get(other);
        if (uid.isEmpty() || seen == null || chatId == null) {
            callback.failure(uid.isEmpty() ? Problem.AUTH : Problem.NETWORK);
            return;
        }
        String code = seen.shown.inviteCode;
        if (GroupRules.codeExpired(seen.shown, System.currentTimeMillis())) {
            callback.failure(Problem.EXPIRED_CODE);
            return;
        }
        FirestoreChatRepository chat = new FirestoreChatRepository();
        chat.open(chatId, new ChatCallback<ChatRepository.Chat>(callback) {
            @Override public void success(ChatRepository.Chat open) {
                if (!open.active) {
                    callback.failure(Problem.CHANGED);
                    return;
                }
                chat.send(chatId, ChatDraft.text(context.getString(R.string.group_invite_chat, code)),
                        new ChatCallback<Void>(callback) {
                            @Override public void success(Void sent) {
                                store.invite(uid, code, other);
                                load(callback);
                            }
                        });
            }
        });
    }

    private abstract static class ChatCallback<T> implements ChatRepository.Callback<T> {
        private final Callback<Loaded> callback;

        ChatCallback(Callback<Loaded> callback) { this.callback = callback; }

        @Override public void failure(ChatRepository.Problem problem) {
            callback.failure(problem == ChatRepository.Problem.SIGN_IN_REQUIRED ? Problem.AUTH
                    : problem == ChatRepository.Problem.DENIED ? Problem.CHANGED : Problem.NETWORK);
        }
    }

    @Override public void save(RentGroup next, Callback<Loaded> callback) {
        String uid = uid();
        Seen from = seen;
        if (uid.isEmpty() || from == null || next.member(uid) == null) {
            callback.failure(uid.isEmpty() ? Problem.AUTH : Problem.CHANGED);
            return;
        }
        DocumentReference target = db.collection("groups").document(from.id);
        db.runTransaction(transaction -> {
            Map<String, Object> stored = same(transaction.get(target), from.stored);
            Map<String, Object> changes = GroupData.changes(stored, from.shown, next, uid);
            if (changes.containsKey("targetEvalId")) {
                // The other members may read an Evaluation only while it belongs to their Group (E9.1), so the old
                // Target Unit closes when the new one opens. Only its owner may write either.
                DocumentSnapshot before = evaluation(transaction, from.shown.target);
                DocumentSnapshot after = evaluation(transaction, next.target);
                if (before != null && uid.equals(before.getString("createdByUid"))) {
                    transaction.update(before.getReference(), "groupId", null);
                }
                if (after != null && uid.equals(after.getString("createdByUid"))) {
                    transaction.update(after.getReference(), "groupId", from.id);
                }
            }
            write(transaction, target, changes);
            return changes;
        }).onSuccessTask(changes -> {
            if (!GroupData.acceptsLater(from.shown, next, uid, changes)) { return Tasks.forResult(null); }
            // The Rules want empty acceptances together with new prices, so the student's own follows.
            Map<String, Object> expected = new HashMap<>(from.stored);
            expected.putAll(changes);
            return db.runTransaction(transaction -> {
                Map<String, Object> stored = same(transaction.get(target), expected);
                Map<String, Object> accepted = new HashMap<>();
                accepted.put("acceptedBy", GroupData.acceptance(stored, uid));
                write(transaction, target, accepted);
                return null;
            });
        }).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                load(callback);
            } else {
                callback.failure(changed(task.getException()) ? Problem.CHANGED : Problem.NETWORK);
            }
        });
    }

    private DocumentSnapshot evaluation(com.google.firebase.firestore.Transaction transaction, TargetUnit target)
            throws FirebaseFirestoreException {
        return target == null || target.source != TargetUnit.Source.EVALUATION ? null
                : transaction.get(db.collection("unitEvaluations").document(target.id));
    }

    private static void write(com.google.firebase.firestore.Transaction transaction, DocumentReference target,
            Map<String, Object> changes) {
        if (changes.isEmpty()) { return; }
        Map<String, Object> data = new HashMap<>(changes);
        data.put("updatedAt", FieldValue.serverTimestamp());
        transaction.update(target, data);
    }

    private static Map<String, Object> same(DocumentSnapshot now, Map<String, Object> before)
            throws FirebaseFirestoreException {
        Map<String, Object> stored = now.getData();
        if (stored == null || GroupData.moved(before, stored)) {
            throw new FirebaseFirestoreException("The Group changed", FirebaseFirestoreException.Code.FAILED_PRECONDITION);
        }
        return stored;
    }

    /** Leaving, or a refusal by the Rules, also means that the screen shows an old Group. */
    private static boolean changed(Exception error) {
        if (!(error instanceof FirebaseFirestoreException)) { return false; }
        FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) error).getCode();
        return code == FirebaseFirestoreException.Code.FAILED_PRECONDITION
                || code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                || code == FirebaseFirestoreException.Code.ABORTED;
    }

    /** Only Listings with every room free: a Group rents the whole Unit. */
    @Override public void units(Callback<List<TargetUnit>> callback) {
        if (uid().isEmpty()) {
            callback.failure(Problem.AUTH);
            return;
        }
        db.collection("listings").whereEqualTo("status", "active").get().onSuccessTask(listings -> {
            Map<String, DocumentSnapshot> open = new HashMap<>();
            for (DocumentSnapshot listing : listings.getDocuments()) {
                if (listing.getTimestamp("expiresAt") != null
                        && listing.getTimestamp("expiresAt").toDate().getTime() > System.currentTimeMillis()) {
                    open.put(listing.getId(), listing);
                }
            }
            List<String> ids = new ArrayList<>(open.keySet());
            List<Task<QuerySnapshot>> reads = new ArrayList<>();
            for (int i = 0; i < ids.size(); i += WHERE_IN) {
                reads.add(db.collection("rooms").whereIn("listingId", ids.subList(i, Math.min(i + WHERE_IN, ids.size()))).get());
            }
            return Tasks.<QuerySnapshot>whenAllSuccess(reads).onSuccessTask(results -> Tasks.forResult(units(open, results)));
        }).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                callback.success(task.getResult());
            } else {
                callback.failure(Problem.NETWORK);
            }
        });
    }

    private static List<TargetUnit> units(Map<String, DocumentSnapshot> listings, List<QuerySnapshot> results) {
        List<Map<String, Object>> rooms = new ArrayList<>();
        for (QuerySnapshot result : results) { rooms.addAll(data(result)); }
        List<TargetUnit> units = new ArrayList<>();
        for (DocumentSnapshot listing : listings.values()) {
            List<Map<String, Object>> own = new ArrayList<>();
            for (Map<String, Object> room : rooms) {
                if (Objects.equals(room.get("listingId"), listing.getId())) { own.add(room); }
            }
            try {
                TargetUnit unit = GroupData.listing(listing.getId(), listing.getData(), own);
                if (unit.vacantRooms == own.size()) { units.add(unit); }
            } catch (IllegalArgumentException broken) {
                // One broken Listing must not hide the others.
            }
        }
        units.sort((a, b) -> Long.compare(a.rentSen, b.rentSen));
        return units;
    }
}
