package com.jiran.app.data;

/** E4.2: live {@link RoomCommuteGateway} on {@code POST /commute} of the Worker. */
public final class WorkerRoomCommuteGateway implements RoomCommuteGateway {
    private final CommuteApi api = new CommuteApi();

    @Override
    public void load(String listingId, String roomId, Callback callback) {
        api.options(listingId, roomId, answer(callback));
    }

    static WorkerApi.Callback<CommuteSummary> answer(Callback callback) {
        return new WorkerApi.Callback<CommuteSummary>() {
            @Override
            public void success(CommuteSummary value) {
                callback.success(value);
            }

            @Override
            public void failure(WorkerApi.Problem problem) {
                if (canRetry(problem)) {
                    callback.failure();
                } else {
                    callback.unavailable();
                }
            }
        };
    }

    static boolean canRetry(WorkerApi.Problem problem) {
        return problem != WorkerApi.Problem.NOT_CONFIGURED && problem != WorkerApi.Problem.DENIED
                && problem != WorkerApi.Problem.CONFLICT;
    }
}
