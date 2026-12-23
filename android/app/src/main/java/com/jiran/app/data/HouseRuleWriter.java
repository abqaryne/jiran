package com.jiran.app.data;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseUser;
import com.jiran.app.BuildConfig;
import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import org.json.JSONObject;

/** Send a single authenticated action. The server reconstructs votes from the current roster. */
public final class HouseRuleWriter {
    private static final Executor IO = Executors.newSingleThreadExecutor();

    private HouseRuleWriter() { }

    public static Task<Boolean> send(FirebaseUser actor, String home, String action,
                                     int index, String expected, String text) {
        return actor.getIdToken(false).continueWith(IO, result -> {
            String base = BuildConfig.USE_FIREBASE_EMULATORS
                    ? "http://127.0.0.1:8787" : BuildConfig.HOUSE_RULES_API_BASE_URL;
            if (!BuildConfig.USE_FIREBASE_EMULATORS && !base.startsWith("https://")) {
                throw new IOException("House rules service unavailable");
            }
            JSONObject body = new JSONObject().put("action", action).put("text", text);
            if (expected != null) {
                body.put("index", index).put("expected", expected);
            }
            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            URL url = new URL(base + "/households/" + home + "/rules");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            try {
                conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(15000);
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.setFixedLengthStreamingMode(payload.length);
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("Authorization", "Bearer " + result.getResult().getToken());
                try (OutputStream out = conn.getOutputStream()) {
                    out.write(payload);
                }
                return conn.getResponseCode() == 200;
            } finally {
                conn.disconnect();
            }
        });
    }
}
