package com.jiran.app.ui.gallery;

import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import com.jiran.app.ui.rooms.RoomDetailsFragment;

/**
 * E4.1 offline preview: a fictional Room. The extra "roomId" opens another sample Room
 * (sample-small, sample-medium, sample-master, sample-closed-small, sample-missing). Reopen to reset.
 */
public final class RoomDetailsPreviewActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        if (state == null) {
            SampleRoomDetailsRepository.INSTANCE.reset();
            String roomId = getIntent().getStringExtra("roomId");
            SampleRoomDetailsFragment fragment = new SampleRoomDetailsFragment();
            fragment.setArguments(RoomDetailsFragment.args(roomId == null ? "sample-small" : roomId));
            getSupportFragmentManager().beginTransaction().replace(android.R.id.content, fragment).commit();
        }
    }
}
