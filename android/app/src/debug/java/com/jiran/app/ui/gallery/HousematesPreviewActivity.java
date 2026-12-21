package com.jiran.app.ui.gallery;

import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

/** FR3.1 offline preview of the Housemates start and the questions, from the Jiran UI launcher. */
public final class HousematesPreviewActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        if (state == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(android.R.id.content, new SampleMatchFragment()).commit();
        }
    }
}
