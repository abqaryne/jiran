package com.jiran.app.ui.gallery;

import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

/** FR3.3 offline preview of Messages and Requests, from the Jiran UI launcher. Reopen to reset the sample. */
public final class MessagesPreviewActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        if (state == null) {
            SampleRequestsRepository.INSTANCE.reset();
            getSupportFragmentManager().beginTransaction()
                    .replace(android.R.id.content, new SampleMessagesFragment()).commit();
        }
    }
}
