package com.jiran.app.data;

import com.jiran.app.ui.unit.UnitDataSource;
import java.util.HashMap;
import java.util.Map;

/**
 * Calls the {@code jiran-api} Worker for Household lifecycle actions (join by invite code,
 * leave Household with optional Host handover, and auto-create/join Household on move-in).
 */
public final class WorkerHouseholdGateway {

    /** Joins an active Household via its 6-character invite code. */
    public void joinByInviteCode(String inviteCode, UnitDataSource.Callback<String> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("inviteCode", inviteCode);
        WorkerApi.post("/households/join", body, WorkerHouseholdGateway::parseHouseholdId,
                adapt(callback, "Invite code not found or you already belong to a Household."));
    }

    /** Leaves a Household atomically, recording balanceHistory and updating Host/Listing if needed. */
    public void leaveHousehold(String householdId, String chosenHostUid, UnitDataSource.Callback<Void> callback) {
        Map<String, Object> body = new HashMap<>();
        if (chosenHostUid != null && !chosenHostUid.trim().isEmpty()) {
            body.put("chosenHostUid", chosenHostUid.trim());
        }
        WorkerApi.post("/households/" + householdId + "/leave", body, payload -> null,
                adapt(callback, "Could not leave this Household right now."));
    }

    /** Generates a new 6-character invite code for an active Household, resetting its 7-day expiry. */
    public void renewInviteCode(String householdId, UnitDataSource.Callback<String> callback) {
        WorkerApi.post("/households/" + householdId + "/invite-code", new HashMap<>(),
                WorkerHouseholdGateway::parseInviteCode,
                adapt(callback, "Could not generate a new invite code right now."));
    }

    /** Ensures a Household exists for the Listing after a tenant confirms move-in on {@code roomId}. */
    public void ensureHouseholdFromMoveIn(String roomId, RoomRepository.Callback<String> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("roomId", roomId);
        WorkerApi.post("/households/from-move-in", body, WorkerHouseholdGateway::parseHouseholdId,
                new WorkerApi.Callback<String>() {
                    @Override
                    public void success(String value) {
                        callback.success(value);
                    }

                    @Override
                    public void failure(WorkerApi.Problem problem) {
                        if (problem == WorkerApi.Problem.NOT_CONFIGURED) {
                            callback.success(null);
                            return;
                        }
                        callback.failure(mapRoomProblem(problem));
                    }
                });
    }

    static String parseHouseholdId(Object payload) { return text(payload, "householdId"); }

    static String parseInviteCode(Object payload) { return text(payload, "inviteCode"); }

    /** {@link WorkerApi} hands over plain maps. An answer without the field is an error, never a silent success. */
    private static String text(Object payload, String field) {
        Object value = payload instanceof Map ? ((Map<?, ?>) payload).get(field) : null;
        if (!(value instanceof String) || ((String) value).isEmpty()) {
            throw new IllegalArgumentException("Invalid Household response");
        }
        return (String) value;
    }

    private static <T> WorkerApi.Callback<T> adapt(UnitDataSource.Callback<T> callback, String conflictMessage) {
        return new WorkerApi.Callback<T>() {
            @Override
            public void success(T value) {
                callback.onSuccess(value);
            }

            @Override
            public void failure(WorkerApi.Problem problem) {
                callback.onError(mapException(problem, conflictMessage));
            }
        };
    }

    private static Exception mapException(WorkerApi.Problem problem, String conflictMessage) {
        switch (problem) {
            case NOT_CONFIGURED:
                return new UnsupportedOperationException("This feature is not available in this build yet.");
            case AUTH:
                return new SecurityException("Sign in again with your UM student account.");
            case LIMIT:
                return new IllegalStateException("Too many attempts. Wait a moment and try again.");
            case CONFLICT:
            case DENIED:
                return new IllegalStateException(conflictMessage);
            default:
                return new IllegalStateException("Network error. Check your connection and try again.");
        }
    }

    private static RoomRepository.Problem mapRoomProblem(WorkerApi.Problem problem) {
        switch (problem) {
            case AUTH:
                return RoomRepository.Problem.AUTH;
            case CONFLICT:
            case DENIED:
                return RoomRepository.Problem.CONFLICT;
            case NETWORK:
            case LIMIT:
            case UNAVAILABLE:
            default:
                return RoomRepository.Problem.NETWORK;
        }
    }
}
