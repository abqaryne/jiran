package com.jiran.app.data;

import com.jiran.app.domain.rooms.VacantRoomCard;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** E3.4: live {@link CommuteLookup}. Asks for each Listing once, in groups the server accepts. */
public final class WorkerCommuteLookup implements CommuteLookup {
    private final CommuteApi api = new CommuteApi();

    @Override
    public void estimateOneWay(List<VacantRoomCard> rooms, String faculty, Callback callback) {
        List<String> listingIds = new ArrayList<>();
        for (VacantRoomCard room : rooms) {
            listingIds.add(room.listingId);
        }
        next(CommuteCards.groups(listingIds), 0, new HashMap<>(), callback);
    }

    private void next(List<List<String>> groups, int index, Map<String, Estimate> found, Callback callback) {
        if (index == groups.size()) {
            callback.success(found);
            return;
        }
        api.cards(groups.get(index), new CommuteApi.Callback<Map<String, Estimate>>() {
            @Override
            public void success(Map<String, Estimate> value) {
                found.putAll(value);
                next(groups, index + 1, found, callback);
            }

            @Override
            public void failure(CommuteApi.Problem problem) {
                callback.failure(problem == CommuteApi.Problem.NETWORK ? Problem.NETWORK : Problem.UNAVAILABLE);
            }
        });
    }
}
