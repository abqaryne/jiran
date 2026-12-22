package com.jiran.app.data;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * E4.1: loads Listing photos without an image library. Only https URLs on {@code res.cloudinary.com} (the
 * host the Listing Rules allow), at most 5 MB, JPEG or PNG, decoded at most 1600 px on the long side.
 * Results arrive on the main thread; null means the photo could not be shown.
 */
public final class RemotePhotoLoader {
    public static final RemotePhotoLoader INSTANCE = new RemotePhotoLoader();
    private static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final int MAX_SIDE = 1600;

    private final ExecutorService executor = Executors.newFixedThreadPool(2);
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(16 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
    };

    private RemotePhotoLoader() { }

    /** True for the photo URLs this loader will fetch. */
    public static boolean allowed(String url) {
        if (url == null) { return false; }
        try {
            URL parsed = new URL(url);
            return "https".equals(parsed.getProtocol()) && "res.cloudinary.com".equals(parsed.getHost());
        } catch (IOException malformed) {
            return false;
        }
    }

    public void load(String url, Consumer<Bitmap> done) {
        Bitmap cached = url == null ? null : cache.get(url);
        if (cached != null) {
            done.accept(cached);
            return;
        }
        if (!allowed(url)) {
            done.accept(null);
            return;
        }
        executor.execute(() -> {
            Bitmap bitmap = null;
            try {
                bitmap = fetch(url);
            } catch (IOException | RuntimeException failed) {
                bitmap = null;
            }
            if (bitmap != null) { cache.put(url, bitmap); }
            Bitmap result = bitmap;
            main.post(() -> done.accept(result));
        });
    }

    private static Bitmap fetch(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(10_000);
        connection.setReadTimeout(15_000);
        try {
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) { return null; }
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (InputStream input = connection.getInputStream()) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (bytes.size() + count > MAX_BYTES) { return null; }
                    bytes.write(buffer, 0, count);
                }
            }
            byte[] data = bytes.toByteArray();
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, options);
            if (options.outWidth <= 0 || options.outHeight <= 0
                    || !("image/jpeg".equals(options.outMimeType) || "image/png".equals(options.outMimeType))) {
                return null;
            }
            options.inSampleSize = 1;
            while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > MAX_SIDE) {
                options.inSampleSize *= 2;
            }
            options.inJustDecodeBounds = false;
            return BitmapFactory.decodeByteArray(data, 0, data.length, options);
        } finally {
            connection.disconnect();
        }
    }
}
