package com.jiran.app.ui.request;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.chip.Chip;
import com.jiran.app.R;
import com.jiran.app.data.FirestoreSendRequestRepository;
import com.jiran.app.data.RemotePhotoLoader;
import com.jiran.app.data.SendRequestRepository;
import com.jiran.app.databinding.SheetSendRequestBinding;
import com.jiran.app.ui.auth.LauncherActivity;
import com.jiran.app.ui.common.BadgeView;
import com.jiran.app.ui.common.InfoBannerView;
import com.jiran.app.ui.common.PhotoPreview;
import java.util.function.Consumer;

/** E4.3 Send request sheet, opened from a Room (E4.1). Arguments: listing, Host, Room title, price, vacancy, optional photo. */
public class SendRequestSheet extends BottomSheetDialogFragment {
    public static final String ARG_LISTING = "listingId";
    public static final String ARG_HOST = "hostUid";
    public static final String ARG_TITLE = "roomTitle";
    public static final String ARG_PRICE = "priceText";
    public static final String ARG_VACANT = "hasVacantRoom";

    private static final String ARG_PHOTO = "photoUrl";

    private SheetSendRequestBinding binding;
    private SendRequestViewModel model;
    private boolean rendering;

    public static Bundle args(String listingId, String hostUid, String roomTitle, String priceText, boolean vacant,
            @Nullable String photoUrl) {
        Bundle args = new Bundle();
        args.putString(ARG_LISTING, listingId);
        args.putString(ARG_HOST, hostUid);
        args.putString(ARG_TITLE, roomTitle);
        args.putString(ARG_PRICE, priceText);
        args.putBoolean(ARG_VACANT, vacant);
        args.putString(ARG_PHOTO, photoUrl);
        return args;
    }

    protected void loadPhoto(String url, Consumer<Bitmap> done) {
        RemotePhotoLoader.INSTANCE.loadForCard(url, done);
    }

    protected SendRequestRepository createRepository() { return new FirestoreSendRequestRepository(); }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        Bundle args = requireArguments();
        model = new ViewModelProvider(this, new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new SendRequestViewModel(createRepository(), args.getString(ARG_LISTING, ""),
                        args.getString(ARG_HOST, ""), args.getBoolean(ARG_VACANT, true));
            }
        }).get(SendRequestViewModel.class);
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = SheetSendRequestBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        Bundle args = requireArguments();
        PhotoPreview.bind(binding.sendRequestPhoto, binding.sendRequestPhotoIcon, args.getString(ARG_PHOTO),
                this::loadPhoto);
        binding.sendRequestRoom.setText(args.getString(ARG_TITLE, ""));
        String price = args.getString(ARG_PRICE, "");
        binding.sendRequestRoomMeta.setText(price.isEmpty() ? "" : getString(R.string.send_request_room_meta, price));
        binding.sendRequestClose.setOnClickListener(button -> dismiss());
        for (int text : new int[]{R.string.send_request_quick_available, R.string.send_request_quick_viewing,
            R.string.send_request_quick_deposit}) {
            Chip chip = new Chip(requireContext());
            chip.setText(text);
            chip.setChipBackgroundColorResource(R.color.color_bg_surface);
            chip.setChipStrokeColorResource(R.color.color_text_primary);
            chip.setChipStrokeWidth(getResources().getDimension(R.dimen.stroke_thin) * 1.5f);
            chip.setTextAppearance(R.style.TextAppearance_Jiran_LabelSmall);
            chip.setEnsureMinTouchTargetSize(true);
            chip.setOnClickListener(c -> model.quickReply(getString(text)));
            binding.sendRequestQuick.addView(chip);
        }
        binding.sendRequestMessage.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) {
                if (!rendering) { model.message(s.toString()); }
            }
        });
        binding.sendRequestSend.setOnClickListener(button -> {
            if (model.state() == SendRequestViewModel.State.PENDING) {
                model.cancel();
            } else {
                model.send();
            }
        });
        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
    }

    private void render() {
        if (binding == null) { return; }
        SendRequestViewModel.State state = model.state();
        if (state == SendRequestViewModel.State.AUTH) {
            startActivity(new Intent(requireContext(), LauncherActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            dismissAllowingStateLoss();
            return;
        }
        rendering = true;
        boolean compose = state == SendRequestViewModel.State.COMPOSE || state == SendRequestViewModel.State.SENDING;
        binding.sendRequestCompose.setVisibility(compose ? View.VISIBLE : View.GONE);
        if (!binding.sendRequestMessage.getText().toString().equals(model.message())) {
            binding.sendRequestMessage.setText(model.message());
            binding.sendRequestMessage.setSelection(binding.sendRequestMessage.length());
        }
        binding.sendRequestMessage.setEnabled(state == SendRequestViewModel.State.COMPOSE);
        for (int i = 0; i < binding.sendRequestQuick.getChildCount(); i++) {
            binding.sendRequestQuick.getChildAt(i).setEnabled(state == SendRequestViewModel.State.COMPOSE);
        }
        boolean existing = state == SendRequestViewModel.State.PENDING || state == SendRequestViewModel.State.CANCELLING
                || state == SendRequestViewModel.State.CLOSED_REQUEST;
        binding.sendRequestBadge.setVisibility(existing ? View.VISIBLE : View.GONE);
        if (existing) { badge(model.storedStatus()); }
        int note;
        InfoBannerView.Kind kind = InfoBannerView.Kind.INFO;
        switch (state) {
            case LOADING: note = R.string.send_request_loading;
                break;
            case LOAD_ERROR: note = R.string.send_request_load_error;
                kind = InfoBannerView.Kind.WARNING;
                break;
            case PENDING: case CANCELLING: note = R.string.send_request_pending;
                break;
            case CLOSED_REQUEST: note = R.string.send_request_closed;
                break;
            case NO_ROOMS: note = R.string.send_request_no_rooms_note;
                kind = InfoBannerView.Kind.WARNING;
                break;
            default: note = R.string.send_request_private;
                break;
        }
        binding.sendRequestNote.setKind(kind);
        binding.sendRequestNote.setText(getString(note));
        binding.sendRequestSend.setVisibility(state == SendRequestViewModel.State.CLOSED_REQUEST
                || state == SendRequestViewModel.State.LOAD_ERROR ? View.GONE : View.VISIBLE);
        int label = state == SendRequestViewModel.State.NO_ROOMS ? R.string.send_request_no_rooms
                : state == SendRequestViewModel.State.SENDING ? R.string.send_request_sending
                : state == SendRequestViewModel.State.PENDING ? R.string.send_request_cancel
                : state == SendRequestViewModel.State.CANCELLING ? R.string.send_request_cancelling
                : R.string.send_request_send;
        binding.sendRequestSend.setText(label);
        binding.sendRequestSend.setEnabled(model.canSend() || state == SendRequestViewModel.State.PENDING);
        rendering = false;
        int toast = notice(model.takeNotice());
        if (toast != 0) { Toast.makeText(requireContext(), toast, Toast.LENGTH_SHORT).show(); }
    }

    private void badge(String status) {
        BadgeView badge = binding.sendRequestBadge;
        if ("accepted".equals(status)) {
            badge.setStatus(BadgeView.Status.SUCCESS);
            badge.setIcon(R.drawable.ic_check);
            badge.setText(R.string.request_status_accepted);
        } else if ("rejected".equals(status)) {
            badge.setStatus(BadgeView.Status.DANGER);
            badge.setIcon(R.drawable.ic_close);
            badge.setText(R.string.request_status_declined);
        } else if ("cancelled".equals(status)) {
            badge.setStatus(BadgeView.Status.NEUTRAL);
            badge.setIcon(R.drawable.ic_info);
            badge.setText(R.string.request_status_cancelled);
        } else {
            badge.setStatus(BadgeView.Status.NEUTRAL);
            badge.setIcon(R.drawable.ic_schedule);
            badge.setText(R.string.request_status_pending);
        }
    }

    private static int notice(SendRequestViewModel.Notice notice) {
        switch (notice) {
            case SENT: return R.string.send_request_sent;
            case CANCELLED: return R.string.send_request_cancelled;
            case FAILED: return R.string.send_request_failed;
            case NOT_ACCEPTING: return R.string.send_request_not_accepting;
            default: return 0;
        }
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
