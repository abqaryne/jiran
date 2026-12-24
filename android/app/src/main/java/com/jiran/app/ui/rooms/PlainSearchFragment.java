package com.jiran.app.ui.rooms;

import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.jiran.app.R;
import com.jiran.app.data.AiReportRepository;
import com.jiran.app.data.CommuteLookup;
import com.jiran.app.data.FirestoreAiReportRepository;
import com.jiran.app.data.FirestoreRoomsRepository;
import com.jiran.app.data.RoomsRepository;
import com.jiran.app.data.SearchRequestRepository;
import com.jiran.app.data.WorkerCommuteLookup;
import com.jiran.app.data.WorkerSearchRequestRepository;
import com.jiran.app.databinding.FragmentPlainSearchBinding;
import com.jiran.app.domain.ai.AiFeature;
import com.jiran.app.domain.rooms.RoomFilter;
import com.jiran.app.domain.rooms.RoomFilter.GenderFilter;
import com.jiran.app.domain.rooms.VacantRoomCard;
import com.jiran.app.ui.ai.AiReportSheet;
import com.jiran.app.ui.rooms.PlainSearchViewModel.State;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * E3.5 plain-language AI search (FR6.1), opened from the Rooms search bar. The student types a request, checks and
 * changes the filters the AI understood, and only "Show rooms" passes them on, through the same
 * {@link RoomsViewModel#applyFilter} as the Filters sheet. Without an AI answer the student picks the filters here.
 */
public class PlainSearchFragment extends Fragment {
    /** The quick picks drawn in Figma 41:1278. The Filters sheet takes any amount. */
    private static final long[] BUDGETS_SEN = {40000, 55000, 70000};
    private static final int[] TRAVEL_MINUTES = {15, 30, 45};
    private static final String[] ROOM_TYPES = {"master", "medium", "small"};
    private static final String SHEET_TAG = "search_filters";
    private static final float LARGE_TEXT_SCALE = 1.3f;

    private FragmentPlainSearchBinding binding;
    private PlainSearchViewModel model;
    private RoomsViewModel rooms;

    protected SearchRequestRepository createRepository() { return new WorkerSearchRequestRepository(); }

    protected RoomsRepository createRoomsRepository() { return new FirestoreRoomsRepository(); }

    protected CommuteLookup createCommuteLookup() { return new WorkerCommuteLookup(); }

    protected AiReportRepository createReportRepository() { return new FirestoreAiReportRepository(); }

    /** Back to the rooms, which already have the confirmed filters. */
    protected void closeSearch() { NavHostFragment.findNavController(this).navigateUp(); }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        rooms = RoomsFragment.viewModel(requireActivity(), createRoomsRepository(), createCommuteLookup());
        SearchRequestRepository repository = createRepository();
        model = new ViewModelProvider(this, new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new PlainSearchViewModel(repository);
            }
        }).get(PlainSearchViewModel.class);
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = FragmentPlainSearchBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, insets) -> {
            target.setPadding(0, insets.getInsets(WindowInsetsCompat.Type.systemBars()).top, 0,
                    insets.getInsets(WindowInsetsCompat.Type.ime()).bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(view);
        bindInput();
        stackHeaderForLargeText();
        binding.searchAiLabel.setOnReport(() ->
                AiReportSheet.show(this, createReportRepository(), AiFeature.SEARCH_FILTERS, null));
        binding.searchFilters.setOnClickListener(button -> openFilters(false));
        binding.searchWithoutAi.setOnClickListener(button -> openFilters(false));
        binding.searchPickShow.setOnClickListener(button -> confirm());
        bindPicks();
        model.state().observe(getViewLifecycleOwner(), this::render);
        rooms.getStudentFaculty().observe(getViewLifecycleOwner(), faculty -> render(model.state().getValue()));
        if (state == null && model.state().getValue() == State.READY) {
            EditText input = binding.searchBar.getEditText();
            input.requestFocus();
            WindowCompat.getInsetsController(requireActivity().getWindow(), input).show(WindowInsetsCompat.Type.ime());
        }
    }

    /** With large text the title would break inside a word, so the AI label goes under it. */
    private void stackHeaderForLargeText() {
        if (getResources().getConfiguration().fontScale < LARGE_TEXT_SCALE) {
            return;
        }
        binding.searchCardHeader.setOrientation(LinearLayout.VERTICAL);
        binding.searchCardHeader.setGravity(Gravity.START);
        binding.searchCardTitle.getLayoutParams().width = ViewGroup.LayoutParams.MATCH_PARENT;
        ((LinearLayout.LayoutParams) binding.searchCardTitle.getLayoutParams()).weight = 0;
    }

    private void bindInput() {
        EditText input = binding.searchBar.getEditText();
        // The view model keeps the text; without this Android would also restore its own copy into the field.
        input.setSaveEnabled(false);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(PlainSearchViewModel.MAX_LENGTH)});
        input.setText(model.text());
        input.setSelection(input.length());
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) { }

            @Override public void onTextChanged(CharSequence text, int start, int before, int count) { }

            @Override public void afterTextChanged(Editable text) {
                model.type(text.toString());
                enableReading();
            }
        });
        input.setOnEditorActionListener((field, action, event) -> {
            if (action == EditorInfo.IME_ACTION_SEARCH) {
                read();
                return true;
            }
            return false;
        });
        binding.searchRead.setOnClickListener(button -> read());
        binding.searchTryAgain.setOnClickListener(button -> read());
    }

    private void read() {
        if (!model.canRead()) { return; }
        WindowCompat.getInsetsController(requireActivity().getWindow(), binding.searchBar)
                .hide(WindowInsetsCompat.Type.ime());
        binding.searchBar.getEditText().clearFocus();
        model.read();
    }

    private void enableReading() {
        binding.searchRead.setEnabled(model.canRead());
        binding.searchTryAgain.setEnabled(model.canRead());
    }

    /** @param draft true to change what the AI understood, false to set the real filters by hand */
    private void openFilters(boolean draft) {
        if (getChildFragmentManager().isStateSaved() || getChildFragmentManager().findFragmentByTag(SHEET_TAG) != null) {
            return;
        }
        SearchFiltersSheet.create(draft).show(getChildFragmentManager(), SHEET_TAG);
    }

    RoomFilter draft() { return model.draft(); }

    void changeDraft(RoomFilter filter) { model.change(filter); }

    /** The only way from this screen's filters to the results. */
    private void confirm() {
        rooms.applyFilter(model.draft());
        closeSearch();
    }

    private void render(State state) {
        if (binding == null || state == null) { return; }
        boolean understood = state == State.UNDERSTOOD;
        boolean nothing = state == State.NOTHING;
        boolean byHand = state == State.UNAVAILABLE || state == State.SIGN_IN;
        binding.searchBar.getEditText().setEnabled(state != State.READING);
        binding.searchFilters.setEnabled(state != State.READING);
        enableReading();
        show(binding.searchRead, state == State.READY);
        show(binding.searchReading, state == State.READING);
        show(binding.searchCard, understood || nothing);
        show(binding.searchUnavailable, byHand);
        show(binding.searchTryAlso, state != State.READING && !byHand);
        if (understood || nothing) { renderCard(nothing); }
        if (byHand) {
            binding.searchProblem.setText(getString(
                    state == State.SIGN_IN ? R.string.search_sign_in : R.string.search_unavailable));
            String faculty = faculty();
            binding.searchPickTravelTitle.setText(faculty == null ? getString(R.string.search_travel_to_faculty)
                    : getString(R.string.search_travel_to, faculty));
            renderPicks();
        }
    }

    private void renderCard(boolean nothing) {
        RoomFilter filter = model.draft();
        binding.searchCardTitle.setText(nothing ? R.string.search_nothing_title : R.string.search_understood_title);
        binding.searchCardNote.setText(nothing ? R.string.search_nothing_note
                : filter.isEmpty() ? R.string.search_no_filters_left : R.string.search_understood_note);
        binding.searchChips.removeAllViews();
        for (String label : labels(filter)) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_search_chip, binding.searchChips, false);
            chip.setText(label);
            chip.setCloseIconContentDescription(getString(R.string.search_change_filter));
            View.OnClickListener change = view -> {
                chip.setChecked(true);
                openFilters(true);
            };
            chip.setOnClickListener(change);
            chip.setOnCloseIconClickListener(change);
            binding.searchChips.addView(chip);
        }
        show(binding.searchSingleAmount, model.hasSingleAmountBudget());
        if (model.hasSingleAmountBudget()) {
            binding.searchSingleAmount.setText(getString(R.string.search_single_amount, ringgit(filter.minBudgetSen)));
        }
        show(binding.searchUnmatched, !model.unmatched().isEmpty());
        binding.searchUnmatched.setText(getString(R.string.search_unmatched, String.join(", ", model.unmatched())));
        binding.searchConfirm.setText(nothing ? R.string.search_choose_filters : R.string.search_show_rooms);
        binding.searchConfirm.setOnClickListener(button -> {
            if (nothing) {
                openFilters(false);
            } else {
                confirm();
            }
        });
        show(binding.searchWithoutAi, !nothing);
    }

    /** One label per filter, in the order of Figma 31:326. Minimum and maximum are two chips, so neither is missed. */
    private List<String> labels(RoomFilter filter) {
        List<String> labels = new ArrayList<>();
        if (filter.minBudgetSen != null) {
            labels.add(getString(R.string.search_budget_min, ringgit(filter.minBudgetSen)));
        }
        if (filter.maxBudgetSen != null) {
            labels.add(getString(R.string.search_budget_max, ringgit(filter.maxBudgetSen)));
        }
        if (!filter.roomTypes.isEmpty()) {
            List<String> types = new ArrayList<>();
            for (String type : filter.roomTypes) {
                String name = getString(typeName(type));
                types.add(types.isEmpty() ? name : name.toLowerCase(Locale.ROOT));
            }
            labels.add(getString(R.string.search_room_type, either(types)));
        }
        if (!filter.areaIds.isEmpty()) {
            List<String> areas = new ArrayList<>();
            for (String area : filter.areaIds) { areas.add(getString(areaName(area))); }
            labels.add(either(areas));
        }
        if (filter.maxTravelMinutes != null) {
            String faculty = faculty();
            labels.add(faculty == null ? getString(R.string.search_travel_no_faculty, filter.maxTravelMinutes)
                    : getString(R.string.search_travel, filter.maxTravelMinutes, faculty));
        }
        if (filter.genderFilter != GenderFilter.ANY) {
            labels.add(getString(filter.genderFilter == GenderFilter.MALE
                    ? R.string.filters_gender_male : R.string.filters_gender_female));
        }
        for (String amenity : filter.amenities) { labels.add(getString(amenityName(amenity))); }
        return labels;
    }

    private String either(List<String> names) {
        String text = names.get(0);
        for (String next : names.subList(1, names.size())) { text = getString(R.string.search_or, text, next); }
        return text;
    }

    /** The quick picks of Figma 41:1278. They fill the draft, so they survive a rotation and use the same confirm step. */
    private void bindPicks() {
        for (long sen : BUDGETS_SEN) {
            pick(binding.searchPickBudget, getString(R.string.search_budget_max, ringgit(sen)), sen, () ->
                    model.draft().toBuilder().maxBudgetSen(selected(binding.searchPickBudget, Long.class)));
        }
        for (String type : ROOM_TYPES) {
            pick(binding.searchPickType, getString(typeName(type)), type, () -> {
                Set<String> types = new LinkedHashSet<>();
                for (int i = 0; i < binding.searchPickType.getChildCount(); i++) {
                    Chip chip = (Chip) binding.searchPickType.getChildAt(i);
                    if (chip.isChecked()) { types.add((String) chip.getTag()); }
                }
                return model.draft().toBuilder().roomTypes(types);
            });
        }
        for (int minutes : TRAVEL_MINUTES) {
            pick(binding.searchPickTravel, getString(R.string.search_travel_up_to, minutes), minutes, () ->
                    model.draft().toBuilder().maxTravelMinutes(selected(binding.searchPickTravel, Integer.class)));
        }
    }

    private interface Change { RoomFilter.Builder apply(); }

    private void pick(ChipGroup group, String label, Object value, Change change) {
        Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_search_chip, group, false);
        chip.setId(View.generateViewId());
        chip.setSaveEnabled(false);
        chip.setChecked(false);
        chip.setCloseIconVisible(false);
        chip.setText(label);
        chip.setTag(value);
        chip.setOnClickListener(view -> model.change(change.apply().build()));
        group.addView(chip);
    }

    private static <T> T selected(ChipGroup group, Class<T> type) {
        View chip = group.findViewById(group.getCheckedChipId());
        return chip == null ? null : type.cast(chip.getTag());
    }

    private void renderPicks() {
        RoomFilter filter = model.draft();
        check(binding.searchPickBudget, value -> value.equals(filter.maxBudgetSen));
        check(binding.searchPickType, value -> filter.roomTypes.contains((String) value));
        check(binding.searchPickTravel, value -> value.equals(filter.maxTravelMinutes));
    }

    private interface Picked { boolean test(Object value); }

    private static void check(ChipGroup group, Picked picked) {
        for (int i = 0; i < group.getChildCount(); i++) {
            Chip chip = (Chip) group.getChildAt(i);
            chip.setChecked(picked.test(chip.getTag()));
        }
    }

    private static String ringgit(long sen) { return VacantRoomCard.formatRinggit(sen); }

    @Nullable private String faculty() {
        String faculty = rooms.getStudentFaculty().getValue();
        return faculty == null || faculty.trim().isEmpty() ? null : faculty;
    }

    @StringRes private static int typeName(String type) {
        switch (type) {
            case "master": return R.string.rooms_type_master;
            case "medium": return R.string.rooms_type_medium;
            default: return R.string.rooms_type_small;
        }
    }

    @StringRes private static int areaName(String area) {
        switch (area) {
            case "pantai_dalam": return R.string.area_pantai_dalam;
            case "kerinchi": return R.string.area_kerinchi;
            case "bangsar_south": return R.string.area_bangsar_south;
            default: return R.string.area_section_17;
        }
    }

    @StringRes private static int amenityName(String amenity) {
        switch (amenity) {
            case "wifi": return R.string.amenity_wifi;
            case "aircon": return R.string.amenity_aircon;
            case "washing_machine": return R.string.amenity_washer;
            case "cooking_allowed": return R.string.amenity_cooking;
            default: return R.string.amenity_parking;
        }
    }

    private static void show(View view, boolean visible) { view.setVisibility(visible ? View.VISIBLE : View.GONE); }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
