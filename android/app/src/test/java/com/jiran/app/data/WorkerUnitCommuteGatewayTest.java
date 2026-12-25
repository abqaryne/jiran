package com.jiran.app.data;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public final class WorkerUnitCommuteGatewayTest {
    @Test
    public void sendsOnlyTheHouseholdId() {
        assertEquals(Map.of("householdId", "h1"), CommuteApi.unitBody("h1"));
    }

    @Test
    public void onlyAProblemThatCanPassOffersTryAgain() {
        List<String> heard = new ArrayList<>();
        WorkerApi.Callback<CommuteSummary> answer = WorkerRoomCommuteGateway.answer(new RoomCommuteGateway.Callback() {
            @Override public void success(CommuteSummary summary) { heard.add("success"); }

            @Override public void unavailable() { heard.add("unavailable"); }

            @Override public void failure() { heard.add("failure"); }
        });
        answer.failure(WorkerApi.Problem.DENIED);
        answer.failure(WorkerApi.Problem.CONFLICT);
        answer.failure(WorkerApi.Problem.NETWORK);
        answer.success(null);
        assertEquals(Arrays.asList("unavailable", "unavailable", "failure", "success"), heard);
    }
}
