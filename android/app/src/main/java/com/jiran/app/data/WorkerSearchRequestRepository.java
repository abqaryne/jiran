package com.jiran.app.data;

import android.os.Handler;
import android.os.Looper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.jiran.app.BuildConfig;
import com.jiran.app.domain.auth.UmEmailPolicy;
import com.jiran.app.domain.rooms.SearchReading;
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
 * Calls {@code POST /search-request} (backend/worker/search.js) with the student's ID token. No AI key is in the app.
 * The typed text and the token are never logged or stored. With no Worker address configured it answers UNAVAILABLE,
 * so the screen shows the manual filters.
 */
public final class WorkerSearchRequestRepository implements SearchRequestRepository {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final int CONNECT_TIMEOUT_MS = 10000;
    /** Longer than the Worker needs: up to 12 s for the AI, 3 s for Google's signing keys. */
    private static final int READ_TIMEOUT_MS = 20000;
    private static final int MAX_ANSWER_BYTES = 16384;
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override public void read(String text, String language, Callback callback) {
        URI address = WorkerEndpoint.of(BuildConfig.LISTING_API_BASE_URL, "/search-request",
                BuildConfig.USE_FIREBASE_EMULATORS);
        if (address == null) {
            callback.failed(Problem.UNAVAILABLE);
            return;
        }
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || !user.isEmailVerified() || !UmEmailPolicy.isUmEmail(user.getEmail())) {
            callback.failed(Problem.SIGN_IN);
            return;
        }
        byte[] body;
        try {
            body = new JSONObject().put("text", text).put("language", language).toString()
                    .getBytes(StandardCharsets.UTF_8);
        } catch (JSONException impossible) {
            callback.failed(Problem.UNAVAILABLE);
            return;
        }
        withToken(user, false, address, body, callback);
    }

    /** The saved token is used first. One from before the email was verified is renewed once. */
    private void withToken(FirebaseUser user, boolean renew, URI address, byte[] body, Callback callback) {
        user.getIdToken(renew).addOnCompleteListener(task -> {
            String token = task.isSuccessful() ? task.getResult().getToken() : null;
            if (token == null) {
                callback.failed(Problem.UNAVAILABLE);
            } else if (Boolean.TRUE.equals(task.getResult().getClaims().get("email_verified"))) {
                IO.execute(() -> send(address, body, token, callback));
            } else if (renew) {
                callback.failed(Problem.SIGN_IN);
            } else {
                withToken(user, true, address, body, callback);
            }
        });
    }

    private void send(URI address, byte[] body, String token, Callback callback) {
        SearchReading reading = null;
        Problem problem = Problem.UNAVAILABLE;
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) address.toURL().openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Authorization", "Bearer " + token);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setFixedLengthStreamingMode(body.length);
            connection.setDoOutput(true);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(body);
            }
            int status = connection.getResponseCode();
            if (status == 200) {
                reading = SearchReading.parse(toMap(new JSONObject(readText(connection))));
            } else if (status == 401 || status == 403) {
                problem = Problem.SIGN_IN;
            }
        } catch (IOException | JSONException error) {
            // No connection, a timeout or an answer that is not JSON: the manual filters.
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
        SearchReading understood = reading;
        Problem failure = problem;
        main.post(() -> {
            if (understood != null) {
                callback.understood(understood);
            } else {
                callback.failed(failure);
            }
        });
    }

    private static String readText(HttpURLConnection connection) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InputStream input = connection.getInputStream()) {
            byte[] buffer = new byte[1024];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (bytes.size() + count > MAX_ANSWER_BYTES) {
                    throw new IOException("answer-limit");
                }
                bytes.write(buffer, 0, count);
            }
        }
        return bytes.toString(StandardCharsets.UTF_8.name());
    }

    private static Map<String, Object> toMap(JSONObject json) throws JSONException {
        Map<String, Object> map = new HashMap<>();
        for (Iterator<String> keys = json.keys(); keys.hasNext();) {
            String key = keys.next();
            map.put(key, plain(json.get(key)));
        }
        return map;
    }

    private static Object plain(Object value) throws JSONException {
        if (value instanceof JSONObject) {
            return toMap((JSONObject) value);
        }
        if (value instanceof JSONArray) {
            List<Object> list = new ArrayList<>();
            for (int i = 0; i < ((JSONArray) value).length(); i++) {
                list.add(plain(((JSONArray) value).get(i)));
            }
            return list;
        }
        return value == JSONObject.NULL ? null : value;
    }
}
