package com.jiran.app.ui.chat;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointForward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;
import com.jiran.app.R;
import com.jiran.app.databinding.SheetChatViewingBinding;
import com.jiran.app.domain.chat.Viewing;
import java.time.ZoneId;

/**
 * E5.2 "Arrange a viewing": any day from today (past days disabled in the picker) and any time (24-hour). Sending
 * posts the proposal card; with {@code replyTo} it changes an earlier proposal ("Suggest another time").
 */
public class ChatViewingSheet extends BottomSheetDialogFragment {
    static final String ARG_REPLY_TO = "replyTo";
    private static final String DAY = "day";
    private static final String HOUR = "hour";
    private static final String MINUTE = "minute";

    private SheetChatViewingBinding binding;
    private long day = -1;
    private int hour = -1;
    private int minute = -1;

    static Bundle args(String replyTo) {
        Bundle args = new Bundle();
        args.putString(ARG_REPLY_TO, replyTo);
        return args;
    }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (state != null) {
            day = state.getLong(DAY, -1);
            hour = state.getInt(HOUR, -1);
            minute = state.getInt(MINUTE, -1);
        }
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = SheetChatViewingBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    private ChatViewModel model() {
        Fragment parent = getParentFragment();
        return parent instanceof ChatFragment ? ((ChatFragment) parent).model() : null;
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        ChatViewModel model = model();
        if (model == null || !model.canWrite()) {
            dismissAllowingStateLoss();
            return;
        }
        String replyTo = requireArguments().getString(ARG_REPLY_TO);
        binding.chatViewingSheetTitle.setText(replyTo == null ? R.string.chat_viewing_sheet_title
                : R.string.chat_viewing_sheet_change);
        String name = model.chat() == null || model.chat().name.isEmpty() ? getString(R.string.chat_title_fallback)
                : model.chat().name;
        binding.chatViewingHelp.setText(getString(R.string.chat_viewing_help, name));
        binding.chatViewingClose.setOnClickListener(button -> dismiss());
        View.OnClickListener pickDay = field -> pickDay(model.now());
        binding.chatViewingDate.setOnClickListener(pickDay);
        binding.chatViewingDateLayout.setEndIconOnClickListener(pickDay);
        View.OnClickListener pickTime = field -> pickTime();
        binding.chatViewingTime.setOnClickListener(pickTime);
        binding.chatViewingTimeLayout.setEndIconOnClickListener(pickTime);
        binding.chatViewingSend.setOnClickListener(button -> {
            long at = Viewing.at(day, hour, minute, ZoneId.systemDefault());
            if (!Viewing.allowed(at, model.now())) {
                binding.chatViewingTimeLayout.setError(getString(R.string.chat_viewing_past_time));
                return;
            }
            if (model.propose(at, replyTo)) { dismiss(); }
        });
        reattachPickers();
        render();
    }

    private void pickDay(long now) {
        if (getChildFragmentManager().findFragmentByTag(DAY) != null) { return; }
        long first = Viewing.firstDay(now, ZoneId.systemDefault());
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.chat_viewing_pick_date)
                .setSelection(day >= first ? day : first)
                .setCalendarConstraints(new CalendarConstraints.Builder().setStart(first)
                        .setValidator(DateValidatorPointForward.from(first)).build())
                .build();
        picker.show(getChildFragmentManager(), DAY);
        reattachPickers();
    }

    private void pickTime() {
        if (getChildFragmentManager().findFragmentByTag(HOUR) != null) { return; }
        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_24H)
                .setTitleText(R.string.chat_viewing_pick_time)
                .setHour(hour >= 0 ? hour : 10)
                .setMinute(minute >= 0 ? minute : 0)
                .build();
        picker.show(getChildFragmentManager(), HOUR);
        reattachPickers();
    }

    /** Pickers survive rotation; their listeners do not, so they are set again whenever the sheet is shown. */
    @SuppressWarnings("unchecked")
    private void reattachPickers() {
        getChildFragmentManager().executePendingTransactions();
        Fragment date = getChildFragmentManager().findFragmentByTag(DAY);
        if (date instanceof MaterialDatePicker) {
            MaterialDatePicker<Long> picker = (MaterialDatePicker<Long>) date;
            picker.clearOnPositiveButtonClickListeners();
            picker.addOnPositiveButtonClickListener(selection -> {
                day = selection;
                render();
            });
        }
        Fragment time = getChildFragmentManager().findFragmentByTag(HOUR);
        if (time instanceof MaterialTimePicker) {
            MaterialTimePicker picker = (MaterialTimePicker) time;
            picker.clearOnPositiveButtonClickListeners();
            picker.addOnPositiveButtonClickListener(button -> {
                hour = picker.getHour();
                minute = picker.getMinute();
                render();
            });
        }
    }

    private void render() {
        if (binding == null) { return; }
        binding.chatViewingDate.setText(day >= 0 ? ChatFormat.day(day) : "");
        binding.chatViewingTime.setText(hour >= 0 ? ChatFormat.time(hour, minute) : "");
        binding.chatViewingTimeLayout.setError(null);
        binding.chatViewingSend.setEnabled(day >= 0 && hour >= 0);
    }

    @Override public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putLong(DAY, day);
        state.putInt(HOUR, hour);
        state.putInt(MINUTE, minute);
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
