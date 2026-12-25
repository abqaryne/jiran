package com.jiran.app.data;

/** E7.3: live {@link UnitCommuteGateway} on {@code POST /commute/unit} of the Worker. */
public final class WorkerUnitCommuteGateway implements UnitCommuteGateway {
    private final CommuteApi api = new CommuteApi();

    @Override
    public void load(String householdId, RoomCommuteGateway.Callback callback) {
        api.unitOptions(householdId, WorkerRoomCommuteGateway.answer(callback));
    }
}
