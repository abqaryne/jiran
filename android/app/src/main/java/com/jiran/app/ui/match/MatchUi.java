package com.jiran.app.ui.match;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import com.jiran.app.R;
import com.jiran.app.data.MatchListRepository;
import com.jiran.app.databinding.ItemMatchReasonBinding;
import com.jiran.app.domain.match.MatchCandidate;
import com.jiran.app.ui.common.BadgeView;

/** Shared wiring for the E6.4 screens: the activity-scoped ViewModel, reason rows and state badges. */
final class MatchUi {
    private MatchUi() { }

    static MatchListViewModel viewModel(Fragment owner, MatchListRepository repository) {
        return new ViewModelProvider(owner.requireActivity(), new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new MatchListViewModel(repository);
            }
        }).get(MatchListViewModel.class);
    }

    static void addReason(ViewGroup into, MatchCandidate.Reason reason) {
        ItemMatchReasonBinding row = ItemMatchReasonBinding.inflate(LayoutInflater.from(into.getContext()), into, true);
        boolean different = "different".equals(reason.code);
        row.matchReasonIcon.setImageResource(different ? R.drawable.ic_error : R.drawable.ic_check);
        row.matchReasonIcon.setImageTintList(androidx.core.content.ContextCompat.getColorStateList(into.getContext(),
                different ? R.color.color_status_warning_text : R.color.color_brand_primary));
        row.matchReasonIcon.setContentDescription(into.getContext().getString(
                different ? R.string.match_reason_different_a11y : R.string.match_reason_similar_a11y));
        row.matchReasonText.setText(MatchText.reason(into.getContext(), reason));
    }

    /** Request state with a word and an icon (DESIGN.md); hidden for an open Match. */
    static boolean stateBadge(BadgeView badge, MatchCandidate.State state) {
        switch (state) {
            case REQUESTED:
                badge.setText(R.string.match_state_requested);
                badge.setStatus(BadgeView.Status.NEUTRAL);
                badge.setIcon(R.drawable.ic_schedule);
                return true;
            case INCOMING:
                badge.setText(R.string.match_state_incoming);
                badge.setStatus(BadgeView.Status.BRAND);
                badge.setIcon(R.drawable.ic_info);
                return true;
            case CONNECTED:
                badge.setText(R.string.match_state_connected);
                badge.setStatus(BadgeView.Status.SUCCESS);
                badge.setIcon(R.drawable.ic_check);
                return true;
            default:
                return false;
        }
    }

    static int noticeText(MatchListViewModel.Notice notice) {
        switch (notice) {
            case SENT: return R.string.match_notice_sent;
            case PASSED: return R.string.match_notice_passed;
            case FAILED: return R.string.match_notice_failed;
            case CHANGED: return R.string.match_notice_changed;
            default: return 0;
        }
    }
}
