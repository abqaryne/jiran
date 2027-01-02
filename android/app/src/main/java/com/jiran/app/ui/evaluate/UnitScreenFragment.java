package com.jiran.app.ui.evaluate;

import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import com.jiran.app.R;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.data.UnitEvaluationRepository;
import com.jiran.app.data.UnitEvaluationSource;
import com.jiran.app.ui.common.InfoBannerView;
import com.jiran.app.ui.group.GroupScreenFragment;

/** E9.1: a Group screen that also needs the Evaluations. It works for a student without a Group too. */
public abstract class UnitScreenFragment extends GroupScreenFragment {
    static final String EVALUATION = "evaluationId";
    protected EvaluationViewModel units;

    protected UnitEvaluationRepository createEvaluationRepository() { return UnitEvaluationSource.repository(); }

    protected abstract void render(GroupRepository.Loaded group, UnitEvaluationRepository.Loaded data);

    @Override protected boolean needsGroup() { return false; }
    @Override protected boolean needsGroups() { return false; }

    public static Bundle args(String evaluationId) {
        Bundle args = new Bundle();
        args.putString(EVALUATION, evaluationId);
        return args;
    }

    protected String evaluationId() { return requireArguments().getString(EVALUATION, ""); }

    protected void open(int destination, Bundle args) {
        NavHostFragment.findNavController(this).navigate(destination, args);
    }

    /** Returns to an open comparison, so Back never walks through the same screen twice. */
    protected void openCompare() {
        if (!NavHostFragment.findNavController(this).popBackStack(R.id.compareFragment, false)) {
            open(R.id.compareFragment);
        }
    }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        units = new ViewModelProvider(this, new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new EvaluationViewModel(createEvaluationRepository());
            }
        }).get(EvaluationViewModel.class);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        units.changes().observe(getViewLifecycleOwner(), ignored -> {
            if (screen != null && groupData() != null) { render(groupData()); }
        });
    }

    @Override public void onStart() {
        super.onStart();
        units.load();
    }

    @Override protected final void render(GroupRepository.Loaded group) {
        if (units.takeSaveFailed()) { toast(getString(R.string.group_save_failed)); }
        screen.groupProgress.setVisibility(units.data() == null && !units.failed() ? View.VISIBLE : View.GONE);
        if (units.data() != null) {
            render(group, units.data());
        } else if (units.failed()) {
            showOnly(R.string.evaluate_error, InfoBannerView.Kind.DANGER);
            primary(getString(R.string.shell_gate_retry), true, units::load);
        }
    }

    protected void showOnly(int text, InfoBannerView.Kind kind) {
        screen.groupContent.removeAllViews();
        screen.groupFooter.setVisibility(View.GONE);
        banner(screen.groupContent, getString(text), kind);
    }
}
