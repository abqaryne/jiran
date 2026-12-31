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
import com.jiran.app.databinding.FragmentSavedRoomsBinding;
import com.jiran.app.domain.rooms.VacantRoomCard;

import java.util.List;
import java.util.function.Consumer;

/**
 * E3.1: Saved rooms screen (Figma "Saved rooms" 33:687).
 * Displays the signed-in student's bookmarked vacant rooms and lets them unsave any room.
 */
public class SavedRoomsFragment extends Fragment {

    private FragmentSavedRoomsBinding binding;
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
        RoomsRepository repository = createRepository();
        viewModel = new ViewModelProvider(requireActivity(), new ViewModelProvider.Factory() {
            @NonNull
            @Override
            @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
                return (T) new RoomsViewModel(repository, createCommuteLookup());
            }
        }).get(RoomsViewModel.class);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentSavedRoomsBinding.inflate(inflater, container, false);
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
                NavHostFragment.findNavController(SavedRoomsFragment.this).navigate(R.id.roomDetailsFragment,
                        RoomDetailsFragment.args(card.roomId));
            }

            @Override
            public void onSaveToggled(VacantRoomCard card) {
                viewModel.toggleSave(card);
            }
        });

        binding.savedList.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        binding.savedList.setAdapter(adapter);
        binding.savedBack.setOnClickListener(v -> NavHostFragment.findNavController(this).popBackStack());
        binding.savedRetry.setOnClickListener(v -> viewModel.load());

        viewModel.getState().observe(getViewLifecycleOwner(), ignored -> render());
        viewModel.getSavedRooms().observe(getViewLifecycleOwner(), rooms -> {
            adapter.submitList(rooms);
            render();
        });
    }

    private void render() {
        if (binding == null) {
            return;
        }
        RoomsViewModel.State state = viewModel.getState().getValue();
        List<VacantRoomCard> saved = viewModel.getSavedRooms().getValue();

        boolean loading = state == RoomsViewModel.State.LOADING;
        boolean error = state == RoomsViewModel.State.ERROR || state == RoomsViewModel.State.AUTH;
        boolean hasSaved = !loading && !error && saved != null && !saved.isEmpty();
        boolean empty = !loading && !error && (saved == null || saved.isEmpty());

        binding.savedLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.savedList.setVisibility(hasSaved ? View.VISIBLE : View.GONE);
        binding.savedEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.savedError.setVisibility(error ? View.VISIBLE : View.GONE);
        if (state == RoomsViewModel.State.AUTH) {
            binding.savedErrorState.setMessage(getString(R.string.rooms_auth_message));
        } else if (state == RoomsViewModel.State.ERROR) {
            binding.savedErrorState.setMessage(getString(R.string.rooms_error_message));
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
