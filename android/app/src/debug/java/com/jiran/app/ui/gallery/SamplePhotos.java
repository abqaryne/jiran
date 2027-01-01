package com.jiran.app.ui.gallery;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import com.jiran.app.R;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Photos for the Rooms of the sample app: free stock photos from Unsplash, not the homes of real Hosts and not made by
 * AI. The sources are in TASKS/T3/T3.1.md.
 */
final class SamplePhotos {
    /** In the order of the Rooms in {@link SampleRoomDetailsRepository}; the last one is the living room. */
    private static final int[] PICTURES = {
        R.drawable.sample_room_other, R.drawable.sample_room_pantai_medium, R.drawable.sample_room_pantai_small,
        R.drawable.sample_room_kerinchi_master, R.drawable.sample_room_kerinchi_medium,
        R.drawable.sample_room_other, R.drawable.sample_room_bangsar_small,
        R.drawable.sample_room_s17_medium, R.drawable.sample_room_s17_small,
        R.drawable.sample_room_anggerik_medium, R.drawable.sample_room_anggerik_small,
        R.drawable.sample_room_melati_master, R.drawable.sample_room_other,
        R.drawable.sample_room_cempaka_master, R.drawable.sample_room_other,
        R.drawable.sample_room_other, R.drawable.sample_room_kenanga_medium,
        R.drawable.sample_room_dahlia_small, R.drawable.sample_room_other, R.drawable.sample_living_room};
    /** Second photo of every Room. */
    static final String LIVING_ROOM = name(PICTURES.length - 1);
    /** The same few photos are used again while scrolling. Main thread only. */
    private static final Map<Integer, Bitmap> LOADED = new HashMap<>();

    private SamplePhotos() { }

    /** The name of a picture, used where a real Listing has a photo URL. */
    static String name(int index) { return String.valueOf(Math.floorMod(index, PICTURES.length)); }

    static int resource(String name) { return PICTURES[Integer.parseInt(name)]; }

    static void load(Context context, String name, Consumer<Bitmap> done) {
        done.accept(LOADED.computeIfAbsent(resource(name),
                id -> BitmapFactory.decodeResource(context.getResources(), id)));
    }
}
