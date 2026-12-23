package com.jiran.app.data;

import android.content.Context;
import android.net.Uri;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.io.IOException;

/** E8.2: reads the words in a photo of an agreement on the phone, with the model inside the app. */
final class ContractPhotoReader {

    /** Called on the main thread. */
    interface Callback {
        void read(String text);

        void unreadable();
    }

    private ContractPhotoReader() { }

    static void read(Context context, Uri photo, Callback callback) {
        InputImage image;
        try {
            image = InputImage.fromFilePath(context, photo); // Applies the rotation saved by the camera.
        } catch (IOException | RuntimeException error) {
            callback.unreadable();
            return;
        }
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
