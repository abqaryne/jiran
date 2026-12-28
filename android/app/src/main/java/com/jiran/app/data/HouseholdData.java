package com.jiran.app.data;

import java.security.SecureRandom;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Pure write mapping; Rules independently validate every client write. */
public final class HouseholdData {
    private static final long MAX_SAFE_SEN = 9007199254740991L;
    private static final String CODE_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private HouseholdData() { }

    public static String inviteCode() {
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            code.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
        }
        return code.toString();
    }

    public static void id(String value) {
        if (value == null || !value.matches("[A-Za-z0-9_-]{1,128}")) {
            throw new IllegalArgumentException("Invalid document ID");
        }
    }

    private static void text(String value, int max) {
        if (value == null || value.trim().isEmpty() || value.length() > max) {
            throw new IllegalArgumentException("Invalid text");
        }
    }

    public static Map<String, Object> standalone(String id, String uid, String name, String areaId) {
        id(id);
        id(uid);
        text(name, 100);
        Map<String, Object> data = new HashMap<>();
        data.put("householdId", id);
        data.put("hostUid", uid);
        data.put("memberUids", Collections.singletonList(uid));
        data.put("name", name.trim());
        if (areaId != null) {
            id(areaId);
            data.put("areaId", areaId);
        }
        data.put("inviteCode", inviteCode());
        data.put("rules", Collections.emptyList());
        data.put("status", "active");
        return data;
    }

    public static Map<String, Object> expense(Expense value) {
        id(value.expenseId);
        id(value.householdId);
        id(value.paidByUid);
        text(value.description, 200);
        if (value.amountSen <= 0 || value.amountSen > MAX_SAFE_SEN || value.date == null
                || value.splitAmong == null || value.splitAmong.isEmpty() || value.splitAmong.size() > 8) {
            throw new IllegalArgumentException("Invalid expense");
        }
        long total = 0;
        Set<String> uids = new HashSet<>();
        for (Expense.Share share : value.splitAmong) {
            if (share.uid != null && share.uid.startsWith("occupant_")) {
                if (share.uid.length() > 256) {
                    throw new IllegalArgumentException("Invalid anonymous occupant ID");
                }
                id(share.roomId);
            } else if (share.roomId != null) {
                throw new IllegalArgumentException("Member expense shares cannot reference a Room");
            } else {
                id(share.uid);
            }
            if (!uids.add(share.uid) || share.shareSen < 0 || share.shareSen > value.amountSen - total) {
                throw new IllegalArgumentException("Invalid expense split");
            }
            total += share.shareSen;
        }
        if (total != value.amountSen) {
            throw new IllegalArgumentException("Shares must equal amountSen");
        }
        Map<String, Object> data = new HashMap<>();
        data.put("expenseId", value.expenseId);
        data.put("householdId", value.householdId);
        data.put("description", value.description);
        data.put("amountSen", value.amountSen);
        data.put("paidByUid", value.paidByUid);
        data.put("splitAmong", value.splitAmong);
        data.put("date", value.date);
        data.put("settled", value.settled);
        return data;
    }

    public static Map<String, Object> chore(Chore value) {
        id(value.choreId);
        id(value.householdId);
        text(value.task, 200);
        if (!("daily".equals(value.frequency) || "weekly".equals(value.frequency)
                || "biweekly".equals(value.frequency)) || value.rotation == null || value.rotation.isEmpty()
                || value.rotation.size() > 8 || new HashSet<>(value.rotation).size() != value.rotation.size()
                || !value.rotation.contains(value.currentUid) || value.dueDate == null) {
            throw new IllegalArgumentException("Invalid chore");
        }
        for (String uid : value.rotation) {
            id(uid);
        }
        Map<String, Object> data = new HashMap<>();
        data.put("choreId", value.choreId);
        data.put("householdId", value.householdId);
        data.put("task", value.task);
        data.put("frequency", value.frequency);
        data.put("rotation", value.rotation);
        data.put("currentUid", value.currentUid);
        data.put("dueDate", value.dueDate);
        data.put("done", value.done);
        return data;
    }
}
