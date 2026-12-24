package com.jiran.app.ui.gallery;

import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import com.jiran.app.ui.contract.ContractCheckEntry;
import java.util.Locale;

/**
 * E8.3 offline preview. Stands in for the entry points until the chat (E5.2) and Profile (E10.1) are on main:
 * {@code -e entry shared|upload|profile} picks how the check was opened (default: an agreement shared in a chat) and
 * {@code -e scenario result|empty|unavailable|not_a_sample|loading} picks the answer;
 * {@code -e report sent|queued|failed|sign_in} picks what "Report a wrong result" (E8.4) answers. No Firebase, upload or AI call.
 * <pre>adb shell am start -n jiran.com/com.jiran.app.ui.gallery.ContractCheckPreviewActivity -e scenario empty</pre>
 */
public final class ContractCheckPreviewActivity extends AppCompatActivity {
    /** Display name of the fictional Host drawn in the Figma frame. */
    private static final String SAMPLE_HOST = "Aisyah";
    private static final String ARG_SHARES = "previewSharesFile";

    static boolean sharesFile(Bundle args) {
        return args != null && args.getBoolean(ARG_SHARES);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        if (state != null) { return; }
        SampleContractCheckRepository.INSTANCE.use(scenario(getIntent().getStringExtra("scenario")));
        SampleAiReportRepository.INSTANCE.use(getIntent().getStringExtra("report"));
        String entry = getIntent().getStringExtra("entry");
        Bundle args;
        if ("profile".equals(entry)) {
            args = ContractCheckEntry.args(ContractCheckEntry.Source.PROFILE, null, null);
        } else if ("upload".equals(entry)) {
            args = ContractCheckEntry.args(ContractCheckEntry.Source.CHAT_UPLOAD, null, null);
        } else {
            args = ContractCheckEntry.args(ContractCheckEntry.Source.CHAT_SHARED, SAMPLE_HOST, null);
            args.putBoolean(ARG_SHARES, true);
        }
        SampleContractUploadFragment upload = new SampleContractUploadFragment();
        upload.setArguments(args);
        getSupportFragmentManager().beginTransaction().replace(android.R.id.content, upload).commit();
    }

    private static SampleContractCheckRepository.Scenario scenario(String name) {
        if (name == null) { return SampleContractCheckRepository.Scenario.RESULT; }
        try {
            return SampleContractCheckRepository.Scenario.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknown) {
            return SampleContractCheckRepository.Scenario.RESULT;
        }
    }
}
