package com.jiran.app.ui.unit;

import android.os.Bundle;
import android.widget.EditText;
import android.widget.Toast;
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
import com.jiran.app.databinding.ActivityHouseRulesBinding;
import com.jiran.app.databinding.ItemHouseRuleBinding;
import com.jiran.app.domain.household.HouseRules;
import java.util.ArrayList;
import java.util.List;

public class HouseRulesActivity extends AppCompatActivity {
    public static final String HOME = "householdId";
    private ActivityHouseRulesBinding ui;
    private HouseRulesViewModel model;
    private String id;
    private AlertDialog editor;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        ui = ActivityHouseRulesBinding.inflate(getLayoutInflater());
        setContentView(ui.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(ui.getRoot(), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        id = getIntent().getStringExtra(HOME);
        model = new ViewModelProvider(this).get(modelClass());
        ui.back.setOnClickListener(v -> finish());
        ui.retry.setOnClickListener(v -> model.watch(id));
        ui.add.setOnClickListener(v -> edit(-1, ""));
        ui.plus.setOnClickListener(v -> edit(-1, ""));
        model.changes.observe(this, ignored -> render());
    }

    @Override protected void onStart() {
        super.onStart();
        model.watch(id);
    }

    @Override protected void onStop() {
        model.stop();
        dismissEditor();
        super.onStop();
    }

    /** The sample app of debug builds (T3.1) changes only this. */
    Class<? extends HouseRulesViewModel> modelClass() {
        return HouseRulesViewModel.class;
    }

    private void dismissEditor() {
        if (editor != null) {
            editor.dismiss();
            editor = null;
        }
    }

    private void render() {
        HouseRules snapshot = model.snapshot;
        boolean ready = snapshot != null;
        boolean canWrite = ready && model.active && !model.saving;
        boolean empty = !ready || snapshot.rules.isEmpty();
        boolean full = ready && snapshot.rules.size() >= HouseRules.MAX_RULES;
        ui.add.setEnabled(canWrite && !full);
        ui.plus.setEnabled(ui.add.isEnabled());
        ui.retry.setVisibility(model.error ? View.VISIBLE : View.GONE);
        ui.loading.setVisibility((!ready && !model.error) || model.saving ? View.VISIBLE : View.GONE);
        ui.rows.removeAllViews();
        ui.detail.getRoot().setVisibility(empty ? View.GONE : View.VISIBLE);
        ui.warning.setVisibility(empty || !model.active ? View.GONE : View.VISIBLE);
        ui.status.setText(null);
        if (!ready || !model.active) {
            dismissEditor();
        }
        if (model.writeError != 0) {
            int message = model.writeError == 429 ? R.string.rules_limited : R.string.rules_failed;
            model.writeError = 0;
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        }
        if (!ready) {
            if (model.error) {
                ui.status.setText(R.string.rules_error);
            }
            return;
        }
        if (!model.active) {
            ui.status.setText(R.string.rules_closed);
        } else if (empty) {
            ui.status.setText(R.string.rules_empty);
            for (String example : getResources().getStringArray(R.array.rules_examples)) {
                TextView choice = new TextView(this);
                choice.setText(example);
                choice.setTextAppearance(R.style.TextAppearance_Jiran_Label);
                choice.setMinHeight(getResources().getDimensionPixelSize(R.dimen.touch_target_min));
                choice.setGravity(Gravity.CENTER_VERTICAL);
                choice.setEnabled(canWrite);
                choice.setOnClickListener(v -> edit(-1, example));
                ui.rows.addView(choice);
            }
        } else if (full) {
            ui.status.setText(R.string.rules_full);
        }
        for (int i = 0; i < snapshot.rules.size(); i++) {
            row(i, snapshot.rules.get(i));
        }
        if (!empty) {
            detail(model.selected, snapshot.rules.get(model.selected), canWrite);
        }
    }

    private void row(int index, HouseRules.Rule rule) {
        ItemHouseRuleBinding row = ItemHouseRuleBinding.inflate(getLayoutInflater(), ui.rows, true);
        row.title.setText(rule.text);
        row.count.setText(getString(R.string.rules_count, rule.acceptedBy.size(), model.members.size()));
        boolean pending = rule.waitingFor.contains(model.uid);
        row.pending.setVisibility(pending ? View.VISIBLE : View.GONE);
        row.accepted.setVisibility(pending ? View.GONE : View.VISIBLE);
        row.getRoot().setSelected(index == model.selected);
        row.getRoot().setOnClickListener(v -> {
            model.selected = index;
            render();
        });
    }

    private String label(String uid) {
        if (uid.equals(model.uid)) {
            return getString(R.string.rules_you);
        }
        String name = model.initials.get(uid);
        int number = model.members.indexOf(uid) + 1;
        if (name == null || name.isEmpty()) {
            return getString(R.string.rules_member, number);
        }
        return java.util.Collections.frequency(model.initials.values(), name) > 1 ? name + " " + number : name;
    }

    private String names(List<String> ids) {
        List<String> labels = new ArrayList<>();
        for (String uid : ids) {
            labels.add(label(uid));
        }
        return String.join(", ", labels);
    }

    private void detail(int index, HouseRules.Rule rule, boolean canWrite) {
        var panel = ui.detail;
        panel.title.setText(rule.text);
        panel.avatars.removeAllViews();
        int size = getResources().getDimensionPixelSize(R.dimen.spacing_24);
        for (String uid : rule.acceptedBy) {
            if (panel.avatars.getChildCount() >= 3) {
                break;
            }
            TextView avatar = new TextView(this);
            avatar.setText(label(uid).substring(0, 1));
            avatar.setGravity(Gravity.CENTER);
            avatar.setBackgroundResource(R.drawable.bg_circle_tint);
            avatar.setBackgroundTintList(getColorStateList(R.color.color_brand_tint_strong));
            avatar.setTextColor(getColor(R.color.color_brand_on_tint));
            avatar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            panel.avatars.addView(avatar, size, size);
        }
        TextView accepted = new TextView(this);
        accepted.setTextAppearance(R.style.TextAppearance_Jiran_Meta);
        accepted.setPaddingRelative(getResources().getDimensionPixelSize(R.dimen.spacing_8), 0, 0, 0);
        accepted.setText(rule.acceptedBy.isEmpty() ? getString(R.string.rules_none)
                : getString(R.string.rules_yes, names(rule.acceptedBy)));
        panel.avatars.addView(accepted);
        panel.waiting.setVisibility(rule.waitingFor.isEmpty() ? View.GONE : View.VISIBLE);
        panel.waiting.setText(getString(R.string.rules_wait, names(rule.waitingFor)));
        panel.accept.setVisibility(model.active && rule.waitingFor.contains(model.uid) ? View.VISIBLE : View.GONE);
        panel.accept.setEnabled(canWrite);
        panel.accept.setOnClickListener(v -> model.write("accept", index, rule.text, null));
        panel.edit.setEnabled(canWrite);
        panel.remove.setEnabled(canWrite);
        panel.edit.setOnClickListener(v -> edit(index, rule.text));
        panel.remove.setOnClickListener(v -> editor = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.rules_remove).setMessage(rule.text)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.rules_remove, (d, which) -> model.write("remove", index, rule.text, null))
                .show());
    }

    private void edit(int index, String initial) {
        boolean adding = index < 0;
        EditText input = new EditText(this);
        input.setId(R.id.rule_input);
        input.setHint(R.string.rules_hint);
        input.setText(initial);
        input.setMinHeight(getResources().getDimensionPixelSize(R.dimen.touch_target_min));
        LinearLayout box = new LinearLayout(this);
        int inset = getResources().getDimensionPixelSize(R.dimen.spacing_24);
        box.setPaddingRelative(inset, 0, inset, 0);
        box.addView(input, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        editor = new MaterialAlertDialogBuilder(this)
                .setTitle(adding ? R.string.rules_add : R.string.rules_edit)
                .setMessage(adding ? null : getString(R.string.rules_warning))
                .setView(box).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.rules_save, null).show();
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String text = input.getText().toString().trim();
            if (text.isEmpty()) {
                input.setError(getString(R.string.rules_hint));
                return;
            }
            if (text.codePointCount(0, text.length()) > HouseRules.MAX_LENGTH) {
                input.setError(getString(R.string.rules_too_long, HouseRules.MAX_LENGTH));
                return;
            }
            dismissEditor();
            model.write(adding ? "add" : "edit", index, adding ? null : initial, text);
        });
    }
}
