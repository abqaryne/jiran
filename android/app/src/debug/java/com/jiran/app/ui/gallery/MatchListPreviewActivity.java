package com.jiran.app.ui.gallery;

import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

/** E6.4 offline preview: answers already saved, so the Housemates tab opens on the Match list. Reopen to reset. */
public final class MatchListPreviewActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        if (state == null) {
            SampleMatchListRepository.INSTANCE.reset();
            SampleMatchProfileRepository.INSTANCE.fillSample();
            getSupportFragmentManager().beginTransaction()
                    .replace(android.R.id.content, new SampleMatchFragment()).commit();
        }
    }
}
