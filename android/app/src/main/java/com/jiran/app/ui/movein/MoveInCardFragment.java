package com.jiran.app.ui.movein;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import com.jiran.app.R;
import com.jiran.app.data.FirestoreMoveInRepository;
import com.jiran.app.data.MoveInRepository;
import com.jiran.app.databinding.FragmentMoveInCardBinding;

/**
 * E5.3: a card that appears only while a Room waits for my confirmation. Self-contained, so a screen shows it by
 * adding this fragment (Messages and the empty Unit tab). Loading and errors stay hidden: the screen around it has
 * its own states, and the card loads again each time it is shown.
 */
public class MoveInCardFragment extends Fragment {
    private FragmentMoveInCardBinding binding;
    private MoveInViewModel model;

    protected MoveInRepository createRepository() { return new FirestoreMoveInRepository(); }
    protected void openMoveIn() { NavHostFragment.findNavController(this).navigate(R.id.moveInFragment); }

    static MoveInViewModel viewModel(Fragment owner, MoveInRepository repository) {
        return new ViewModelProvider(owner, new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new MoveInViewModel(repository);
            }
        }).get(MoveInViewModel.class);
    }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        model = viewModel(this, createRepository());
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = FragmentMoveInCardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        binding.moveInCard.setOnClickListener(card -> openMoveIn());
        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
    }

    @Override public void onStart() {
        super.onStart();
        if (model.state() != MoveInViewModel.State.LOADING) { model.reload(); }
    }

    private void render() {
        if (binding == null) { return; }
        boolean waiting = model.state() == MoveInViewModel.State.READY;
        binding.moveInCard.setVisibility(waiting ? View.VISIBLE : View.GONE);
        if (waiting) {
            binding.moveInCardTitle.setText(MoveInText.title(requireContext(), model.moveIn()));
            binding.moveInCardBody.setText(getString(R.string.move_in_card_body,
                    MoveInText.room(requireContext(), model.moveIn()), model.moveIn().buildingName));
        }
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
