package com.jiran.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Intent;
import android.view.View;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.jiran.app.ui.common.RoomCardView;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Verifies XML sample binding and recycled sample-to-real cards on the actual Android view. */
@RunWith(AndroidJUnit4.class)
public final class SampleRoomCardTest {
    @Test public void sampleBadgeIsAccessibleAndClearedOnReuse() {
        Intent intent = new Intent().setClassName(
                InstrumentationRegistry.getInstrumentation().getTargetContext(),
                "com.jiran.app.ui.gallery.ComponentGalleryActivity");
        try (ActivityScenario<AppCompatActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(screen -> {
                RoomCardView card = screen.findViewById(R.id.gallery_sample_room);
                TextView badge = card.findViewById(R.id.sample_badge);
                assertEquals(View.VISIBLE, badge.getVisibility());
                assertEquals(screen.getString(R.string.listing_sample_data), badge.getText().toString());
                assertNotNull(badge.getCompoundDrawablesRelative()[0]);
                card.setSampleData(false);
                assertEquals(View.GONE, badge.getVisibility());
                card.setSampleData(true);
                assertEquals(View.VISIBLE, badge.getVisibility());
                RoomCardView realCard = new RoomCardView(screen);
                assertEquals(View.GONE, realCard.findViewById(R.id.sample_badge).getVisibility());
            });
        }
    }
}
