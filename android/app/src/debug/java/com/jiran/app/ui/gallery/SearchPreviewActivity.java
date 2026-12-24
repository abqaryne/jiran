package com.jiran.app.ui.gallery;

import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

/**
 * E3.5 offline preview: Rooms, the AI search and the filtered rooms.
 * {@code -e scenario result|budget|nothing|unavailable|sign_in|loading} picks the answer. No Worker, AI or Firebase call.
 * <pre>adb shell am start -n jiran.com/com.jiran.app.ui.gallery.SearchPreviewActivity -e scenario unavailable</pre>
 */
public final class SearchPreviewActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        SampleSearch.INSTANCE.use(getIntent().getStringExtra("scenario"));
        SampleAiReportRepository.INSTANCE.use(getIntent().getStringExtra("report"));
        if (state == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(android.R.id.content, new SampleRoomsFragment()).commit();
        }
    }
}
