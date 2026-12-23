package com.jiran.app.ui.rooms;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.jiran.app.R;
import com.jiran.app.databinding.SheetReportListingBinding;
import com.jiran.app.domain.rooms.ReportReason;

/**
 * E4.1 Report listing (Figma "Report listing" 41:1191): pick a reason, add an optional note, send. Says only
 * "The team will review this" and promises no time. Opened by {@link RoomDetailsFragment}, whose model it uses.
 */
public class ReportListingSheet extends BottomSheetDialogFragment {
    private SheetReportListingBinding binding;
    private RoomDetailsViewModel model;
    private boolean sent;

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = SheetReportListingBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        model = ((RoomDetailsFragment) requireParentFragment()).model();
        binding.reportClose.setOnClickListener(button -> dismiss());
        binding.reportReasons.setOnCheckedChangeListener((group, id) -> render());
        binding.reportSend.setOnClickListener(button -> {
            ReportReason reason = selected();
            String note = binding.reportNote.getText() == null ? "" : binding.reportNote.getText().toString();
            if (reason != null && model.report(reason, note)) {
                sent = true;
                render();
            }
        });
        model.changes().observe(getViewLifecycleOwner(), ignored -> {
            if (sent && !model.reporting()) {
                if (model.reported()) {
                    dismiss();
                    return;
                }
                sent = false;
            }
            render();
        });
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void render() {
        if (binding == null) { return; }
        boolean busy = model.reporting();
        binding.reportSend.setEnabled(selected() != null && !busy);
        binding.reportSend.setText(busy ? R.string.report_sending : R.string.report_send);
        binding.reportReasons.setEnabled(!busy);
        binding.reportNote.setEnabled(!busy);
    }

    private ReportReason selected() {
        int id = binding.reportReasons.getCheckedRadioButtonId();
        if (id == R.id.report_reason_not_real) { return ReportReason.NOT_REAL; }
        if (id == R.id.report_reason_money) { return ReportReason.MONEY_BEFORE_VIEWING; }
        if (id == R.id.report_reason_not_room) { return ReportReason.NOT_A_ROOM; }
        if (id == R.id.report_reason_other) { return ReportReason.OTHER; }
        return null;
    }
}
