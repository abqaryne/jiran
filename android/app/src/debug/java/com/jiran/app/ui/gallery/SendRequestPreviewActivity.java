package com.jiran.app.ui.gallery;

import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import com.jiran.app.ui.request.SendRequestSheet;

/** FR3.3 offline preview of the Send request sheet over a blank screen. Reopen to reset. */
public final class SendRequestPreviewActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        if (state == null) {
            SampleSendRequestRepository.INSTANCE.reset();
            SampleSendRequestSheet sheet = new SampleSendRequestSheet();
            sheet.setArguments(SendRequestSheet.args("sample-e24-listing-04", "sample-host",
                    "Small room · Fictional Sample Home 04", "450", true, SamplePhotos.name(0)));
            sheet.show(getSupportFragmentManager(), "send-request");
        }
    }
}
