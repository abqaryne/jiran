package com.jiran.app.ui.rooms;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.jiran.app.R;
import com.jiran.app.databinding.SheetRoomFiltersBinding;
import com.jiran.app.domain.profile.Ringgit;
import com.jiran.app.domain.rooms.RoomFilter;
import com.jiran.app.domain.rooms.RoomFilter.GenderFilter;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * E3.2: Filters bottom sheet (Figma "Rooms · Filters" 31:378).
 * Produces a {@link RoomFilter} and applies it to the shared {@link RoomsViewModel}.
 */
public class FiltersBottomSheet extends BottomSheetDialogFragment {

    private SheetRoomFiltersBinding binding;
    private RoomsViewModel viewModel;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(RoomsViewModel.class);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetRoomFiltersBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        RoomFilter current = viewModel.getFilter().getValue();
        bindFilter(current != null ? current : RoomFilter.empty());

        binding.filtersClose.setOnClickListener(v -> dismiss());
        binding.filtersClear.setOnClickListener(v -> bindFilter(RoomFilter.empty()));
        binding.filtersApply.setOnClickListener(v -> {
            viewModel.applyFilter(readFilter());
            dismiss();
        });
    }

    private void bindFilter(RoomFilter filter) {
        binding.filtersMinBudget.setText(filter.minBudgetSen != null
                ? String.valueOf(filter.minBudgetSen / 100L) : "");
        binding.filtersMaxBudget.setText(filter.maxBudgetSen != null
                ? String.valueOf(filter.maxBudgetSen / 100L) : "");

        binding.filterTypeMaster.setChecked(filter.roomTypes.contains("master"));
        binding.filterTypeMedium.setChecked(filter.roomTypes.contains("medium"));
        binding.filterTypeSmall.setChecked(filter.roomTypes.contains("small"));

        binding.filterAreaPantai.setChecked(filter.areaIds.contains("pantai_dalam"));
        binding.filterAreaKerinchi.setChecked(filter.areaIds.contains("kerinchi"));
        binding.filterAreaBangsar.setChecked(filter.areaIds.contains("bangsar_south"));
        binding.filterAreaSec17.setChecked(filter.areaIds.contains("section_17_pj"));

        if (filter.genderFilter == GenderFilter.MALE) {
            binding.filterGenderMale.setChecked(true);
        } else if (filter.genderFilter == GenderFilter.FEMALE) {
            binding.filterGenderFemale.setChecked(true);
        } else {
            binding.filterGenderAny.setChecked(true);
        }

        binding.filterAmenityWifi.setChecked(filter.amenities.contains("wifi"));
        binding.filterAmenityAircon.setChecked(filter.amenities.contains("aircon"));
        binding.filterAmenityWasher.setChecked(filter.amenities.contains("washing_machine"));
        binding.filterAmenityCooking.setChecked(filter.amenities.contains("cooking_allowed"));
        binding.filterAmenityParking.setChecked(filter.amenities.contains("parking"));

        if (Integer.valueOf(15).equals(filter.maxTravelMinutes)) {
            binding.filterTravel15.setChecked(true);
        } else if (Integer.valueOf(25).equals(filter.maxTravelMinutes)) {
            binding.filterTravel25.setChecked(true);
        } else if (Integer.valueOf(40).equals(filter.maxTravelMinutes)) {
            binding.filterTravel40.setChecked(true);
        } else {
            binding.filterTravelAny.setChecked(true);
        }
    }

    private RoomFilter readFilter() {
        String minText = binding.filtersMinBudget.getText() != null
                ? binding.filtersMinBudget.getText().toString() : "";
        String maxText = binding.filtersMaxBudget.getText() != null
                ? binding.filtersMaxBudget.getText().toString() : "";
        Long minSen = Ringgit.toSen(minText);
        Long maxSen = Ringgit.toSen(maxText);
        if (minSen != null && maxSen != null && minSen > maxSen) {
            long swap = minSen;
            minSen = maxSen;
            maxSen = swap;
        }

        Set<String> roomTypes = new LinkedHashSet<>();
        if (binding.filterTypeMaster.isChecked()) {
            roomTypes.add("master");
        }
        if (binding.filterTypeMedium.isChecked()) {
            roomTypes.add("medium");
        }
        if (binding.filterTypeSmall.isChecked()) {
            roomTypes.add("small");
        }

        Set<String> areaIds = new LinkedHashSet<>();
        if (binding.filterAreaPantai.isChecked()) {
            areaIds.add("pantai_dalam");
        }
        if (binding.filterAreaKerinchi.isChecked()) {
            areaIds.add("kerinchi");
        }
        if (binding.filterAreaBangsar.isChecked()) {
            areaIds.add("bangsar_south");
        }
        if (binding.filterAreaSec17.isChecked()) {
            areaIds.add("section_17_pj");
        }

        GenderFilter gender = GenderFilter.ANY;
        int genderId = binding.filtersGenderGroup.getCheckedChipId();
        if (genderId == R.id.filter_gender_male) {
            gender = GenderFilter.MALE;
        } else if (genderId == R.id.filter_gender_female) {
            gender = GenderFilter.FEMALE;
        }

        Set<String> amenities = new LinkedHashSet<>();
        if (binding.filterAmenityWifi.isChecked()) {
            amenities.add("wifi");
        }
        if (binding.filterAmenityAircon.isChecked()) {
            amenities.add("aircon");
        }
        if (binding.filterAmenityWasher.isChecked()) {
            amenities.add("washing_machine");
        }
        if (binding.filterAmenityCooking.isChecked()) {
            amenities.add("cooking_allowed");
        }
        if (binding.filterAmenityParking.isChecked()) {
            amenities.add("parking");
        }

        Integer maxMinutes = null;
        int travelId = binding.filtersTravelGroup.getCheckedChipId();
        if (travelId == R.id.filter_travel_15) {
            maxMinutes = 15;
        } else if (travelId == R.id.filter_travel_25) {
            maxMinutes = 25;
        } else if (travelId == R.id.filter_travel_40) {
            maxMinutes = 40;
        }

        return new RoomFilter.Builder()
                .minBudgetSen(minSen)
                .maxBudgetSen(maxSen)
                .roomTypes(roomTypes)
                .areaIds(areaIds)
                .genderFilter(gender)
                .amenities(amenities)
                .maxTravelMinutes(maxMinutes)
                .build();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
