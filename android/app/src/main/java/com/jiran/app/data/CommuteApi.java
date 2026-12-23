package com.jiran.app.data;

import android.os.Handler;
import android.os.Looper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.jiran.app.BuildConfig;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Calls the read-only commute routes of the {@code jiran-api} Worker. The server takes the faculty from the caller's
 * profile and the origin from the Listing, so only IDs are sent. Tokens, IDs and answers are never logged.
 */
public final class CommuteApi {
    private static final int MAX_BYTES = 256 * 1024;
    private static final ExecutorService IO = Executors.newFixedThreadPool(2);

    /** NOT_CONFIGURED: this build has no server address. DENIED: the caller may not read this Room, or it is gone. */
    public enum Problem { UNAVAILABLE, NETWORK, AUTH, LIMIT, FACULTY_REQUIRED, NOT_CONFIGURED, DENIED }

    /** Called on the main thread. */
    public interface Callback<T> {
        void success(T value);

        void failure(Problem problem);
    }

    interface Parser<T> {
        T parse(Object payload);
    }

    /** E4.2: every commute mode for one Room, with its one-way time, distance, fare and CO₂. */
    public void options(String listingId, String roomId, Callback<CommuteSummary> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("listingId", listingId);
        body.put("roomId", roomId);
        post("/commute", body, CommuteSummary::from, callback);
    }

    /** E3.4: the selected mode for at most {@link CommuteCards#MAX_LISTINGS} Listings. */
    void cards(List<String> listingIds, Callback<Map<String, CommuteLookup.Estimate>> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("listingIds", new JSONArray(listingIds));
        post("/commute/cards", body, CommuteCards::from, callback);
    }

    private <T> void post(String path, Map<String, Object> body, Parser<T> parser, Callback<T> callback) {
        URI base = endpoint();
        if (base == null) {
            callback.failure(Problem.NOT_CONFIGURED);
            return;
        }
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            callback.failure(Problem.AUTH);
            return;
        }
        String uid = user.getUid();
        byte[] bytes = new JSONObject(body).toString().getBytes(StandardCharsets.UTF_8);
        user.getIdToken(false).addOnCompleteListener(task -> {
            if (!task.isSuccessful() || task.getResult().getToken() == null || !isCurrent(uid)) {
                callback.failure(Problem.AUTH);
                return;
            }
            String token = task.getResult().getToken();
            IO.execute(() -> send(base.resolve(path), token, bytes, uid, parser, callback));
        });
    }

    private <T> void send(URI target, String token, byte[] body, String uid, Parser<T> parser, Callback<T> callback) {
        T value = null;
        Problem problem = null;
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) target.toURL().openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Authorization", "Bearer " + token);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setFixedLengthStreamingMode(body.length);
            connection.setDoOutput(true);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(body);
            }
            int code = connection.getResponseCode();
            if (code == 200) {
                value = parser.parse(plain(new JSONObject(read(connection))));
            } else {
                problem = code == 401 ? Problem.AUTH
                        : code == 403 || code == 404 ? Problem.DENIED
                        : code == 409 ? Problem.FACULTY_REQUIRED
                        : code == 429 ? Problem.LIMIT : Problem.UNAVAILABLE;
            }
        } catch (IOException error) {
            problem = Problem.NETWORK;
        } catch (JSONException | IllegalArgumentException error) {
            problem = Problem.UNAVAILABLE;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
        T result = value;
        Problem failure = problem;
        new Handler(Looper.getMainLooper()).post(() -> {
            if (!isCurrent(uid)) {
                callback.failure(Problem.AUTH);
            } else if (failure != null) {
                callback.failure(failure);
            } else {
                callback.success(result);
            }
        });
    }

    private static boolean isCurrent(String uid) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return user != null && uid.equals(user.getUid());
    }

    /** HTTPS only; plain HTTP is accepted for the local Worker in emulator builds. Null when not configured. */
    private static URI endpoint() {
        try {
            URI base = URI.create(BuildConfig.LISTING_API_BASE_URL);
            boolean local = BuildConfig.USE_FIREBASE_EMULATORS && "http".equals(base.getScheme())
                    && "127.0.0.1".equals(base.getHost());
            boolean root = base.getRawUserInfo() == null && base.getRawQuery() == null
                    && base.getRawFragment() == null && ("".equals(base.getPath()) || "/".equals(base.getPath()));
            return ("https".equals(base.getScheme()) || local) && base.getHost() != null && root ? base : null;
        } catch (IllegalArgumentException error) {
            return null;
        }
    }

    private static String read(HttpURLConnection connection) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InputStream input = connection.getInputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (bytes.size() + count > MAX_BYTES) {
                    throw new IOException("response-limit");
                }
                bytes.write(buffer, 0, count);
            }
        }
        return bytes.toString(StandardCharsets.UTF_8.name());
    }

    private static Object plain(Object value) throws JSONException {
        if (value == JSONObject.NULL) {
            return null;
        }
        if (value instanceof JSONObject) {
            JSONObject object = (JSONObject) value;
            Map<String, Object> map = new HashMap<>();
            for (Iterator<String> keys = object.keys(); keys.hasNext();) {
                String key = keys.next();
                map.put(key, plain(object.get(key)));
            }
            return map;
        }
        if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;
            List<Object> list = new ArrayList<>();
            for (int index = 0; index < array.length(); index++) {
                list.add(plain(array.get(index)));
            }
            return list;
        }
        return value;
    }
}
