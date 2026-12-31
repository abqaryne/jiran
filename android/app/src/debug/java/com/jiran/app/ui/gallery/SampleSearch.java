package com.jiran.app.ui.gallery;

import android.os.Handler;
import android.os.Looper;
import com.jiran.app.data.RoomsRepository;
import com.jiran.app.data.SearchRequestRepository;
import com.jiran.app.domain.rooms.RoomFilter;
import com.jiran.app.domain.rooms.SearchReading;
import com.jiran.app.domain.rooms.VacantRoomCard;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;

/**
 * E3.5 offline preview only (debug build). No Worker, AI or Firebase call: {@code -e scenario} picks a fixed, fictional
 * answer whatever is typed, so nothing here is an AI result. The rooms are fictional too.
 */
final class SampleSearch implements SearchRequestRepository, RoomsRepository {
    static final SampleSearch INSTANCE = new SampleSearch();

    /** Long enough to see "Reading your request". */
    private static final long DELAY_MS = 1500;
    private final Handler main = new Handler(Looper.getMainLooper());
    private String scenario = "result";

    void use(String value) { scenario = value == null ? "result" : value; }

    @Override public void read(String text, String language, SearchRequestRepository.Callback callback) {
        if (scenario.equals("loading")) { return; }
        main.postDelayed(() -> {
            switch (scenario) {
                case "unavailable":
                    callback.failed(SearchRequestRepository.Problem.UNAVAILABLE);
                    break;
                case "sign_in":
                    callback.failed(SearchRequestRepository.Problem.SIGN_IN);
                    break;
                case "nothing":
                    callback.understood(new SearchReading(RoomFilter.empty(), Arrays.asList("nice view", "friendly")));
                    break;
                case "budget":
                    // The mistake found in docs/research/ai-evaluation.md, request 13.
                    callback.understood(new SearchReading(new RoomFilter.Builder().minBudgetSen(70000L)
                            .maxBudgetSen(70000L).amenities(new LinkedHashSet<>(
                                    Arrays.asList("cooking_allowed", "parking"))).build(), Collections.emptyList()));
                    break;
                default:
                    callback.understood(figma());
                    break;
            }
        }, DELAY_MS);
    }

    /** The request drawn in Figma 31:326. "Near LRT" and "Quiet housemates" are not filters, so they stay as words. */
    private static SearchReading figma() {
        return new SearchReading(new RoomFilter.Builder().maxBudgetSen(55000L)
                .roomTypes(new LinkedHashSet<>(Arrays.asList("small", "medium"))).maxTravelMinutes(30).build(),
                Arrays.asList("quiet", "near LRT"));
    }

    @Override public void loadVacantRooms(RoomsRepository.Callback<Loaded> callback) {
        long day = 86_400_000L;
        long now = System.currentTimeMillis();
        callback.success(new Loaded("FSKTM", Arrays.asList(
                room("sample-1", "small", 45000, "pantai_dalam", "Pantai Dalam", now - day, 28, 5100),
                room("sample-2", "medium", 52000, "kerinchi", "Kerinchi", now - 2 * day, 24, 4800),
                room("sample-3", "small", 40000, "bangsar_south", "Bangsar South", now - 3 * day, 41, 7400),
                room("sample-4", "master", 80000, "section_17_pj", "Section 17 PJ", now - 4 * day, 22, 3900))));
    }

    private static VacantRoomCard room(String id, String type, long sen, String areaId, String area, long listedAt,
            int minutes, int metres) {
        return new VacantRoomCard(id, "listing-" + id, type, sen, "Residensi Melur", areaId, area, null, false, listedAt,
                false, "FSKTM", minutes, metres);
    }

    @Override public void saveRoom(String roomId, String listingId, RoomsRepository.Callback<Void> callback) {
        callback.success(null);
    }

    @Override public void unsaveRoom(String roomId, RoomsRepository.Callback<Void> callback) { callback.success(null); }
}
