package com.jiran.app.ui.rooms;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.GridLayoutManager;

import com.jiran.app.R;
import com.jiran.app.data.CommuteLookup;
import com.jiran.app.data.FirestoreRoomsRepository;
import com.jiran.app.data.RemotePhotoLoader;
import com.jiran.app.data.RoomsRepository;
import com.jiran.app.data.WorkerCommuteLookup;
import com.jiran.app.databinding.FragmentRoomsBinding;
import com.jiran.app.domain.rooms.VacantRoomCard;
import com.jiran.app.ui.common.JiranSnackbar;
import java.util.function.Consumer;

/**
 * E3.1: Rooms tab (Module 2, FR2.2).
 * Shows vacant rooms joined to active, unexpired listings in a 2-column grid,
 * with search/filter entry points (E3.2/E3.5) and saved rooms navigation. The search bar opens the AI search
 * ({@link PlainSearchFragment}), which shows its privacy note before the student types.
 */
public class RoomsFragment extends Fragment {

    private FragmentRoomsBinding binding;
    private RoomsViewModel viewModel;
    private RoomCardAdapter adapter;

    protected RoomsRepository createRepository() {
        return new FirestoreRoomsRepository();
    }

    protected void loadPhoto(String url, Consumer<Bitmap> done) {
        RemotePhotoLoader.INSTANCE.loadForCard(url, done);
    }

    protected CommuteLookup createCommuteLookup() {
        return new WorkerCommuteLookup();
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        viewModel = viewModel(requireActivity(), createRepository(), createCommuteLookup());
    }

    /** Opens the plain-language search (E3.5). */
    protected void openSearch() {
        NavHostFragment.findNavController(this).navigate(R.id.plainSearchFragment);
    }

    /** The one rooms view model of the activity, shared with the Filters sheet and the AI search. */
    static RoomsViewModel viewModel(FragmentActivity activity, RoomsRepository repository, CommuteLookup lookup) {
        return new ViewModelProvider(activity, new ViewModelProvider.Factory() {
            @NonNull
            @Override
            @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
                return (T) new RoomsViewModel(repository, lookup);
            }
        }).get(RoomsViewModel.class);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentRoomsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, insets) -> {
            target.setPadding(0, insets.getInsets(WindowInsetsCompat.Type.systemBars()).top, 0, 0);
            return insets;
        });
        ViewCompat.requestApplyInsets(view);

        adapter = new RoomCardAdapter(this::loadPhoto, new RoomCardAdapter.OnCardActionListener() {
            @Override
            public void onRoomSelected(VacantRoomCard card) {
                NavHostFragment.findNavController(RoomsFragment.this).navigate(R.id.roomDetailsFragment,
                        RoomDetailsFragment.args(card.roomId));
            }

            @Override
            public void onSaveToggled(VacantRoomCard card) {
                viewModel.toggleSave(card);
            }
        });

        binding.roomsList.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        binding.roomsList.setAdapter(adapter);

        binding.roomsSavedButton.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.savedRoomsFragment));

        View.OnClickListener openFilters = v -> new FiltersBottomSheet()
                .show(getChildFragmentManager(), "room_filters");
        binding.chipFilters.setOnClickListener(openFilters);
        binding.chipBudget.setOnClickListener(openFilters);
        binding.chipRoomType.setOnClickListener(openFilters);
        binding.chipArea.setOnClickListener(openFilters);
        binding.chipCommute.setOnClickListener(openFilters);
        binding.roomsClearFilters.setOnClickListener(v -> viewModel.clearFilters());

        binding.roomsSearchBar.setOnOpen(v -> openSearch());

        binding.roomsRetry.setOnClickListener(v -> viewModel.load());

        viewModel.getState().observe(getViewLifecycleOwner(), this::renderState);
        viewModel.getErrorReason().observe(getViewLifecycleOwner(), ignored -> renderState(viewModel.getState().getValue()));
        viewModel.getActiveFilterCount().observe(getViewLifecycleOwner(), this::renderFilterCount);
        viewModel.getRooms().observe(getViewLifecycleOwner(), rooms -> adapter.submitList(rooms));
        viewModel.getNotice().observe(getViewLifecycleOwner(), notice -> {
            if (notice == null || notice == RoomsViewModel.Notice.NONE) {
                return;
            }
            int messageRes = notice == RoomsViewModel.Notice.SAVED
                    ? R.string.rooms_saved_toast
                    : (notice == RoomsViewModel.Notice.UNSAVED
                            ? R.string.rooms_unsaved_toast
                            : R.string.rooms_save_failed);
            JiranSnackbar.make(view, getString(messageRes)).show();
            viewModel.clearNotice();
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        viewModel.load();
    }

    private void renderFilterCount(Integer count) {
        if (binding == null) {
            return;
        }
        int active = count != null ? count : 0;
        binding.chipFilters.setText(active > 0
                ? getString(R.string.rooms_filter_button_count, active)
                : getString(R.string.rooms_filter_button));
        binding.chipFilters.setChecked(active > 0);
        binding.roomsClearFilters.setVisibility(active > 0 ? View.VISIBLE : View.GONE);
    }

    private void renderState(RoomsViewModel.State state) {
        if (binding == null || state == null) {
            return;
        }
        Integer count = viewModel.getActiveFilterCount().getValue();
        boolean hasFilters = count != null && count > 0;
        binding.roomsLoading.setVisibility(state == RoomsViewModel.State.LOADING ? View.VISIBLE : View.GONE);
        binding.roomsList.setVisibility(state == RoomsViewModel.State.CONTENT ? View.VISIBLE : View.GONE);
        binding.roomsEmpty.setVisibility(state == RoomsViewModel.State.EMPTY ? View.VISIBLE : View.GONE);
        if (state == RoomsViewModel.State.EMPTY) {
            binding.roomsEmptyState.setTitle(getString(
                    hasFilters ? R.string.rooms_filtered_empty_title : R.string.rooms_empty_title));
            binding.roomsEmptyState.setMessage(getString(
                    hasFilters ? R.string.rooms_filtered_empty_message : R.string.rooms_empty_message));
            binding.roomsClearFilters.setVisibility(hasFilters ? View.VISIBLE : View.GONE);
        }

        boolean error = state == RoomsViewModel.State.ERROR || state == RoomsViewModel.State.AUTH;
        binding.roomsError.setVisibility(error ? View.VISIBLE : View.GONE);
        RoomsViewModel.ErrorReason reason = viewModel.getErrorReason().getValue();
        if (state == RoomsViewModel.State.AUTH) {
            binding.roomsErrorState.setMessage(getString(R.string.rooms_auth_message));
        } else if (reason == RoomsViewModel.ErrorReason.COMMUTE_UNAVAILABLE) {
            binding.roomsErrorState.setMessage(getString(R.string.rooms_commute_filter_error));
        } else if (reason == RoomsViewModel.ErrorReason.FACULTY_REQUIRED) {
            binding.roomsErrorState.setMessage(getString(R.string.rooms_faculty_required_error));
        } else if (state == RoomsViewModel.State.ERROR) {
            binding.roomsErrorState.setMessage(getString(R.string.rooms_error_message));
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
