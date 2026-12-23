package com.jiran.app.data;

/** E4.2: live {@link RoomCommuteGateway} on {@code POST /commute} of the Worker. */
public final class WorkerRoomCommuteGateway implements RoomCommuteGateway {
    private final CommuteApi api = new CommuteApi();

    @Override
    public void load(String listingId, String roomId, Callback callback) {
        api.options(listingId, roomId, new CommuteApi.Callback<CommuteSummary>() {
            @Override
            public void success(CommuteSummary value) {
                callback.success(value);
            }

            @Override
            public void failure(CommuteApi.Problem problem) {
                if (canRetry(problem)) {
                    callback.failure();
                } else {
                    callback.unavailable();
                }
            }
        });
    }

    static boolean canRetry(CommuteApi.Problem problem) {
        return problem != CommuteApi.Problem.NOT_CONFIGURED && problem != CommuteApi.Problem.DENIED
                && problem != CommuteApi.Problem.FACULTY_REQUIRED;
    }
}
