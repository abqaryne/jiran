package com.jiran.app.ui.group;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.annotation.StyleRes;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.jiran.app.R;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.data.GroupSource;
import com.jiran.app.databinding.FragmentGroupScreenBinding;
import com.jiran.app.databinding.ItemGroupFieldBinding;
import com.jiran.app.databinding.ItemGroupRowBinding;
import com.jiran.app.domain.balance.MoneyFormat;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.profile.Ringgit;
import com.jiran.app.ui.auth.LauncherActivity;
import com.jiran.app.ui.common.InfoBannerView;
import com.jiran.app.ui.common.JiranSnackbar;
import java.util.function.Consumer;
import java.util.Collections;

/**
 * E9.2: what every Group screen shares, so each screen only writes its own content: the top bar, the sample note, the
 * loading, error and "no group" states, the footer buttons, and small helpers to add text and rows.
 */
public abstract class GroupScreenFragment extends Fragment {
    protected FragmentGroupScreenBinding screen;
    protected GroupViewModel model;
    private boolean leaving;

    /** The title in the top bar. */
    @StringRes protected abstract int title();
    /** Adds views that stay for the life of the screen, such as text fields. */
    protected void build() { }
    /** Shows the loaded data. Called after every change. */
    protected abstract void render(GroupRepository.Loaded data);
    /** False on screens that work before the student has a Group. */
    protected boolean needsGroup() { return true; }

    /** False on screens that still help a student while Groups are not available in this build. */
    protected boolean needsGroups() { return true; }

    protected boolean groupsUnavailable() { return model.state() == GroupViewModel.State.UNAVAILABLE; }

    /** The loaded data; without Groups, the same as a student who has none. Null before the first load. */
    protected GroupRepository.Loaded groupData() {
        return !needsGroups() && groupsUnavailable() ? new GroupRepository.Loaded("", null, null,
                Collections.emptyList(), Collections.emptyList()) : model.data();
    }

    protected GroupRepository createRepository() { return GroupSource.repository(); }

    protected void open(int destination) { NavHostFragment.findNavController(this).navigate(destination); }

    protected void closeScreen() {
        if (!NavHostFragment.findNavController(this).popBackStack()) { requireActivity().finish(); }
    }

    /** Goes to the Group screen without leaving finished steps behind it. */
    protected void openGroup() {
        androidx.navigation.NavController nav = NavHostFragment.findNavController(this);
        if (nav.popBackStack(R.id.groupFragment, false)) { return; }
        nav.popBackStack();
        nav.navigate(R.id.groupFragment);
    }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        model = new ViewModelProvider(this, new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new GroupViewModel(createRepository());
            }
        }).get(GroupViewModel.class);
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        screen = FragmentGroupScreenBinding.inflate(inflater, container, false);
        return screen.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            target.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(view);
        screen.groupTitle.setText(title());
        screen.groupBack.setOnClickListener(button -> closeScreen());
        screen.groupRetry.setOnClickListener(button -> model.load());
        screen.groupSample.setVisibility(model.sample() ? View.VISIBLE : View.GONE);
        build();
        model.changes().observe(getViewLifecycleOwner(), ignored -> show());
    }

    @Override public void onStart() {
        super.onStart();
        // Another Group screen may have changed the Group.
        model.load();
    }

    private void show() {
        if (screen == null || leaving) { return; }
        GroupViewModel.State state = model.state();
        if (state == GroupViewModel.State.AUTH) {
            leaving = true;
            startActivity(new Intent(requireContext(), LauncherActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            return;
        }
        boolean ready = state == GroupViewModel.State.READY || (!needsGroups() && groupsUnavailable());
        boolean missing = ready && needsGroup() && model.data().group == null;
        boolean content = ready && !missing;
        screen.groupProgress.setVisibility(state == GroupViewModel.State.LOADING ? View.VISIBLE : View.GONE);
        screen.groupScroll.setVisibility(content ? View.VISIBLE : View.GONE);
        screen.groupMessage.setVisibility(content || state == GroupViewModel.State.LOADING ? View.GONE : View.VISIBLE);
        screen.groupRetry.setVisibility(state == GroupViewModel.State.ERROR ? View.VISIBLE : View.GONE);
        if (!content) {
            screen.groupFooter.setVisibility(View.GONE);
            screen.groupMessage.setKind(state == GroupViewModel.State.ERROR ? InfoBannerView.Kind.DANGER
                    : InfoBannerView.Kind.INFO);
            screen.groupMessage.setText(getString(state == GroupViewModel.State.ERROR ? R.string.group_error
                    : missing ? R.string.group_none : R.string.group_unavailable));
            return;
        }
        GroupRepository.Problem problem = model.takeProblem();
        if (problem != null) { showProblem(problem); }
        render(groupData());
    }

    /** One message for a refused change; screens with a text field show it at the field instead. */
    protected void showProblem(GroupRepository.Problem problem) { toast(getString(problemText(problem))); }

    @StringRes protected static int problemText(GroupRepository.Problem problem) {
        switch (problem) {
            case WRONG_CODE: return R.string.group_code_wrong;
            case EXPIRED_CODE: return R.string.group_code_expired;
            case FULL: return R.string.group_full;
            case ALREADY_IN_GROUP: return R.string.group_already;
            case UNAVAILABLE: return R.string.group_unavailable;
            case STUDENT_IN_GROUP: return R.string.group_student_taken;
            case IN_HOUSEHOLD: return R.string.group_in_household;
            case CHANGED: return R.string.group_changed;
            case LIMIT: return R.string.group_limit;
            default: return R.string.group_save_failed;
        }
    }

    protected void toast(CharSequence text) { JiranSnackbar.make(screen.getRoot(), text).show(); }

    protected void primary(CharSequence text, boolean enabled, Runnable action) {
        screen.groupFooter.setVisibility(View.VISIBLE);
        screen.groupPrimary.setText(text);
        screen.groupPrimary.setEnabled(enabled && !model.busy());
        screen.groupPrimary.setOnClickListener(button -> action.run());
    }

    protected void secondary(CharSequence text, Runnable action) {
        screen.groupSecondary.setVisibility(View.VISIBLE);
        screen.groupSecondary.setText(text);
        screen.groupSecondary.setOnClickListener(button -> action.run());
    }

    protected int size(int dimen) { return getResources().getDimensionPixelSize(dimen); }

    protected TextView text(LinearLayout parent, CharSequence text, @StyleRes int appearance, int topDimen) {
        TextView view = new TextView(requireContext());
        view.setTextAppearance(appearance);
        view.setText(text);
        if (appearance == R.style.TextAppearance_Jiran_Headline || appearance == R.style.TextAppearance_Jiran_Label) {
            ViewCompat.setAccessibilityHeading(view, true);
        }
        parent.addView(view, below(topDimen));
        return view;
    }

    protected LinearLayout.LayoutParams below(int topDimen) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = size(topDimen);
        return params;
    }

    protected InfoBannerView banner(LinearLayout parent, CharSequence text, InfoBannerView.Kind kind) {
        InfoBannerView banner = new InfoBannerView(requireContext());
        banner.setKind(kind);
        banner.setText(text);
        parent.addView(banner, below(R.dimen.spacing_16));
        return banner;
    }

    /** An outlined card that holds rows. */
    protected LinearLayout card(LinearLayout parent) {
        LinearLayout card = new LinearLayout(requireContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card_outline);
        card.setPadding(size(R.dimen.spacing_16), 0, size(R.dimen.spacing_16), 0);
        parent.addView(card, below(R.dimen.spacing_12));
        return card;
    }

    protected ItemGroupRowBinding row(LinearLayout parent, CharSequence title, CharSequence detail) {
        ItemGroupRowBinding row = ItemGroupRowBinding.inflate(getLayoutInflater(), parent, true);
        row.rowTitle.setText(title);
        row.rowDetail.setText(detail);
        row.rowDetail.setVisibility(detail == null || detail.length() == 0 ? View.GONE : View.VISIBLE);
        return row;
    }

    protected ItemGroupRowBinding iconRow(LinearLayout parent, @DrawableRes int icon, CharSequence title,
            CharSequence detail) {
        ItemGroupRowBinding row = row(parent, title, detail);
        row.rowIcon.setImageResource(icon);
        row.rowIcon.setVisibility(View.VISIBLE);
        return row;
    }

    protected ItemGroupRowBinding personRow(LinearLayout parent, String name, CharSequence title, CharSequence detail) {
        ItemGroupRowBinding row = row(parent, title, detail);
        row.rowAvatar.setInitial(name);
        row.rowAvatar.setVisibility(View.VISIBLE);
        return row;
    }

    /** Makes a whole row a button. */
    protected void tap(ItemGroupRowBinding row, Runnable action) {
        row.getRoot().setOnClickListener(view -> action.run());
        row.getRoot().setForeground(requireContext().getDrawable(ripple()));
    }

    /** Asks for a room price. A wrong amount keeps the dialog open; {@code swap} adds a "Swap rooms" button. */
    protected void askAmount(CharSequence title, long startSen, long maxSen, @Nullable Runnable swap,
            Consumer<Long> done) {
        ItemGroupFieldBinding field = ItemGroupFieldBinding.inflate(getLayoutInflater());
        field.getRoot().setHint(getString(R.string.group_price_hint));
        field.fieldInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        field.fieldInput.setText(Ringgit.toInput(startSen));
        LinearLayout frame = new LinearLayout(requireContext());
        frame.setPadding(size(R.dimen.spacing_24), 0, size(R.dimen.spacing_24), 0);
        frame.addView(field.getRoot(), below(R.dimen.spacing_8));
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext()).setTitle(title)
                .setView(frame).setNegativeButton(R.string.group_cancel, null)
                .setPositiveButton(R.string.group_save, null);
        if (swap != null) { builder.setNeutralButton(R.string.group_swap, (dialog, which) -> swap.run()); }
        AlertDialog dialog = builder.create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            Long price = Ringgit.toSen(String.valueOf(field.fieldInput.getText()));
            if (price == null || price > maxSen) {
                field.getRoot().setError(getString(R.string.group_price_wrong, MoneyFormat.ringgit(maxSen)));
                return;
            }
            dialog.dismiss();
            done.accept(price);
        });
    }

    private int ripple() {
        android.util.TypedValue value = new android.util.TypedValue();
        requireContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true);
        return value.resourceId;
    }

    protected String name(RentGroup.Member member) {
        return member.person.uid.equals(model.data().myUid) ? getString(R.string.group_you) : member.person.name;
    }

    protected boolean isCreator() { return model.data().myUid.equals(model.data().group.createdByUid); }

    protected String roomName(String type) {
        return getString("master".equals(type) ? R.string.group_room_master
                : "medium".equals(type) ? R.string.group_room_medium : R.string.group_room_small);
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        screen = null;
    }
}
