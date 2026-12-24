package com.jiran.app.ui.movein;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import com.jiran.app.R;
import com.jiran.app.data.FirestoreMoveInRepository;
import com.jiran.app.data.MoveIn;
import com.jiran.app.data.MoveInRepository;
import com.jiran.app.data.RoomRepository;
import com.jiran.app.databinding.FragmentMoveInBinding;
import com.jiran.app.ui.auth.LauncherActivity;
import com.jiran.app.ui.common.InfoBannerView;

/**
 * E5.3 Confirm move-in (Figma "Confirm move-in" 33:722). Confirming completes the second step; the server then adds
 * the person to the Household (E7.2), so the confirmed state does not claim that they are a member yet.
 */
public class MoveInFragment extends Fragment {
    private FragmentMoveInBinding binding;
    private MoveInViewModel model;
    private boolean leaving;

    protected MoveInRepository createRepository() { return new FirestoreMoveInRepository(); }
    protected void closeScreen() { NavHostFragment.findNavController(this).popBackStack(); }
    protected void openUnitTab() {
        NavController navigation = NavHostFragment.findNavController(this);
        navigation.popBackStack();
        if (navigation.getCurrentDestination() == null
                || navigation.getCurrentDestination().getId() != R.id.unitFragment) {
            navigation.navigate(R.id.unitFragment);
        }
    }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        model = MoveInCardFragment.viewModel(this, createRepository());
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = FragmentMoveInBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        binding.moveInClose.setOnClickListener(button -> closeScreen());
        binding.moveInLater.setOnClickListener(button -> closeScreen());
        binding.moveInConfirm.setOnClickListener(button -> {
            switch (model.state()) {
                case CONFIRMED: openUnitTab();
                    break;
                case LOAD_ERROR: model.reload();
                    break;
                default: model.confirm();
                    break;
            }
        });
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            target.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
        ViewCompat.requestApplyInsets(view);
    }

    private void render() {
        if (binding == null || leaving) { return; }
        MoveInViewModel.State state = model.state();
        if (state == MoveInViewModel.State.AUTH) {
            leaving = true;
            startActivity(new Intent(requireContext(), LauncherActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            return;
        }
        boolean confirmed = state == MoveInViewModel.State.CONFIRMED;
        boolean saving = state == MoveInViewModel.State.SAVING;
        boolean details = model.canConfirm() || saving;
        int banner = banner(state);
        binding.moveInStatus.setVisibility(banner == 0 ? View.GONE : View.VISIBLE);
        if (banner != 0) {
            binding.moveInStatus.setKind(state == MoveInViewModel.State.LOAD_ERROR
                    || state == MoveInViewModel.State.SAVE_ERROR ? InfoBannerView.Kind.WARNING : InfoBannerView.Kind.INFO);
            binding.moveInStatus.setText(getString(banner));
        }
        binding.moveInHeader.setVisibility(details || confirmed ? View.VISIBLE : View.GONE);
        binding.moveInDetails.setVisibility(details ? View.VISIBLE : View.GONE);
        binding.moveInConfirm.setVisibility(details || confirmed || state == MoveInViewModel.State.LOAD_ERROR
                ? View.VISIBLE : View.GONE);
        binding.moveInConfirm.setEnabled(!saving);
        binding.moveInConfirm.setText(confirmed ? R.string.move_in_open_unit
                : state == MoveInViewModel.State.LOAD_ERROR ? R.string.move_in_retry
                : saving ? R.string.move_in_saving : R.string.move_in_confirm);
        binding.moveInLater.setVisibility(details ? View.VISIBLE : View.GONE);
        binding.moveInLater.setEnabled(!saving);
        binding.moveInIcon.setImageResource(confirmed ? R.drawable.ic_check : R.drawable.ic_key);
        if (confirmed) {
            binding.moveInTitle.setText(R.string.move_in_done_title);
            binding.moveInBody.setText(getString(R.string.move_in_done_body, model.moveIn().buildingName));
        } else if (details) {
            renderDetails(model.moveIn());
        }
    }

    private int banner(MoveInViewModel.State state) {
        switch (state) {
            case LOADING: return R.string.move_in_loading;
            case EMPTY: return R.string.move_in_empty;
            case LOAD_ERROR: return R.string.move_in_load_error;
            case SAVE_ERROR: return model.problem() == RoomRepository.Problem.CONFLICT
                    ? R.string.move_in_conflict : R.string.move_in_save_error;
            default: return 0;
        }
    }

    private void renderDetails(MoveIn moveIn) {
        binding.moveInTitle.setText(MoveInText.title(requireContext(), moveIn));
        binding.moveInBody.setText(R.string.move_in_body);
        binding.moveInRoom.setTitle(MoveInText.room(requireContext(), moveIn));
        binding.moveInRoom.setSubtitle(MoveInText.place(requireContext(), moveIn));
        binding.moveInRoom.setTrailing(MoveInText.price(requireContext(), moveIn));
        binding.moveInPeople.setTitle(getString(R.string.move_in_occupied, moveIn.occupiedRooms, moveIn.totalRooms));
        binding.moveInPeople.setSubtitle(getString(R.string.move_in_people,
                MoveInText.host(requireContext(), moveIn)));
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
