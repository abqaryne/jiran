package com.jiran.app.ui.match;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import com.jiran.app.R;
import com.jiran.app.data.FirestoreMatchProfileRepository;
import com.jiran.app.data.MatchProfileRepository;
import com.jiran.app.databinding.FragmentMatchQuestionsBinding;
import com.jiran.app.domain.match.MatchAnswers;
import com.jiran.app.ui.auth.LauncherActivity;
import com.jiran.app.ui.common.InfoBannerView;
import com.jiran.app.ui.common.JiranSnackbar;

/** E6.1 question flow, one question per page. Choices, scale and budget share this screen. */
public class MatchQuestionsFragment extends Fragment {
    private static final int[] TITLES = {R.string.match_q_sleep, R.string.match_q_cleanliness, R.string.match_q_noise,
        R.string.match_q_cooking, R.string.match_q_smoking, R.string.match_q_pets, R.string.match_q_budget};
    private static final int[] HINTS = {R.string.match_q_sleep_hint, R.string.match_q_cleanliness_hint,
        R.string.match_q_noise_hint, R.string.match_q_cooking_hint, R.string.match_q_smoking_hint,
        R.string.match_q_pets_hint, R.string.match_q_budget_hint};
    private static final int[][] SCALE_LABELS = {{R.string.match_cleanliness_low, R.string.match_cleanliness_high},
        {R.string.match_noise_low, R.string.match_noise_high}, {R.string.match_cooking_low, R.string.match_cooking_high}};

    private FragmentMatchQuestionsBinding binding;
    private MatchQuestionsViewModel model;
    private boolean rendering;
    private boolean leaving;

    protected MatchProfileRepository createRepository() { return new FirestoreMatchProfileRepository(); }

    protected void closeScreen() { NavHostFragment.findNavController(this).popBackStack(); }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        model = new ViewModelProvider(this, new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new MatchQuestionsViewModel(createRepository());
            }
        }).get(MatchQuestionsViewModel.class);
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = FragmentMatchQuestionsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        binding.questionsNav.setOnClickListener(button -> {
            if (model.index() == 0) {
                model.close();
            } else {
                model.back();
            }
        });
        binding.questionsNext.setOnClickListener(button -> model.next());
        binding.questionsRetry.setOnClickListener(button -> {
            if (model.state() == MatchQuestionsViewModel.State.LOAD_ERROR) {
                model.reload();
            } else {
                model.next();
            }
        });
        TextWatcher budget = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) {
                if (!rendering) {
                    model.budget(binding.questionsBudgetMin.getText().toString(),
                            binding.questionsBudgetMax.getText().toString());
                }
            }
        };
        binding.questionsBudgetMin.addTextChangedListener(budget);
        binding.questionsBudgetMax.addTextChangedListener(budget);
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (model.index() == 0) {
                    model.close();
                } else {
                    model.back();
                }
            }
        });
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            target.setPadding(bars.left, bars.top, bars.right,
                    Math.max(bars.bottom, insets.getInsets(WindowInsetsCompat.Type.ime()).bottom));
            return insets;
        });
        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
        ViewCompat.requestApplyInsets(view);
    }

    private void render() {
        if (binding == null || leaving) { return; }
        MatchQuestionsViewModel.State state = model.state();
        if (state == MatchQuestionsViewModel.State.AUTH) {
            leaving = true;
            startActivity(new Intent(requireContext(), LauncherActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            return;
        }
        if (state == MatchQuestionsViewModel.State.CLOSED || state == MatchQuestionsViewModel.State.DONE) {
            leaving = true;
            if (state == MatchQuestionsViewModel.State.DONE) {
                JiranSnackbar.make(requireActivity().findViewById(android.R.id.content), getString(R.string.match_saved)).show();
            }
            closeScreen();
            return;
        }
        rendering = true;
        int index = model.index();
        MatchAnswers answers = model.answers();
        binding.questionsCounter.setText(getString(R.string.match_counter, index + 1, MatchAnswers.QUESTIONS));
        binding.questionsProgress.setProgress(index + 1, MatchAnswers.QUESTIONS);
        binding.questionsNav.setIconResource(index == 0 ? R.drawable.ic_close : R.drawable.ic_arrow_back);
        binding.questionsNav.setContentDescription(getString(index == 0 ? R.string.match_questions_close
                : R.string.match_questions_back));
        binding.questionsNav.setEnabled(!model.busy());
        binding.questionsTitle.setText(TITLES[index]);
        binding.questionsHint.setText(HINTS[index]);
        boolean loaded = state != MatchQuestionsViewModel.State.LOADING && state != MatchQuestionsViewModel.State.LOAD_ERROR;
        binding.questionsTitle.setVisibility(loaded ? View.VISIBLE : View.GONE);
        binding.questionsHint.setVisibility(loaded ? View.VISIBLE : View.GONE);
        binding.questionsOptions.setVisibility(loaded && (index == 0 || index == 4 || index == 5) ? View.VISIBLE : View.GONE);
        binding.questionsScaleBlock.setVisibility(loaded && index >= 1 && index <= 3 ? View.VISIBLE : View.GONE);
        binding.questionsBudgetBlock.setVisibility(loaded && index == 6 ? View.VISIBLE : View.GONE);
        // Smoking and pets are yes or no, so "Different" on a Match tells the other student the answer: say so first.
        binding.questionsNote.setText(getString(index == 4 || index == 5 ? R.string.match_note_visible : R.string.match_note_honest));
        binding.questionsNote.setVisibility(loaded && index >= 1 && index <= 5 ? View.VISIBLE : View.GONE);
        if (index == 0) {
            renderSleep(answers);
        } else if (index <= 3) {
            Integer value = index == 1 ? answers.cleanliness : index == 2 ? answers.noise : answers.cooking;
            renderScale(value, SCALE_LABELS[index - 1]);
        } else if (index <= 5) {
            renderYesNo(index == 4 ? answers.smoking : answers.pets);
        } else {
            if (!binding.questionsBudgetMin.getText().toString().equals(model.budgetMinText())) {
                binding.questionsBudgetMin.setText(model.budgetMinText());
            }
            if (!binding.questionsBudgetMax.getText().toString().equals(model.budgetMaxText())) {
                binding.questionsBudgetMax.setText(model.budgetMaxText());
            }
            binding.questionsBudgetError.setVisibility(model.budgetRangeError() ? View.VISIBLE : View.GONE);
        }
        binding.questionsNext.setText(model.last() ? R.string.match_finish : R.string.match_next);
        binding.questionsNext.setEnabled(model.canNext());
        renderStatus(state);
        rendering = false;
    }

    private void renderStatus(MatchQuestionsViewModel.State state) {
        int message = 0;
        InfoBannerView.Kind kind = InfoBannerView.Kind.INFO;
        if (state == MatchQuestionsViewModel.State.LOADING) {
            message = R.string.match_answers_loading;
        } else if (state == MatchQuestionsViewModel.State.SAVING) {
            message = R.string.match_saving;
        } else if (state == MatchQuestionsViewModel.State.LOAD_ERROR) {
            message = R.string.match_load_error;
            kind = InfoBannerView.Kind.WARNING;
        } else if (state == MatchQuestionsViewModel.State.SAVE_ERROR) {
            message = R.string.match_save_error;
            kind = InfoBannerView.Kind.WARNING;
        }
        binding.questionsStatus.setVisibility(message == 0 ? View.GONE : View.VISIBLE);
        if (message != 0) {
            binding.questionsStatus.setKind(kind);
            binding.questionsStatus.setText(getString(message));
        }
        binding.questionsRetry.setVisibility(state == MatchQuestionsViewModel.State.LOAD_ERROR ? View.VISIBLE : View.GONE);
    }

    private void renderSleep(MatchAnswers answers) {
        MatchAnswers.Sleep selected = answers.sleep == null ? null : MatchAnswers.Sleep.fromMinutes(answers.sleep);
        binding.questionsOptions.removeAllViews();
        addOption(R.string.match_sleep_early, R.string.match_sleep_early_hint, selected == MatchAnswers.Sleep.BEFORE_11PM,
                () -> model.sleep(MatchAnswers.Sleep.BEFORE_11PM));
        addOption(R.string.match_sleep_average, R.string.match_sleep_average_hint,
                selected == MatchAnswers.Sleep.ELEVEN_TO_ONE, () -> model.sleep(MatchAnswers.Sleep.ELEVEN_TO_ONE));
        addOption(R.string.match_sleep_late, R.string.match_sleep_late_hint, selected == MatchAnswers.Sleep.AFTER_1AM,
                () -> model.sleep(MatchAnswers.Sleep.AFTER_1AM));
    }

    private void renderYesNo(Boolean value) {
        binding.questionsOptions.removeAllViews();
        addOption(R.string.match_yes, 0, Boolean.TRUE.equals(value), () -> model.yesNo(true));
        addOption(R.string.match_no, 0, Boolean.FALSE.equals(value), () -> model.yesNo(false));
    }

    private void addOption(int title, int hint, boolean selected, Runnable select) {
        View row = getLayoutInflater().inflate(R.layout.item_match_option, binding.questionsOptions, false);
        ((TextView) row.findViewById(R.id.option_title)).setText(title);
        TextView hintView = row.findViewById(R.id.option_hint);
        hintView.setVisibility(hint == 0 ? View.GONE : View.VISIBLE);
        if (hint != 0) { hintView.setText(hint); }
        ImageView radio = row.findViewById(R.id.option_radio);
        radio.setImageResource(selected ? R.drawable.ic_radio_button_checked : R.drawable.ic_radio_button_unchecked);
        radio.setColorFilter(ContextCompat.getColor(requireContext(),
                selected ? R.color.color_brand_primary : R.color.color_text_secondary));
        row.setSelected(selected);
        row.setEnabled(!model.busy());
        row.setContentDescription(getString(title) + (hint == 0 ? "" : ", " + getString(hint))
                + (selected ? ", " + getString(R.string.match_selected) : ""));
        row.setOnClickListener(view -> select.run());
        binding.questionsOptions.addView(row);
    }

    private void renderScale(Integer value, int[] labels) {
        binding.questionsScale.removeAllViews();
        int gap = getResources().getDimensionPixelSize(R.dimen.spacing_8);
        for (int stored = 0; stored <= MatchAnswers.SCALE_MAX; stored++) {
            TextView cell = new TextView(requireContext());
            int shown = stored + 1;
            cell.setText(String.valueOf(shown));
            cell.setTextAppearance(R.style.TextAppearance_Jiran_Label);
            cell.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_primary));
            cell.setBackgroundResource(R.drawable.bg_option);
            cell.setGravity(android.view.Gravity.CENTER_VERTICAL);
            cell.setPadding(getResources().getDimensionPixelSize(R.dimen.spacing_12), 0, 0, 0);
            cell.setMinHeight(getResources().getDimensionPixelSize(R.dimen.touch_target_min));
            boolean selected = value != null && value == stored;
            cell.setSelected(selected);
            cell.setClickable(true);
            cell.setFocusable(true);
            cell.setEnabled(!model.busy());
            cell.setContentDescription(getString(R.string.match_scale_value, shown, getString(labels[0]), getString(labels[1]))
                    + (selected ? ", " + getString(R.string.match_selected) : ""));
            int answer = stored;
            cell.setOnClickListener(view -> model.scale(answer));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (stored > 0) { params.setMarginStart(gap); }
            binding.questionsScale.addView(cell, params);
        }
        binding.questionsScaleLow.setText(labels[0]);
        binding.questionsScaleHigh.setText(labels[1]);
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
