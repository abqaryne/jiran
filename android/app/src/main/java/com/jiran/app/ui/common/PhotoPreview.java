package com.jiran.app.ui.common;

import android.graphics.Bitmap;
import android.view.View;
import android.widget.ImageView;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Keeps the fallback visible until this particular binding has a picture. */
public final class PhotoPreview {
    private PhotoPreview() { }

    public static void bind(ImageView image, View fallback, String url, BiConsumer<String, Consumer<Bitmap>> loader) {
        image.setClipToOutline(true);
        image.setTag(url);
        image.setImageDrawable(null);
        image.setVisibility(View.GONE);
        fallback.setVisibility(View.VISIBLE);
        if (url == null || url.isEmpty()) { return; }
        loader.accept(url, bitmap -> {
            if (bitmap == null || !url.equals(image.getTag())) { return; }
            image.setImageBitmap(bitmap);
            image.setVisibility(View.VISIBLE);
            fallback.setVisibility(View.GONE);
        });
    }
}
