package com.jiran.app.ui.gallery;

import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

/** FR3.3 offline preview of Confirm move-in, from the Jiran UI launcher. Reopen to reset the sample. */
public final class MoveInPreviewActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        if (state == null) {
            SampleMoveInRepository.INSTANCE.reset();
            getSupportFragmentManager().beginTransaction()
                    .replace(android.R.id.content, new SampleMoveInFragment()).commit();
        }
    }
}
