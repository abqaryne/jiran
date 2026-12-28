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
 * Calls the {@code jiran-api} Worker as the signed-in student. Tokens, bodies and answers are never logged.
 */
final class WorkerApi {
    private static final int MAX_BYTES = 256 * 1024;
    private static final ExecutorService IO = Executors.newFixedThreadPool(2);

    /**
     * NOT_CONFIGURED: this build has no server address. DENIED: the caller may not read this, or it is gone.
     * CONFLICT: the stored data does not allow it (no faculty saved, request not accepted).
     */
    enum Problem { UNAVAILABLE, NETWORK, AUTH, LIMIT, CONFLICT, NOT_CONFIGURED, DENIED }

    /** Called on the main thread. */
    interface Callback<T> {
        void success(T value);

        void failure(Problem problem);

        /** {@code reason} is the short error code of the server, such as "group-full", or an empty text. */
        default void failure(Problem problem, String reason) { failure(problem); }
    }

    interface Parser<T> {
        T parse(Object payload);
    }

    private WorkerApi() { }

    static <T> void post(String path, Map<String, Object> body, Parser<T> parser, Callback<T> callback) {
        send(path, new JSONObject(body).toString().getBytes(StandardCharsets.UTF_8), "application/json", parser, callback);
    }

    static <T> void postJpeg(String path, byte[] jpeg, Parser<T> parser, Callback<T> callback) {
        send(path, jpeg, "image/jpeg", parser, callback);
    }

    static <T> void post(String path, byte[] body, String type, Parser<T> parser, Callback<T> callback) {
        send(path, body, type, parser, callback);
    }

    private static <T> void send(String path, byte[] bytes, String type, Parser<T> parser, Callback<T> callback) {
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
        user.getIdToken(false).addOnCompleteListener(task -> {
            if (!task.isSuccessful() || task.getResult().getToken() == null || !isCurrent(uid)) {
                callback.failure(Problem.AUTH);
                return;
            }
            String token = task.getResult().getToken();
            IO.execute(() -> send(base.resolve(path), token, bytes, type, uid, parser, callback));
        });
    }

    private static <T> void send(URI target, String token, byte[] body, String type, String uid, Parser<T> parser,
            Callback<T> callback) {
        T value = null;
        Problem problem = null;
        String reason = "";
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) target.toURL().openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(30000);
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Authorization", "Bearer " + token);
            connection.setRequestProperty("Content-Type", type);
            connection.setFixedLengthStreamingMode(body.length);
            connection.setDoOutput(true);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(body);
            }
            int code = connection.getResponseCode();
            if (code == 200) {
                value = parser.parse(plain(new JSONObject(read(connection.getInputStream()))));
            } else {
                problem = code == 401 ? Problem.AUTH
                        : code == 403 || code == 404 ? Problem.DENIED
                        : code == 409 ? Problem.CONFLICT
                        : code == 429 ? Problem.LIMIT : Problem.UNAVAILABLE;
                reason = reason(connection.getErrorStream());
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
        String why = reason;
        new Handler(Looper.getMainLooper()).post(() -> {
            if (!isCurrent(uid)) {
                callback.failure(Problem.AUTH);
            } else if (failure != null) {
                callback.failure(failure, why);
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

    /** Only a short code is kept, so an unexpected page never reaches a screen. */
    private static String reason(InputStream body) {
        if (body == null) { return ""; }
        try {
            String reason = new JSONObject(read(body)).optString("error", "");
            return reason.matches("[a-z-]{1,40}") ? reason : "";
        } catch (IOException | JSONException error) {
            return "";
        }
    }

    private static String read(InputStream body) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InputStream input = body) {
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
