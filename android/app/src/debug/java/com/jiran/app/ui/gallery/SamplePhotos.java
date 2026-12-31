package com.jiran.app.ui.gallery;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import com.jiran.app.R;
import java.util.function.Consumer;

/** Drawn pictures for the Rooms of the sample app; no photos of real homes. */
final class SamplePhotos {
    private static final int[] PICTURES = {
        R.drawable.sample_room_1, R.drawable.sample_room_2, R.drawable.sample_room_3, R.drawable.sample_room_4};

    private SamplePhotos() { }

    /** The name of a picture, used where a real Listing has a photo URL. */
    static String name(int index) { return String.valueOf(Math.floorMod(index, PICTURES.length)); }

    static void load(Context context, String name, Consumer<Bitmap> done) {
        done.accept(BitmapFactory.decodeResource(context.getResources(), PICTURES[Integer.parseInt(name)]));
    }
}
