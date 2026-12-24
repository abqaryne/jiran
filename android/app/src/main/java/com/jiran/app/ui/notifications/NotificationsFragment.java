package com.jiran.app.ui.notifications;

import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import com.jiran.app.R;
import com.jiran.app.data.FirestoreNotificationsRepository;
import com.jiran.app.data.NotificationsRepository;
import com.jiran.app.databinding.FragmentNotificationsBinding;
import com.jiran.app.databinding.ItemGroupRowBinding;
import com.jiran.app.domain.notification.AppNotification;
import com.jiran.app.ui.auth.LauncherActivity;
import com.jiran.app.ui.common.BadgeView;

/** E5.4 Notifications (Figma "Notifications" 41:1022): Today and Earlier; a tap marks it read and opens its screen. */
public class NotificationsFragment extends Fragment {
    private FragmentNotificationsBinding binding;
    private NotificationsViewModel model;
    private boolean leaving;

    protected NotificationsRepository createRepository() { return new FirestoreNotificationsRepository(); }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        model = new ViewModelProvider(this, new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new NotificationsViewModel(createRepository());
            }
        }).get(NotificationsViewModel.class);
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = FragmentNotificationsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            target.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(view);
        binding.notificationsBack.setOnClickListener(
                button -> NavHostFragment.findNavController(this).popBackStack());
        binding.notificationsRetry.setOnClickListener(button -> model.load());
        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
    }

    private void render() {
        if (binding == null || leaving) { return; }
        NotificationsViewModel.State state = model.state();
        if (state == NotificationsViewModel.State.AUTH) {
            leaving = true;
            startActivity(new Intent(requireContext(), LauncherActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            return;
        }
        boolean ready = state == NotificationsViewModel.State.READY;
        boolean failed = state == NotificationsViewModel.State.ERROR;
        boolean empty = ready && model.items().isEmpty();
        binding.notificationsProgress.setVisibility(
                state == NotificationsViewModel.State.LOADING ? View.VISIBLE : View.GONE);
        binding.notificationsError.setVisibility(failed ? View.VISIBLE : View.GONE);
        binding.notificationsRetry.setVisibility(failed ? View.VISIBLE : View.GONE);
        binding.notificationsEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.notificationsList.removeAllViews();
        if (!ready) { return; }
        int section = 0;
        for (AppNotification item : model.items()) {
            int next = DateUtils.isToday(item.createdAtMillis) ? R.string.notifications_today
                    : R.string.notifications_earlier;
            if (next != section) {
                section = next;
                header(next);
            }
            row(item);
        }
    }

    private void header(@StringRes int title) {
        TextView view = new TextView(requireContext());
        view.setTextAppearance(R.style.TextAppearance_Jiran_Label);
        view.setText(title);
        ViewCompat.setAccessibilityHeading(view, true);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = getResources().getDimensionPixelSize(R.dimen.spacing_16);
        binding.notificationsList.addView(view, params);
    }

    private void row(AppNotification item) {
        ItemGroupRowBinding row = ItemGroupRowBinding.inflate(getLayoutInflater(), binding.notificationsList, true);
        row.rowIcon.setImageResource(NotificationTarget.icon(item.type));
        row.rowIcon.setVisibility(View.VISIBLE);
        row.rowTitle.setText(item.title);
        row.rowDetail.setText(getString(R.string.notifications_detail, item.body, age(item.createdAtMillis)));
        row.rowEndIcon.setVisibility(View.VISIBLE);
        if (!item.read) {
            row.rowBadge.setVisibility(View.VISIBLE);
            row.rowBadge.setStatus(BadgeView.Status.BRAND);
            row.rowBadge.setText(R.string.notifications_new);
        }
        row.getRoot().setOnClickListener(view -> {
            model.markAsRead(item);
            NavHostFragment.findNavController(this).navigate(NotificationTarget.destination(item.type),
                    NotificationTarget.arguments(item));
        });
    }

    private CharSequence age(long at) {
        long now = System.currentTimeMillis();
        return now - at < DateUtils.MINUTE_IN_MILLIS ? getString(R.string.notifications_just_now)
                : DateUtils.getRelativeTimeSpanString(at, now, DateUtils.MINUTE_IN_MILLIS);
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
