package com.jiran.app.ui.listing;

import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.jiran.app.R;
import com.jiran.app.data.OccupantOption;
import com.jiran.app.databinding.ItemOccupantOptionBinding;
import com.jiran.app.databinding.SheetMarkOccupiedBinding;
import com.jiran.app.ui.profile.ProfileText;
import java.util.List;
import java.util.Locale;

/**
 * E5.3 Mark room occupied (Figma 35:803). Nobody is picked at first, because the choice shares the exact Unit and
 * the app has no undo for it yet. Opened by {@link MyListingFragment}, whose model it uses.
 */
public class MarkOccupiedSheet extends BottomSheetDialogFragment {
    static final String TAG = "mark_occupied";
    private static final String ROOM = "roomId";
    private static final String TYPE = "type";
    private static final String PICKED = "picked";
    /** Not a UID: Rules and the repository get no person for this choice. */
    private static final String WITHOUT_JIRAN = "/without";
    private SheetMarkOccupiedBinding binding;
    private MyListingViewModel model;
    private String picked;
    private List<OccupantOption> shown;

    static MarkOccupiedSheet of(String roomId, int typeLabel) {
        MarkOccupiedSheet sheet = new MarkOccupiedSheet();
        Bundle args = new Bundle();
        args.putString(ROOM, roomId);
        args.putInt(TYPE, typeLabel);
        sheet.setArguments(args);
        return sheet;
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = SheetMarkOccupiedBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        model = ((MyListingFragment) requireParentFragment()).model();
        picked = state == null ? null : state.getString(PICKED);
        binding.occupiedTitle.setText(getString(R.string.occupied_title, typeName()));
        binding.occupiedRetry.setOnClickListener(button -> model.loadOccupants());
        binding.occupiedConfirm.setOnClickListener(button -> {
            if (picked != null && model.markOccupied(requireArguments().getString(ROOM),
                    WITHOUT_JIRAN.equals(picked) ? null : picked)) {
                dismiss();
            }
        });
        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
    }

    /** "Small room" from the Room label; the sentence puts "the" in front of it. */
    private String typeName() { return getString(requireArguments().getInt(TYPE)); }

    private void render() {
        if (binding == null) { return; }
        if (model.needsOccupants()) {
            model.loadOccupants();
            return;
        }
        boolean loading = model.occupants() == null && !model.occupantsFailed();
        binding.occupiedLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.occupiedError.setVisibility(model.occupantsFailed() ? View.VISIBLE : View.GONE);
        binding.occupiedEmpty.setVisibility(model.occupants() != null && model.occupants().isEmpty()
                ? View.VISIBLE : View.GONE);
        // The listing ticks every second: rebuild the rows only for a new list, so TalkBack keeps its place.
        if (binding.occupiedOptions.getChildCount() == 0 || shown != model.occupants()) { buildOptions(); }
        for (int i = 0; i < binding.occupiedOptions.getChildCount(); i++) {
            View row = binding.occupiedOptions.getChildAt(i);
            ((CompoundButton) row.findViewById(R.id.option_radio)).setChecked(row.getTag().equals(picked));
        }
        binding.occupiedConfirm.setEnabled(picked != null
                && model.canMark(requireArguments().getString(ROOM)));
    }

    private void buildOptions() {
        shown = model.occupants();
        binding.occupiedOptions.removeAllViews();
        if (shown != null) {
            boolean known = WITHOUT_JIRAN.equals(picked);
            for (OccupantOption option : shown) {
                known |= option.uid.equals(picked);
                addOption(option.uid, title(option), since(option), option.initials);
            }
            if (!known) { picked = null; }
        }
        addOption(WITHOUT_JIRAN, getString(R.string.occupied_without),
                getString(R.string.occupied_without_body, typeName()), null);
    }

    private void addOption(String id, String title, String subtitle, String initials) {
        ItemOccupantOptionBinding row = ItemOccupantOptionBinding.inflate(getLayoutInflater(),
                binding.occupiedOptions, false);
        row.optionRow.setTitle(title);
        row.optionRow.setSubtitle(subtitle);
        row.optionRow.setDividerVisible(false);
        if (initials == null) {
            row.optionRow.setIcon(R.drawable.ic_person_off);
            row.getRoot().setBackground(null);
        } else {
            row.optionRow.setAvatarInitial(initials);
        }
        row.getRoot().setTag(id);
        // The whole row is one radio button for TalkBack; the drawn circle is decoration.
        ViewCompat.setAccessibilityDelegate(row.getRoot(), new androidx.core.view.AccessibilityDelegateCompat() {
            @Override public void onInitializeAccessibilityNodeInfo(@NonNull View host,
                    @NonNull AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.RadioButton");
                info.setCheckable(true);
                info.setChecked(id.equals(picked));
            }
        });
        row.getRoot().setOnClickListener(view -> {
            picked = id;
            render();
        });
        binding.occupiedOptions.addView(row.getRoot());
    }

    private String title(OccupantOption option) {
        StringBuilder name = new StringBuilder();
        for (char letter : option.initials.toCharArray()) {
            if (Character.isLetter(letter)) { name.append(Character.toUpperCase(letter)).append('.'); }
        }
        if (name.length() == 0) { name.append(option.initials); }
        if (option.faculty.isEmpty()) { return name.toString(); }
        return getString(R.string.occupied_person, name, option.year > 0
                ? getString(R.string.request_faculty_year, ProfileText.faculty(requireContext(), option.faculty),
                        option.year) : ProfileText.faculty(requireContext(), option.faculty));
    }

    private String since(OccupantOption option) {
        long now = System.currentTimeMillis();
        String ago = DateUtils.getRelativeTimeSpanString(option.sinceMillis, now, DateUtils.MINUTE_IN_MILLIS,
                DateUtils.FORMAT_ABBREV_RELATIVE).toString();
        // Mid-sentence "yesterday"; older dates keep their capital month.
        if (now - option.sinceMillis < 2 * DateUtils.DAY_IN_MILLIS) { ago = ago.toLowerCase(Locale.getDefault()); }
        return getString(option.connected ? R.string.occupied_connected : R.string.occupied_accepted, ago);
    }

    @Override public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(PICKED, picked);
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
