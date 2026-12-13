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

import com.jiran.app.R;
import com.jiran.app.data.FirestoreMatchProfileRepository;
import com.jiran.app.data.MatchProfileRepository;
import com.jiran.app.databinding.FragmentMatchBinding;
import com.jiran.app.domain.match.MatchAnswers;
import com.jiran.app.ui.common.JiranSnackbar;

/** Housemates tab start (E6.1, Figma "Housemates · Start"). Groups (E9.2) and the Match list (E6.4) come later. */
public class MatchFragment extends Fragment {

    private FragmentMatchBinding binding;

    protected MatchProfileRepository createRepository() { return new FirestoreMatchProfileRepository(); }

    protected void openQuestions() {
        NavHostFragment.findNavController(this).navigate(R.id.matchQuestionsFragment);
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
        View.OnClickListener later = button -> JiranSnackbar.make(view, getString(R.string.match_groups_later)).show();
        binding.matchCreateGroup.setOnClickListener(later);
        binding.matchJoinCode.setOnClickListener(later);
        binding.matchStartQuestions.setOnClickListener(button -> openQuestions());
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
        // Refresh the card each time the tab shows, so returning from the questions updates it.
        createRepository().load(new MatchProfileRepository.Callback<MatchProfileRepository.Loaded>() {
            @Override public void success(MatchProfileRepository.Loaded value) {
                if (binding == null) { return; }
                MatchAnswers answers = value.answers == null ? new MatchAnswers() : value.answers;
                int count = answers.answeredCount();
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

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
