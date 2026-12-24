package com.jiran.app.data;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** E8.2: reads the words in a photo of an agreement on the phone, with the model inside the app. */
final class ContractPhotoReader {

    /** 16 megapixels: 64 MB in memory, and more than enough to read a page. */
    private static final long MAX_PIXELS = 16_000_000L;
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();

    /** Called on the main thread. */
    interface Callback {
        void read(String text);

        void unreadable();
    }

    private ContractPhotoReader() { }

    static void read(Context context, Uri photo, Callback callback) {
        Handler main = new Handler(Looper.getMainLooper());
        IO.execute(() -> {
            try {
                InputImage image = decode(context.getContentResolver(), photo);
                main.post(() -> recognize(image, callback));
            } catch (IOException | RuntimeException | OutOfMemoryError error) {
                main.post(callback::unreadable);
            }
        });
    }

    /** Reads the size first, so that a huge photo is made smaller instead of filling the memory. */
    private static InputImage decode(ContentResolver resolver, Uri photo) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream input = open(resolver, photo)) {
            BitmapFactory.decodeStream(input, null, options);
        }
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            throw new IOException("invalid-image");
        }
        options.inSampleSize = sampleSize(options.outWidth, options.outHeight);
        options.inJustDecodeBounds = false;
        int rotation;
        try (InputStream input = open(resolver, photo)) {
            rotation = rotation(new ExifInterface(input)
                    .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL));
        }
        try (InputStream input = open(resolver, photo)) {
            Bitmap bitmap = BitmapFactory.decodeStream(input, null, options);
            if (bitmap == null) {
                throw new IOException("invalid-image");
            }
            return InputImage.fromBitmap(bitmap, rotation);
        }
    }

    private static InputStream open(ContentResolver resolver, Uri photo) throws IOException {
        InputStream input = resolver.openInputStream(photo);
        if (input == null) {
            throw new IOException("image-unavailable");
        }
        return input;
    }

    static int sampleSize(int width, int height) {
        int size = 1;
        while ((long) width * height / ((long) size * size) > MAX_PIXELS) {
            size *= 2;
        }
        return size;
    }

    /** Cameras save a sideways picture with a note on how to turn it. */
    private static int rotation(int orientation) {
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90: return 90;
            case ExifInterface.ORIENTATION_ROTATE_180: return 180;
            case ExifInterface.ORIENTATION_ROTATE_270: return 270;
            default: return 0;
        }
    }

    private static void recognize(InputImage image, Callback callback) {
        TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        recognizer.process(image).addOnCompleteListener(task -> {
            recognizer.close();
            if (task.isSuccessful() && !task.getResult().getText().trim().isEmpty()) {
                callback.read(task.getResult().getText());
            } else {
                callback.unreadable();
            }
        });
    }
}
