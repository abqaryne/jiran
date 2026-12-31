package com.jiran.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.ContextThemeWrapper;
import android.widget.FrameLayout;
import android.widget.ImageView;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.jiran.app.domain.rooms.VacantRoomCard;
import com.jiran.app.ui.common.RoomCardView;
import com.jiran.app.ui.rooms.RoomCardAdapter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import org.junit.Test;
import org.junit.runner.RunWith;

/** E3.1: a Room card shows the photo of its own Listing, also when the card is used again for another Room. */
@RunWith(AndroidJUnit4.class)
public final class RoomCardPhotoTest {
    @Test public void aCardShowsOnlyThePhotoOfItsOwnRoom() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = new ContextThemeWrapper(
                    InstrumentationRegistry.getInstrumentation().getTargetContext(), R.style.Theme_Jiran);
            List<String> asked = new ArrayList<>();
            List<Consumer<Bitmap>> waiting = new ArrayList<>();
            RoomCardAdapter adapter = new RoomCardAdapter((url, done) -> {
                asked.add(url);
                waiting.add(done);
            }, new RoomCardAdapter.OnCardActionListener() {
                        @Override public void onRoomSelected(VacantRoomCard card) { }

                        @Override public void onSaveToggled(VacantRoomCard card) { }
                    });
            adapter.submitList(Arrays.asList(room("a", "photo-a"), room("b", "photo-b"), room("c", null)));
            @SuppressWarnings("unchecked")
            RecyclerView.Adapter<RecyclerView.ViewHolder> cards =
                    (RecyclerView.Adapter<RecyclerView.ViewHolder>) (RecyclerView.Adapter<?>) adapter;
            RecyclerView.ViewHolder holder = cards.createViewHolder(new FrameLayout(context), 0);
            ImageView photo = ((RoomCardView) holder.itemView).getPhotoView();
            Bitmap picture = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);

            cards.bindViewHolder(holder, 0);
            cards.bindViewHolder(holder, 1);
            assertEquals(Arrays.asList("photo-a", "photo-b"), asked);
            waiting.get(0).accept(picture);
            assertNull("The late photo of Room a must not show on Room b", photo.getDrawable());
            waiting.get(1).accept(null);
            assertNull("A photo that cannot load leaves the placeholder", photo.getDrawable());
            waiting.get(1).accept(picture);
            assertNotNull("The photo of Room b shows", photo.getDrawable());

            cards.bindViewHolder(holder, 2);
            assertNull("A Room without a photo shows the placeholder", photo.getDrawable());
            assertEquals(2, asked.size());
        });
    }

    private static VacantRoomCard room(String id, String photoUrl) {
        return new VacantRoomCard(id, "listing-" + id, "small", 45000, "Fictional Building", "kerinchi", "Kerinchi",
                photoUrl, false, 0L, false, null, null, null);
    }
}
