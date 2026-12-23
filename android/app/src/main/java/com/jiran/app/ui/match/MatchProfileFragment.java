package com.jiran.app.ui.match;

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
import com.jiran.app.data.FirestoreMatchListRepository;
import com.jiran.app.data.MatchListRepository;
import com.jiran.app.databinding.FragmentMatchProfileBinding;
import com.jiran.app.databinding.ItemMatchFactorBinding;
import com.jiran.app.domain.match.MatchCandidate;
import com.jiran.app.ui.common.BadgeView;
import com.jiran.app.ui.common.InfoBannerView;
import com.jiran.app.ui.common.JiranSnackbar;

/**
 * E6.4 Match profile (FR3.2, FR3.3; Figma "Match · Profile"). Shows only Match-stage fields: initials, faculty,
 * year, tags, score, reasons and the factor breakdown. Never a name, photo, phone, address or budget.
 */
public class MatchProfileFragment extends Fragment {
    public static final String ARG_MATCH = "matchId";

    private FragmentMatchProfileBinding binding;
    private MatchListViewModel model;
    private String matchId;

    public static Bundle args(String matchId) {
        Bundle args = new Bundle();
        args.putString(ARG_MATCH, matchId);
        return args;
    }

    protected MatchListRepository createRepository() { return new FirestoreMatchListRepository(); }
    protected void closeScreen() { NavHostFragment.findNavController(this).popBackStack(); }
    protected void openConnect(String id) {
        MatchConnectSheet sheet = new MatchConnectSheet();
        sheet.setArguments(MatchConnectSheet.args(id));
        sheet.show(getChildFragmentManager(), "connect");
    }
    protected void openRequests() {
        NavHostFragment.findNavController(this).navigate(R.id.messagesFragment);
    }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        matchId = requireArguments().getString(ARG_MATCH, "");
        model = MatchUi.viewModel(this, createRepository());
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = FragmentMatchProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        binding.matchProfileBack.setOnClickListener(button -> closeScreen());
        binding.matchProfilePrivacy.setKind(InfoBannerView.Kind.INFO);
        binding.matchProfilePrivacy.setText(getString(R.string.match_profile_privacy));
        binding.matchProfileReasonLabel.setStatus(BadgeView.Status.NEUTRAL);
        binding.matchProfileReasonLabel.setIcon(R.drawable.ic_calculate);
        binding.matchProfilePass.setOnClickListener(button -> model.pass(matchId));
        binding.matchProfileConnect.setOnClickListener(button -> {
            MatchCandidate match = model.find(matchId);
            if (match == null) { return; }
            if (match.state() == MatchCandidate.State.INCOMING) {
                openRequests();
            } else {
                openConnect(matchId);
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
        if (binding == null) { return; }
        MatchCandidate match = model.find(matchId);
        int notice = MatchUi.noticeText(model.takeNotice());
        if (notice != 0) { JiranSnackbar.make(binding.getRoot(), getString(notice)).show(); }
        boolean gone = match == null || match.state() == MatchCandidate.State.CLOSED;
        binding.matchProfileMissing.setVisibility(gone ? View.VISIBLE : View.GONE);
        binding.matchProfileContent.setVisibility(gone ? View.GONE : View.VISIBLE);
        binding.matchProfileFooter.setVisibility(gone ? View.GONE : View.VISIBLE);
        if (gone) {
            binding.matchProfileMissing.setKind(InfoBannerView.Kind.WARNING);
            binding.matchProfileMissing.setText(getString(R.string.match_profile_missing));
            return;
        }
        String initials = MatchText.initials(match);
        binding.matchProfileAvatar.setInitial(MatchText.firstInitial(match));
        binding.matchProfileInitials.setText(initials);
        binding.matchProfileMeta.setText(MatchText.facultyYear(requireContext(), match));
        Integer score = match.scorePercent();
        binding.matchProfileScore.setText(score == null ? getString(R.string.match_score_none)
                : getString(R.string.match_score_percent, score));
        binding.matchProfileScore.setTextAppearance(score == null ? R.style.TextAppearance_Jiran_Label
                : R.style.TextAppearance_Jiran_Headline);
        binding.matchProfileScore.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(),
                score == null ? R.color.color_text_primary : R.color.color_brand_primary));
        binding.matchProfileScoreLabel.setVisibility(score == null ? View.GONE : View.VISIBLE);
        binding.matchProfileNoScore.setVisibility(score == null ? View.VISIBLE : View.GONE);
        binding.matchProfileHeader.setContentDescription(score == null
                ? getString(R.string.match_score_none_a11y, initials)
                : getString(R.string.match_score_a11y, initials, score));

        binding.matchProfileTags.removeAllViews();
        for (String tag : match.lifestyleTags) {
            Chip chip = new Chip(requireContext());
            chip.setText(MatchText.tag(requireContext(), tag));
            chip.setClickable(false);
            chip.setCheckable(false);
            chip.setChipBackgroundColorResource(R.color.color_bg_surface);
            chip.setChipStrokeColorResource(R.color.color_text_primary);
            chip.setChipStrokeWidth(getResources().getDimension(R.dimen.stroke_thin) * 1.5f);
            chip.setTextAppearance(R.style.TextAppearance_Jiran_LabelSmall);
            binding.matchProfileTags.addView(chip);
        }
        binding.matchProfileTags.setVisibility(match.lifestyleTags.isEmpty() ? View.GONE : View.VISIBLE);

        MatchUi.bindReasons(this, binding.matchProfileReasons, match, false);
        binding.matchProfileReasonLabel.setVisibility(match.aiReasons.profile.isEmpty() ? View.VISIBLE : View.GONE);
        binding.matchProfileWhySection.setVisibility(binding.matchProfileReasons.getVisibility());

        binding.matchProfileFactors.removeAllViews();
        for (MatchCandidate.Factor factor : match.factors) {
            ItemMatchFactorBinding row = ItemMatchFactorBinding.inflate(getLayoutInflater(),
                    binding.matchProfileFactors, true);
            String name = MatchText.factorTitle(requireContext(), factor.name);
            Integer percent = factor.percent();
            String value = percent == null ? getString(R.string.match_profile_not_answered)
                    : getString(R.string.match_score_percent, percent);
            row.matchFactorName.setText(name);
            row.matchFactorValue.setText(value);
            row.matchFactorBar.setProgress(percent == null ? 0 : percent);
            row.getRoot().setContentDescription(name + ", " + value);
        }
        boolean breakdown = !match.factors.isEmpty();
        binding.matchProfileBreakdownTitle.setVisibility(breakdown ? View.VISIBLE : View.GONE);
        binding.matchProfileFactors.setVisibility(breakdown ? View.VISIBLE : View.GONE);

        MatchCandidate.State state = match.state();
        boolean busy = model.busy(matchId);
        boolean badge = state != MatchCandidate.State.INCOMING && MatchUi.stateBadge(binding.matchProfileState, state);
        binding.matchProfileState.setVisibility(badge ? View.VISIBLE : View.GONE);
        // Open: Pass and Connect. Sent: the state and Withdraw request. Incoming: Answer request. Connected: the state.
        binding.matchProfilePass.setVisibility(match.canPass() ? View.VISIBLE : View.GONE);
        binding.matchProfilePass.setText(state == MatchCandidate.State.REQUESTED ? R.string.match_withdraw
                : R.string.match_pass);
        boolean connect = state == MatchCandidate.State.OPEN || state == MatchCandidate.State.INCOMING;
        binding.matchProfileConnect.setVisibility(connect ? View.VISIBLE : View.GONE);
        binding.matchProfileConnect.setText(state == MatchCandidate.State.INCOMING ? R.string.match_answer_request
                : R.string.match_connect);
        binding.matchProfilePass.setEnabled(!busy);
        binding.matchProfileConnect.setEnabled(!busy);
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
