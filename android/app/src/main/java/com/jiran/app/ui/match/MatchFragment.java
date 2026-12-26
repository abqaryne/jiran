package com.jiran.app.ui.match;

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
import androidx.navigation.fragment.NavHostFragment;

import com.jiran.app.R;
import com.jiran.app.data.FirestoreMatchListRepository;
import com.jiran.app.data.FirestoreMatchProfileRepository;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.data.GroupSource;
import com.jiran.app.data.MatchListRepository;
import com.jiran.app.data.MatchProfileRepository;
import com.jiran.app.data.MatchScores;
import com.jiran.app.databinding.FragmentMatchBinding;
import com.jiran.app.databinding.ItemMatchCardBinding;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.match.MatchAnswers;
import com.jiran.app.domain.match.MatchCandidate;
import com.jiran.app.domain.match.MatchRanking;
import com.jiran.app.ui.auth.LauncherActivity;
import com.jiran.app.ui.common.InfoBannerView;
import com.jiran.app.ui.common.JiranSnackbar;
import com.jiran.app.ui.group.GroupText;
import java.util.List;

/**
 * Housemates tab (E6.1 start, Figma "Housemates · Start"; E6.4 list, Figma "Match · Results"). Until all seven
 * answers are saved it shows the questions card; then the ranked Match list. A student in a Group (E9.2) sees the
 * "Your group" card instead of Create and Join, and a full Group replaces the list.
 * "Evaluate a Unit" (E9.1) is always there, because it needs no Group.
 */
public class MatchFragment extends Fragment {

    private FragmentMatchBinding binding;
    private MatchListViewModel model;
    private boolean listMode;
    private boolean leaving;
    private RentGroup group;

    protected MatchProfileRepository createRepository() { return new FirestoreMatchProfileRepository(); }
    protected MatchListRepository createListRepository() { return new FirestoreMatchListRepository(); }

    protected GroupRepository createGroupRepository() { return GroupSource.repository(); }

    protected void openGroupScreen(int destination) { NavHostFragment.findNavController(this).navigate(destination); }

    protected void openQuestions() {
        NavHostFragment.findNavController(this).navigate(R.id.matchQuestionsFragment);
    }

    protected void openProfile(String matchId) {
        NavHostFragment.findNavController(this).navigate(R.id.matchProfileFragment, MatchProfileFragment.args(matchId));
    }

    protected void openConnect(String matchId) {
        MatchConnectSheet sheet = new MatchConnectSheet();
        sheet.setArguments(MatchConnectSheet.args(matchId));
        sheet.show(getChildFragmentManager(), "connect");
    }

    protected void openRequests() {
        NavHostFragment.findNavController(this).navigate(R.id.messagesFragment);
    }

    @Override
    public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        model = MatchUi.viewModel(this, createListRepository());
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentMatchBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        binding.matchCreateGroup.setOnClickListener(button -> openGroupScreen(R.id.groupCreateFragment));
        binding.matchJoinCode.setOnClickListener(button -> openGroupScreen(R.id.groupJoinFragment));
        binding.matchEvaluate.setOnClickListener(button -> openGroupScreen(R.id.evaluateFormFragment));
        binding.matchGroupOpen.setOnClickListener(button -> openGroupScreen(R.id.groupFragment));
        binding.matchStartQuestions.setOnClickListener(button -> openQuestions());
        binding.matchListRetake.setOnClickListener(button -> openQuestions());
        binding.matchListRetry.setOnClickListener(button -> model.load());
        binding.matchFilters.setOnCheckedStateChangeListener((group, checked) -> {
            if (checked.isEmpty()) { return; }
            int id = checked.get(0);
            model.filter(id == R.id.match_filter_faculty ? MatchRanking.Filter.SAME_FACULTY
                    : id == R.id.match_filter_budget ? MatchRanking.Filter.SIMILAR_BUDGET : MatchRanking.Filter.ALL);
        });
        model.changes().observe(getViewLifecycleOwner(), ignored -> renderList());
        // The shell draws edge to edge, so the tab keeps its title below the status bar.
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, insets) -> {
            target.setPadding(0, insets.getInsets(WindowInsetsCompat.Type.systemBars()).top, 0, 0);
            return insets;
        });
        ViewCompat.requestApplyInsets(view);
    }

    @Override
    public void onStart() {
        super.onStart();
        createGroupRepository().load(new GroupRepository.Callback<GroupRepository.Loaded>() {
            @Override public void success(GroupRepository.Loaded data) { showGroup(data.group); }
            @Override public void failure(GroupRepository.Problem problem) {
                // Create and Join stay, and the Group screen they open says what is wrong.
                showGroup(null);
            }
        });
        // Refresh the card each time the tab shows, so returning from the questions updates it.
        createRepository().load(new MatchProfileRepository.Callback<MatchProfileRepository.Loaded>() {
            @Override public void success(MatchProfileRepository.Loaded value) {
                if (binding == null) { return; }
                MatchAnswers answers = value.answers == null ? new MatchAnswers() : value.answers;
                int count = answers.answeredCount();
                showList(answers.complete());
                if (answers.complete()) {
                    binding.matchQuestionsBody.setText(R.string.match_questions_done);
                    binding.matchStartQuestions.setText(R.string.match_retake_questions);
                } else if (value.exists && count > 0) {
                    binding.matchQuestionsBody.setText(getString(R.string.match_questions_draft, count));
                    binding.matchStartQuestions.setText(R.string.match_continue_questions);
                } else {
                    binding.matchQuestionsBody.setText(R.string.match_questions_body);
                    binding.matchStartQuestions.setText(R.string.match_start_questions);
                }
            }
            @Override public void failure(MatchProfileRepository.Problem problem) {
                // The start card still works; the question screen shows the load error and a retry.
            }
        });
    }

    private void showGroup(RentGroup value) {
        if (binding == null) { return; }
        group = value;
        binding.matchGroupEntries.setVisibility(group == null ? View.VISIBLE : View.GONE);
        binding.matchGroupCard.setVisibility(group == null ? View.GONE : View.VISIBLE);
        if (group != null) {
            binding.matchGroupName.setText(group.name.isEmpty() ? getString(R.string.group_title) : group.name);
            binding.matchGroupStatus.setText(GroupText.card(requireContext(), group));
        }
        showTitle();
        renderList();
    }

    private void showTitle() {
        binding.matchPageTitle.setText(!listMode ? R.string.match_title
                : group == null ? R.string.match_list_title : R.string.group_list_title);
    }

    private boolean groupFull() { return group != null && group.spotsLeft() == 0; }

    /** The list replaces the questions card and the two facts once every answer is saved. */
    private void showList(boolean complete) {
        if (binding == null) { return; }
        boolean first = complete && !listMode;
        listMode = complete;
        showTitle();
        binding.matchListSection.setVisibility(complete ? View.VISIBLE : View.GONE);
        binding.matchQuestionsCard.setVisibility(complete ? View.GONE : View.VISIBLE);
        binding.matchFactFormula.setVisibility(complete ? View.GONE : View.VISIBLE);
        binding.matchFactInitials.setVisibility(complete ? View.GONE : View.VISIBLE);
        if (MatchScores.takeChanged() || first) { model.load(); }
    }

    private void renderList() {
        if (binding == null || leaving) { return; }
        MatchListViewModel.State state = model.state();
        if (state == MatchListViewModel.State.AUTH) {
            leaving = true;
            startActivity(new Intent(requireContext(), LauncherActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            return;
        }
        int notice = MatchUi.noticeText(model.takeNotice());
        if (notice != 0) { JiranSnackbar.make(binding.getRoot(), getString(notice)).show(); }
        if (groupFull()) {
            showFull();
            return;
        }
        List<MatchCandidate> visible = model.visible();
        boolean filteredOut = model.filteredOut();
        binding.matchListLoading.setVisibility(state == MatchListViewModel.State.LOADING ? View.VISIBLE : View.GONE);
        binding.matchListError.setVisibility(state == MatchListViewModel.State.ERROR ? View.VISIBLE : View.GONE);
        if (state == MatchListViewModel.State.ERROR) {
            binding.matchListErrorBanner.setKind(InfoBannerView.Kind.WARNING);
            binding.matchListErrorBanner.setText(getString(R.string.match_list_error));
        }
        boolean empty = state == MatchListViewModel.State.EMPTY || filteredOut;
        binding.matchListEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            binding.matchListEmpty.setIcon(R.drawable.ic_group);
            binding.matchListEmpty.setTitle(getString(filteredOut ? R.string.match_list_filtered_title
                    : R.string.match_list_empty_title));
            binding.matchListEmpty.setMessage(getString(filteredOut ? R.string.match_list_filtered_body
                    : R.string.match_list_empty_body));
        }
        boolean list = state == MatchListViewModel.State.LIST;
        binding.matchFilters.setVisibility(list || filteredOut ? View.VISIBLE : View.GONE);
        binding.matchListNote.setVisibility(list && !visible.isEmpty() ? View.VISIBLE : View.GONE);
        binding.matchListCards.removeAllViews();
        if (!list) { return; }
        for (MatchCandidate match : visible) { addCard(match); }
    }

    private void showFull() {
        binding.matchListLoading.setVisibility(View.GONE);
        binding.matchListError.setVisibility(View.GONE);
        binding.matchFilters.setVisibility(View.GONE);
        binding.matchListNote.setVisibility(View.GONE);
        binding.matchListCards.removeAllViews();
        binding.matchListEmpty.setVisibility(View.VISIBLE);
        binding.matchListEmpty.setIcon(R.drawable.ic_group);
        binding.matchListEmpty.setTitle(getString(R.string.group_list_full));
        binding.matchListEmpty.setMessage(getString(R.string.group_list_full_body));
    }

    private void addCard(MatchCandidate match) {
        ItemMatchCardBinding card = ItemMatchCardBinding.inflate(getLayoutInflater(), binding.matchListCards, true);
        String initials = MatchText.initials(match);
        Integer score = match.scorePercent();
        card.matchCardAvatar.setInitial(MatchText.firstInitial(match));
        card.matchCardInitials.setText(initials);
        card.matchCardMeta.setText(MatchText.facultyYear(requireContext(), match));
        // No score is "Not enough data", never 0 (E6.4 acceptance).
        card.matchCardScore.setText(score == null ? getString(R.string.match_score_none)
                : getString(R.string.match_score_percent, score));
        card.matchCardScore.setTextAppearance(score == null ? R.style.TextAppearance_Jiran_Label
                : R.style.TextAppearance_Jiran_Headline);
        card.matchCardScoreLabel.setVisibility(score == null ? View.GONE : View.VISIBLE);
        MatchUi.bindReasons(this, card.matchCardReasons, match, true);
        card.matchCardOpen.setContentDescription((score == null ? getString(R.string.match_score_none_a11y, initials)
                : getString(R.string.match_score_a11y, initials, score)) + ". " + getString(R.string.match_card_open));
        card.matchCardOpen.setOnClickListener(row -> openProfile(match.matchId));

        MatchCandidate.State state = match.state();
        boolean busy = model.busy(match.matchId);
        boolean badge = MatchUi.stateBadge(card.matchCardState, state);
        card.matchCardState.setVisibility(badge ? View.VISIBLE : View.GONE);
        boolean pass = state == MatchCandidate.State.OPEN;
        card.matchCardPass.setVisibility(pass ? View.VISIBLE : View.GONE);
        // The badge sits at the card edge when there is no Pass button before it.
        ViewGroup.MarginLayoutParams badgeLayout = (ViewGroup.MarginLayoutParams) card.matchCardState.getLayoutParams();
        badgeLayout.setMarginStart(pass ? getResources().getDimensionPixelSize(R.dimen.spacing_12) : 0);
        card.matchCardState.setLayoutParams(badgeLayout);
        card.matchCardPass.setContentDescription(getString(R.string.match_pass_a11y, initials));
        card.matchCardPass.setEnabled(!busy);
        card.matchCardPass.setOnClickListener(button -> model.pass(match.matchId));
        boolean connect = state == MatchCandidate.State.OPEN || state == MatchCandidate.State.INCOMING;
        card.matchCardConnect.setVisibility(connect ? View.VISIBLE : View.GONE);
        card.matchCardConnect.setText(state == MatchCandidate.State.INCOMING ? R.string.match_answer_request
                : R.string.match_connect);
        card.matchCardConnect.setEnabled(!busy);
        card.matchCardConnect.setOnClickListener(button -> {
            if (state == MatchCandidate.State.INCOMING) {
                openRequests();
            } else {
                openConnect(match.matchId);
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
