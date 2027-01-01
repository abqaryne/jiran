package com.jiran.app.ui.listing;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.TextViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.jiran.app.R;
import com.jiran.app.data.FirestoreMyListingRepository;
import com.jiran.app.data.MyListingRepository;
import com.jiran.app.data.RemotePhotoLoader;
import com.jiran.app.data.RoomAllocation;
import com.jiran.app.data.RoomRepository;
import com.jiran.app.databinding.FragmentMyListingBinding;
import com.jiran.app.domain.auth.VerifiedHostPolicy;
import com.jiran.app.ui.auth.LauncherActivity;
import com.jiran.app.ui.common.BadgeView;
import com.jiran.app.ui.common.InfoBannerView;
import com.jiran.app.ui.common.ListRowView;
import com.jiran.app.ui.common.PhotoPreview;
import java.math.BigInteger;
import java.util.function.Consumer;

/** Host listing management; request details use only the message and status, never private profiles. */
public class MyListingFragment extends Fragment {
    private FragmentMyListingBinding binding;
    private MyListingViewModel model;
    private String hostUid;
    private boolean leaving;
    private androidx.appcompat.app.AlertDialog requestDialog;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            model.tick();
            handler.postDelayed(this, 1000);
        }
    };
    private final FirebaseAuth.IdTokenListener hostListener = auth -> checkHost();
    MyListingViewModel model() { return model; }
    protected void loadPhoto(String url, Consumer<Bitmap> done) {
        RemotePhotoLoader.INSTANCE.loadForCard(url, done);
    }

    protected boolean allowsSampleData() { return false; }
    /** The sample app hides the note, so its screens can be recorded for the video (T3.1). */
    protected boolean showsSampleNote() { return allowsSampleData(); }
    protected MyListingRepository createRepository() { return new FirestoreMyListingRepository(); }
    protected void closeScreen() { NavHostFragment.findNavController(this).popBackStack(); }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!allowsSampleData()) {
            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            hostUid = state == null ? (user == null ? "" : user.getUid()) : state.getString("hostUid", "");
        }
        String id = getArguments() == null ? null : getArguments().getString("listingId");
        model = new ViewModelProvider(this, new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new MyListingViewModel(id, createRepository(), System::currentTimeMillis);
            }
        }).get(MyListingViewModel.class);
    }
    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentMyListingBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }
    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        binding.myListingBack.setOnClickListener(button -> closeScreen());
        binding.myListingRenew.setOnClickListener(button -> model.renew());
        binding.myListingRefresh.setOnClickListener(button -> {
            PopupMenu menu = new PopupMenu(requireContext(), button);
            menu.getMenu().add(R.string.my_listing_refresh).setEnabled(binding.myListingRefresh.isEnabled());
            menu.setOnMenuItemClickListener(item -> {
                model.reload();
                return true;
            });
            menu.show();
        });
        binding.myListingSample.setVisibility(showsSampleNote() ? View.VISIBLE : View.GONE);
        binding.myListingSample.setText(getString(R.string.my_listing_sample));
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            target.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
        ViewCompat.requestApplyInsets(view);
    }
    private MyListingRepository.Listing rendered;
    private boolean renderedEnabled;
    private void render() {
        if (binding == null || leaving) { return; }
        if (model.state() == MyListingViewModel.State.AUTH) {
            leaving = true;
            if (requestDialog != null) { requestDialog.dismiss(); }
            Intent intent = new Intent(requireContext(), LauncherActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            requireActivity().finish();
            return;
        }
        MyListingRepository.Listing listing = model.listing();
        binding.myListingContent.setVisibility(listing == null ? View.GONE : View.VISIBLE);
        boolean busy = model.state() == MyListingViewModel.State.LOADING || model.state() == MyListingViewModel.State.SAVING;
        binding.myListingRefresh.setEnabled(!busy);
        binding.myListingRenew.setEnabled(model.canRenew());
        int feedback = R.string.my_listing_loading;
        switch (model.state()) {
            case EMPTY: feedback = R.string.my_listing_empty;
                break;
            case SAVING: feedback = R.string.my_listing_saving;
                break;
            case LOAD_ERROR: feedback = R.string.my_listing_load_error;
                break;
            case SAVE_ERROR:
                feedback = model.problem() == RoomRepository.Problem.CONFLICT ? R.string.my_listing_conflict
                        : listing != null && listing.vacantRooms() == 0 ? R.string.my_listing_close_error
                        : R.string.my_listing_save_error;
                break;
            default: break;
        }
        binding.myListingFeedback.setVisibility(model.state() == MyListingViewModel.State.READY ? View.GONE : View.VISIBLE);
        binding.myListingFeedback.setKind(model.state() == MyListingViewModel.State.SAVE_ERROR
                || model.state() == MyListingViewModel.State.LOAD_ERROR ? InfoBannerView.Kind.WARNING : InfoBannerView.Kind.INFO);
        binding.myListingFeedback.setText(getString(feedback));
        if (listing == null) {
            rendered = null;
            return;
        }
        binding.myListingBuilding.setText(listing.buildingName);
        String status = model.status();
        boolean active = "active".equals(status);
        boolean expired = "expired".equals(status);
        boolean full = listing.vacantRooms() == 0;
        binding.myListingBadge.setStatus(active ? BadgeView.Status.SUCCESS
                : expired ? BadgeView.Status.WARNING : BadgeView.Status.NEUTRAL);
        binding.myListingBadge.setIcon(active ? R.drawable.ic_check : expired ? R.drawable.ic_schedule : R.drawable.ic_close);
        binding.myListingBadge.setText(active ? R.string.my_listing_badge_live
                : expired ? R.string.my_listing_badge_expired : R.string.my_listing_badge_closed);
        binding.myListingMeta.setVisibility(listing.totalRentSen < 0 ? View.GONE : View.VISIBLE);
        if (listing.totalRentSen >= 0) {
            binding.myListingMeta.setText(getString(R.string.my_listing_meta,
                    RoomPricesViewModel.display(BigInteger.valueOf(listing.totalRentSen)),
                    listing.depositSen < 0 ? "-" : RoomPricesViewModel.display(BigInteger.valueOf(listing.depositSen))));
        }
        binding.myListingStatus.setText(active ? getString(R.string.my_listing_active, model.daysRemaining())
                : getString(expired ? R.string.my_listing_expired_title
                : full ? R.string.my_listing_full : R.string.my_listing_closed));
        binding.myListingStatusBody.setText(active ? R.string.my_listing_active_body
                : expired ? R.string.my_listing_expired : full ? R.string.my_listing_full_body : R.string.my_listing_closed_body);
        binding.myListingStatusIcon.setImageResource(active || expired ? R.drawable.ic_schedule : R.drawable.ic_info);
        binding.myListingRenew.setVisibility(full ? View.GONE : View.VISIBLE);
        if (rendered == listing && renderedEnabled == model.canAct()) { return; }
        if (rendered != listing) {
            PhotoPreview.bind(binding.myListingPhoto, binding.myListingPhotoIcon, listing.photoUrl, this::loadPhoto);
        }
        rendered = listing;
        renderedEnabled = model.canAct();
        binding.myListingRooms.removeAllViews();
        for (RoomAllocation room : listing.rooms) {
            View row = getLayoutInflater().inflate(R.layout.item_my_listing_room, binding.myListingRooms, false);
            int type = "master".equals(room.type) ? R.string.room_prices_master
                    : "medium".equals(room.type) ? R.string.room_prices_medium : R.string.room_prices_small;
            ((TextView) row.findViewById(R.id.my_listing_room_name)).setText(type);
            ((TextView) row.findViewById(R.id.my_listing_room_price)).setText(getString(R.string.my_listing_price,
                    RoomPricesViewModel.display(BigInteger.valueOf(room.priceSen))));
            BadgeView badge = row.findViewById(R.id.my_listing_room_badge);
            badge.setStatus(room.occupied ? BadgeView.Status.NEUTRAL : BadgeView.Status.BRAND);
            badge.setIcon(room.occupied ? R.drawable.ic_person : R.drawable.ic_door_front);
            badge.setText(room.occupied ? R.string.room_prices_occupied : R.string.room_prices_vacant);
            GradientDrawable dot = new GradientDrawable();
            dot.setCornerRadius(getResources().getDisplayMetrics().density * 2);
            dot.setColor(ContextCompat.getColor(requireContext(), "master".equals(room.type) ? R.color.color_brand_primary
                    : "medium".equals(room.type) ? R.color.brand_300 : R.color.brand_100));
            row.findViewById(R.id.my_listing_room_dot).setBackground(dot);
            bindOccupancy(row, room, type);
            binding.myListingRooms.addView(row);
        }
        if (listing.rooms.isEmpty()) { textRow(binding.myListingRooms).setText(R.string.my_listing_no_rooms); }
        binding.myListingRequests.removeAllViews();
        int index = 0;
        for (MyListingRepository.Request request : listing.requests) {
            String title = getString(R.string.my_listing_request, ++index, getString(requestStatus(request.status)));
            ListRowView row = new ListRowView(requireContext());
            row.setTitle(title);
            row.setSubtitle(request.message);
            row.setIcon("pending".equals(request.status) ? R.drawable.ic_mail : R.drawable.ic_info);
            row.setShowChevron(true);
            row.setDividerVisible(index < listing.requests.size());
            row.setMinimumHeight(getResources().getDimensionPixelSize(R.dimen.touch_target_min));
            TypedValue ripple = new TypedValue();
            requireContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);
            row.setForeground(ContextCompat.getDrawable(requireContext(), ripple.resourceId));
            row.setEnabled(model.canAct());
            row.setOnClickListener(view -> openRequest(request, title));
            binding.myListingRequests.addView(row);
        }
        if (listing.requests.isEmpty()) { textRow(binding.myListingRequests).setText(R.string.my_listing_no_requests); }
    }
    /** E5.3: a vacant Room opens the Mark occupied sheet; a named occupant shows whether they confirmed. */
    private void bindOccupancy(View row, RoomAllocation room, int type) {
        TextView note = row.findViewById(R.id.my_listing_room_note);
        note.setVisibility(room.occupied && room.occupiedByUid != null && !room.occupiedByUid.equals(hostUid)
                ? View.VISIBLE : View.GONE);
        note.setText(room.movedIn ? R.string.my_listing_moved_in : R.string.my_listing_waiting);
        row.findViewById(R.id.my_listing_room_more).setVisibility(room.occupied ? View.INVISIBLE : View.VISIBLE);
        if (room.occupied) { return; }
        TypedValue ripple = new TypedValue();
        requireContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);
        row.setForeground(ContextCompat.getDrawable(requireContext(), ripple.resourceId));
        row.setEnabled(model.canMark(room.id));
        row.setOnClickListener(view -> {
            if (model.canMark(room.id) && getChildFragmentManager().findFragmentByTag(MarkOccupiedSheet.TAG) == null) {
                model.loadOccupants();
                MarkOccupiedSheet.of(room.id, type).show(getChildFragmentManager(), MarkOccupiedSheet.TAG);
            }
        });
        androidx.core.view.ViewCompat.replaceAccessibilityAction(row,
                androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK,
                getString(R.string.my_listing_mark_occupied), null);
    }
    private TextView textRow(ViewGroup parent) {
        TextView row = new TextView(requireContext());
        TextViewCompat.setTextAppearance(row, R.style.TextAppearance_Jiran_Meta);
        int pad = getResources().getDimensionPixelSize(R.dimen.spacing_12);
        row.setPadding(0, pad, 0, pad);
        parent.addView(row);
        return row;
    }
    private static int requestStatus(String status) {
        switch (status) {
            case "accepted": return R.string.my_listing_accepted;
            case "rejected": return R.string.my_listing_rejected;
            case "cancelled": return R.string.my_listing_cancelled;
            default: return R.string.my_listing_pending;
        }
    }
    private void openRequest(MyListingRepository.Request request, String title) {
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(requireContext()).setTitle(title)
                .setMessage(getString(R.string.my_listing_request_body, getString(requestStatus(request.status)), request.message))
                .setNeutralButton(R.string.my_listing_dismiss, null);
        if ("pending".equals(request.status)) {
            if (model.canAccept()) {
                dialog.setPositiveButton(R.string.my_listing_accept,
                        (target, which) -> model.decide(request.requesterUid, "accepted"));
            } else {
                dialog.setMessage(getString(R.string.my_listing_request_body, getString(requestStatus(request.status)),
                        request.message) + "\n\n" + getString(R.string.my_listing_accept_inactive));
            }
            dialog.setNegativeButton(R.string.my_listing_reject, (target, which) -> model.decide(request.requesterUid, "rejected"));
        }
        requestDialog = dialog.show();
    }
    private void checkHost() {
        if (allowsSampleData() || model == null) { return; }
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || !VerifiedHostPolicy.permits(hostUid, user.getUid(), user.getEmail(), user.isEmailVerified())) {
            model.endSession();
        }
    }
    @Override public void onStart() {
        super.onStart();
        if (!allowsSampleData()) {
            FirebaseAuth.getInstance().addIdTokenListener(hostListener);
            checkHost();
        }
        if (model.state() == MyListingViewModel.State.READY) { model.reload(); }
        handler.post(ticker);
    }
    @Override public void onStop() {
        handler.removeCallbacks(ticker);
        if (!allowsSampleData()) { FirebaseAuth.getInstance().removeIdTokenListener(hostListener); }
        if (requestDialog != null) { requestDialog.dismiss(); }
        super.onStop();
    }
    @Override public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("hostUid", hostUid);
    }
    @Override public void onDestroyView() {
        binding = null;
        rendered = null;
        super.onDestroyView();
    }
}
