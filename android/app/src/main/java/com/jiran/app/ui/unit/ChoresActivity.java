package com.jiran.app.ui.unit;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.jiran.app.R;
import com.jiran.app.data.Chore;
import com.jiran.app.data.ChoreStore;
import com.jiran.app.databinding.ActivityChoresBinding;
import com.jiran.app.databinding.DialogChoreBinding;
import com.jiran.app.databinding.ItemChoreBinding;
import com.jiran.app.domain.chore.ChoreRotation;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class ChoresActivity extends AppCompatActivity {
    public static final String HOME = "householdId";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);
    private final Runnable midnight = this::render;
    private ActivityChoresBinding ui;
    private ChoresViewModel model;
    private String id;
    private AlertDialog editor;
    private String selected;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        ui = ActivityChoresBinding.inflate(getLayoutInflater());
        setContentView(ui.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(ui.getRoot(), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        id = getIntent().getStringExtra(HOME);
        model = new ViewModelProvider(this).get(modelClass());
        ui.back.setOnClickListener(v -> finish());
        ui.retry.setOnClickListener(v -> model.start(id));
        ui.add.setOnClickListener(v -> add());
        ui.plus.setOnClickListener(v -> add());
        model.state.observe(this, ignored -> render());
    }

    @Override protected void onStart() {
        super.onStart();
        if (id == null || !model.signedIn()) {
            finish();
            return;
        }
        model.start(id);
        registerReminders();
    }

    /** The sample app of debug builds (T3.1) changes only these two. */
    Class<? extends ChoresViewModel> modelClass() {
        return ChoresViewModel.class;
    }

    void registerReminders() {
        ChoreMessagingService.register(this);
    }

    @Override protected void onStop() {
        ui.rows.removeCallbacks(midnight);
        model.stop();
        super.onStop();
    }

    @Override protected void onDestroy() {
        if (editor != null) {
            editor.dismiss();
        }
        super.onDestroy();
    }

    private void render() {
        ui.rows.removeCallbacks(midnight);
        ui.rows.removeAllViews();
        ChoresViewModel.State state = model.state.getValue();
        boolean ready = state == ChoresViewModel.State.READY && model.home != null && model.chores != null;
        boolean editable = ready && "active".equals(model.home.status) && !model.saving;
        ui.plus.setEnabled(editable);
        ui.add.setEnabled(editable);
        ui.loading.setVisibility(state == ChoresViewModel.State.LOADING ? View.VISIBLE : View.GONE);
        ui.retry.setVisibility(state == ChoresViewModel.State.ERROR ? View.VISIBLE : View.GONE);
        ui.status.setText(state == ChoresViewModel.State.ERROR ? getString(R.string.chores_error) : "");
        ui.status.setVisibility(state == ChoresViewModel.State.ERROR ? View.VISIBLE : View.GONE);
        if (editor != null && editor.isShowing() && state == ChoresViewModel.State.ERROR) {
            editor.dismiss();
        }
        if (!ready) {
            return;
        }
        if ("closed".equals(model.home.status)) {
            ui.status.setText(R.string.chores_closed);
            ui.status.setVisibility(View.VISIBLE);
        }
        LocalDate today = LocalDate.now(ChoreStore.ZONE);
        ui.rows.postDelayed(midnight, Math.max(1, today.plusDays(1).atStartOfDay(ChoreStore.ZONE)
                .toInstant().toEpochMilli() - System.currentTimeMillis()));
        List<String> order = null;
        for (int section = 0; section < 2; section++) {
            boolean first = true;
            for (Chore c : model.chores) {
                ChoreRotation turn = ChoreStore.schedule(c);
                if ("active".equals(model.home.status)) {
                    turn = turn.refresh(model.home.memberUids, today);
                }
                boolean upcoming = !turn.done && !turn.dueDate.isBefore(today.plusWeeks(1));
                if (upcoming != (section == 1)) {
                    continue;
                }
                if (first) {
                    label(R.style.TextAppearance_Jiran_Section,
                            getString(upcoming ? R.string.chores_later : R.string.chores_week));
                    first = false;
                }
                if (order == null || c.choreId.equals(selected)) {
                    order = turn.rotation;
                }
                row(c, turn, today, editable);
            }
        }
        if (order == null) {
            label(R.style.TextAppearance_Jiran_Body, getString(R.string.chores_empty));
        } else {
            label(R.style.TextAppearance_Jiran_Section, getString(R.string.chores_rotation));
            showOrder(order);
            label(R.style.TextAppearance_Jiran_Meta, getString(R.string.chores_help));
        }
    }

    private void label(int style, String text) {
        TextView view = new TextView(this);
        view.setTextAppearance(style);
        view.setText(text);
        view.setPadding(0, size(R.dimen.spacing_12), 0, size(R.dimen.spacing_8));
        ui.rows.addView(view);
    }

    private int size(int dimen) {
        return getResources().getDimensionPixelSize(dimen);
    }

    private String member(String uid) {
        if (uid.equals(model.uid)) {
            return getString(R.string.chore_you);
        }
        String name = model.initials.get(uid);
        return name == null || name.isEmpty() ? getString(R.string.chore_person, model.home.memberUids.indexOf(uid) + 1)
                : name;
    }

    private void showOrder(List<String> order) {
        android.widget.HorizontalScrollView scroll = new android.widget.HorizontalScrollView(this);
        LinearLayout strip = new LinearLayout(this);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        for (String uid : order) {
            TextView avatar = new TextView(this);
            avatar.setBackgroundResource(R.drawable.bg_circle_tint);
            avatar.setGravity(Gravity.CENTER);
            avatar.setTextAppearance(R.style.TextAppearance_Jiran_Label);
            String initials = model.initials.get(uid);
            avatar.setText(initials == null || initials.isEmpty() ? member(uid).substring(0, 1) : initials.substring(0, 1));
            avatar.setContentDescription(member(uid));
            strip.addView(avatar, size(R.dimen.avatar_small), size(R.dimen.avatar_small));
            TextView arrow = new TextView(this);
            arrow.setText(uid.equals(order.get(order.size() - 1)) ? "  ↻" : "  →  ");
            strip.addView(arrow);
        }
        scroll.addView(strip);
        ui.rows.addView(scroll);
    }

    private void row(Chore chore, ChoreRotation turn, LocalDate today, boolean editable) {
        ItemChoreBinding r = ItemChoreBinding.inflate(getLayoutInflater(), ui.rows, true);
        r.name.setText(chore.task);
        if (chore.task.toLowerCase(Locale.ROOT).matches(".*(rubbish|trash|bins?|garbage).*")) {
            r.icon.setImageResource(R.drawable.ic_delete);
        }
        String date = today.equals(turn.dueDate) ? getString(R.string.chores_today) : DATE.format(turn.dueDate);
        boolean mine = model.uid.equals(turn.currentUid);
        String who = member(turn.currentUid);
        r.detail.setText(turn.done ? getString(R.string.chores_next, who, date)
                : mine ? getString(R.string.chores_yours, date) : getString(R.string.chores_theirs, who, date));
        r.mark.setVisibility(mine && !turn.done && editable ? View.VISIBLE : View.GONE);
        r.done.setVisibility(turn.done ? View.VISIBLE : View.GONE);
        r.member.setVisibility(!mine && !turn.done ? View.VISIBLE : View.GONE);
        r.member.setText(who);
        r.getRoot().setActivated(chore.choreId.equals(selected));
        if (r.getRoot().isActivated()) {
            r.getRoot().setBackgroundColor(getColor(R.color.color_brand_tint));
        }
        r.mark.setOnClickListener(v -> model.complete(chore));
        r.getRoot().setMinimumHeight(size(R.dimen.touch_target_min));
        r.getRoot().setOnClickListener(v -> {
            selected = chore.choreId;
            render();
        });
        View line = new View(this);
        line.setBackgroundResource(R.color.color_border_divider);
        ui.rows.addView(line, LinearLayout.LayoutParams.MATCH_PARENT, Math.round(getResources().getDisplayMetrics().density));
    }

    private void add() {
        DialogChoreBinding form = DialogChoreBinding.inflate(getLayoutInflater());
        List<String> order = new ArrayList<>(model.home.memberUids);
        order.remove(model.uid);
        order.add(0, model.uid);
        reorder(form.order, order);
        form.frequency.setSelection(1);
        LocalDate[] due = {LocalDate.now(ChoreStore.ZONE)};
        form.date.setText(getString(R.string.chores_due, DATE.format(due[0])));
        form.date.setOnClickListener(v -> {
            DatePickerDialog picker = new DatePickerDialog(this, (pickerView, year, month, day) -> {
                due[0] = LocalDate.of(year, month + 1, day);
                form.date.setText(getString(R.string.chores_due, DATE.format(due[0])));
            }, due[0].getYear(), due[0].getMonthValue() - 1, due[0].getDayOfMonth());
            picker.getDatePicker().setMinDate(LocalDate.now(ChoreStore.ZONE)
                    .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli());
            picker.show();
        });
        editor = new MaterialAlertDialogBuilder(this).setTitle(R.string.chores_add).setView(form.getRoot())
                .setNegativeButton(android.R.string.cancel, null).setPositiveButton(R.string.chores_add, null).show();
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String text = form.task.getText().toString().trim();
            if (text.isEmpty()) {
                form.task.setError(getString(R.string.chores_invalid));
                return;
            }
            String[] frequencies = {"daily", "weekly", "biweekly"};
            editor.dismiss();
            if (ui.add.isEnabled()) {
                model.add(text, frequencies[form.frequency.getSelectedItemPosition()], order, due[0]);
            }
        });
    }

    private void reorder(LinearLayout list, List<String> order) {
        list.removeAllViews();
        for (String uid : order) {
            TextView item = new TextView(this);
            item.setTextAppearance(R.style.TextAppearance_Jiran_Body);
            item.setText(member(uid));
            item.setMinHeight(size(R.dimen.touch_target_min));
            item.setGravity(Gravity.CENTER_VERTICAL);
            if (order.indexOf(uid) > 0) {
                item.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_arrow_upward, 0);
                item.setOnClickListener(v -> {
                    int index = order.indexOf(uid);
                    Collections.swap(order, index, index - 1);
                    reorder(list, order);
                });
            }
            list.addView(item);
        }
    }
}
