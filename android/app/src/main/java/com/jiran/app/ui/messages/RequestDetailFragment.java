package com.jiran.app.ui.messages;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import com.google.android.material.chip.Chip;
import com.jiran.app.R;
import com.jiran.app.data.ConnectionGateway;
import com.jiran.app.data.FirestoreRequestsRepository;
import com.jiran.app.data.RequestsRepository;
import com.jiran.app.data.WorkerConnectionGateway;
import com.jiran.app.databinding.FragmentRequestDetailBinding;
import com.jiran.app.domain.request.ConnectionRequest;
import com.jiran.app.ui.common.InfoBannerView;
import com.jiran.app.ui.profile.ProfileText;

/** E5.1 request detail (Figma "Request · Host view"). Shares the Messages ViewModel, so a decision updates both. */
public class RequestDetailFragment extends Fragment {
    public static final String ARG_ID = "requestId";
    private FragmentRequestDetailBinding binding;
    private MessagesViewModel model;
    private String id;
    private boolean decided;

    protected RequestsRepository createRepository() { return new FirestoreRequestsRepository(); }
    protected ConnectionGateway createGateway() { return new WorkerConnectionGateway(); }
    protected void closeScreen() { NavHostFragment.findNavController(this).popBackStack(); }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        id = requireArguments().getString(ARG_ID, "");
        model = MessagesFragment.viewModel(this, createRepository(), createGateway());
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = FragmentRequestDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        binding.requestBack.setOnClickListener(button -> closeScreen());
        binding.requestDetailAccept.setOnClickListener(button -> {
            decided = true;
            model.accept(id);
        });
        binding.requestDetailDecline.setOnClickListener(button -> {
            decided = true;
            model.decline(id);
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
        if (binding == null) { return; }
        // After a decision the list is reloaded; go back so the Messages screen shows the outcome once.
        if (decided && model.deciding() == null && model.state() != MessagesViewModel.State.LOADING) {
            decided = false;
            closeScreen();
            return;
        }
        ConnectionRequest request = model.find(id);
        if (request == null) {
            if (model.state() == MessagesViewModel.State.READY) { closeScreen(); }
            return;
        }
        binding.requestDetailAvatar.setInitial(request.initials);
        binding.requestDetailName.setText(RequestText.initialsWithDots(request));
        String facultyYear = request.faculty.isEmpty() ? ""
                : request.year > 0 ? getString(R.string.request_faculty_year_detail,
                        ProfileText.faculty(requireContext(), request.faculty), request.year)
                : ProfileText.faculty(requireContext(), request.faculty);
        String room = RequestText.room(requireContext(), request.roomType);
        binding.requestDetailMeta.setText(room == null ? facultyYear
                : getString(R.string.request_meta_detail, facultyYear, room));
        binding.requestDetailTags.removeAllViews();
        for (String tag : request.lifestyleTags) {
            Chip chip = new Chip(requireContext());
            chip.setText(tag);
            chip.setClickable(false);
            chip.setCheckable(false);
            chip.setChipBackgroundColorResource(R.color.color_bg_surface);
            chip.setChipStrokeColorResource(R.color.color_text_primary);
            chip.setChipStrokeWidth(getResources().getDimension(R.dimen.stroke_thin) * 1.5f);
            chip.setTextAppearance(R.style.TextAppearance_Jiran_LabelSmall);
            binding.requestDetailTags.addView(chip);
        }
        binding.requestDetailTags.setVisibility(request.lifestyleTags.isEmpty() ? View.GONE : View.VISIBLE);
        binding.requestDetailMessage.setText(getString(R.string.request_quote, request.message));
        binding.requestDetailScore.setVisibility(request.scorePercent() == null ? View.GONE : View.VISIBLE);
        if (request.scorePercent() != null) {
            binding.requestDetailScore.setTitle(getString(R.string.request_score_title, request.scorePercent()));
            binding.requestDetailScore.setSubtitle(getString(R.string.request_score_body));
        }
        binding.requestDetailNote.setKind(InfoBannerView.Kind.INFO);
        binding.requestDetailNote.setText(getString(request.source == ConnectionRequest.Source.LISTING
                ? R.string.request_note_listing : R.string.request_note_match));
        boolean open = request.canDecide(model.now());
        binding.requestDetailFooter.setVisibility(open ? View.VISIBLE : View.GONE);
        binding.requestDetailNote.setVisibility(open ? View.VISIBLE : View.GONE);
        binding.requestDetailStatus.setVisibility(open && model.deciding() == null ? View.GONE : View.VISIBLE);
        if (!open) {
            binding.requestDetailStatus.setKind(InfoBannerView.Kind.INFO);
            binding.requestDetailStatus.setText(getString(R.string.request_closed,
                    getString(RequestText.statusLabel(request.status(model.now()))).toLowerCase(java.util.Locale.ROOT)));
        } else if (model.deciding() != null) {
            binding.requestDetailStatus.setKind(InfoBannerView.Kind.INFO);
            binding.requestDetailStatus.setText(getString(R.string.messages_deciding));
        }
        boolean free = model.deciding() == null;
        binding.requestDetailAccept.setEnabled(free);
        binding.requestDetailDecline.setEnabled(free);
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
