package com.jiran.app.ui.rooms;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.chip.Chip;
import com.jiran.app.R;
import com.jiran.app.data.FirestoreRoomDetailsRepository;
import com.jiran.app.data.RemotePhotoLoader;
import com.jiran.app.data.RoomCommuteGateway;
import com.jiran.app.data.RoomDetailsRepository;
import com.jiran.app.data.WorkerRoomCommuteGateway;
import com.jiran.app.databinding.FragmentRoomDetailsBinding;
import com.jiran.app.domain.rooms.RoomDetails;
import com.jiran.app.domain.rooms.VacantRoomCard;
import com.jiran.app.ui.common.InfoBannerView;
import com.jiran.app.ui.profile.ProfileText;
import com.jiran.app.ui.route.TransitRouteFragment;
import com.jiran.app.ui.common.JiranSnackbar;
import com.jiran.app.ui.common.ListRowView;
import com.jiran.app.ui.request.SendRequestSheet;
import java.util.function.Consumer;

/**
 * E4.1 Room details (FR2.2, Figma "Room details" 14:152). Public Listing fields only: the Building's street
 * address and the Host's initials; the exact Unit and the Host's name, photo and phone stay hidden until a
 * Connection. The request bar opens E4.3; E4.2 fills "Getting to [faculty]".
 */
public class RoomDetailsFragment extends Fragment {
    public static final String ARG_ROOM = "roomId";

    private FragmentRoomDetailsBinding binding;
    private RoomDetailsViewModel model;
    private RoomCommuteViewModel commute;
    private PhotoAdapter photos;

    public static Bundle args(String roomId) {
        Bundle args = new Bundle();
        args.putString(ARG_ROOM, roomId);
        return args;
    }

    protected RoomDetailsRepository createRepository() { return new FirestoreRoomDetailsRepository(); }

    protected RoomCommuteGateway createCommuteGateway() { return new WorkerRoomCommuteGateway(); }

    /** E4.4: the step-by-step public transport route; loads only when opened (NFR1). */
    protected void openRoute(RoomDetails details) {
        NavHostFragment.findNavController(this).navigate(R.id.transitRouteFragment,
                TransitRouteFragment.args(details.listingId, details.roomId,
                        ProfileText.faculty(requireContext(), details.faculty)));
    }

    protected void closeScreen() { NavHostFragment.findNavController(this).popBackStack(); }

    protected void openRoom(String roomId) {
        NavHostFragment.findNavController(this).navigate(R.id.roomDetailsFragment, args(roomId));
    }

    protected void openRequest(RoomDetails details) {
        SendRequestSheet sheet = new SendRequestSheet();
        sheet.setArguments(requestArgs(details));
        sheet.show(getChildFragmentManager(), "send-request");
    }

    protected void openReport() { new ReportListingSheet().show(getChildFragmentManager(), "report"); }

    protected void loadPhoto(String url, Consumer<Bitmap> done) { RemotePhotoLoader.INSTANCE.load(url, done); }

    protected long now() { return System.currentTimeMillis(); }

    /** Arguments for the E4.3 sheet: Room title, price and whether the Room is vacant. */
    protected Bundle requestArgs(RoomDetails details) {
        String title = RoomDetailsText.roomType(requireContext(), details.roomType) + " room · " + details.buildingName;
        // The sheet's text adds "RM" itself, so pass the amount only ("450").
        String amount = VacantRoomCard.formatRinggit(details.priceSen).replaceFirst("^RM ", "");
        return SendRequestSheet.args(details.listingId, details.hostUid, title, amount, details.vacant,
                details.photoUrls.isEmpty() ? null : details.photoUrls.get(0));
    }

    RoomDetailsViewModel model() { return model; }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        String roomId = requireArguments().getString(ARG_ROOM, "");
        RoomDetailsRepository repository = createRepository();
        model = new ViewModelProvider(this, new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new RoomDetailsViewModel(roomId, repository);
            }
        }).get(RoomDetailsViewModel.class);
        commute = new ViewModelProvider(this, new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new RoomCommuteViewModel(createCommuteGateway());
            }
        }).get(RoomCommuteViewModel.class);
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = FragmentRoomDetailsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        photos = new PhotoAdapter();
        binding.roomDetailsPhotos.setLayoutManager(
                new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.roomDetailsPhotos.setAdapter(photos);
        new PagerSnapHelper().attachToRecyclerView(binding.roomDetailsPhotos);
        binding.roomDetailsPhotos.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrollStateChanged(@NonNull RecyclerView list, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) { renderPhotoCount(); }
            }
        });
        binding.roomDetailsClose.setOnClickListener(button -> closeScreen());
        binding.roomDetailsSave.setOnClickListener(button -> model.toggleSave());
        View.OnClickListener share = button -> share();
        binding.roomDetailsShare.setOnClickListener(share);
        binding.roomDetailsShareAction.setOnClickListener(share);
        binding.roomDetailsReportAction.setOnClickListener(button -> {
            RoomDetails details = model.details();
            if (details != null && details.canReport() && !model.reported()) { openReport(); }
        });
        View.OnClickListener request = button -> {
            RoomDetails details = model.details();
            if (details != null && details.canRequest()) { openRequest(details); }
        };
        binding.roomDetailsRequest.setOnClickListener(request);
        binding.roomDetailsRequestSend.setOnClickListener(request);
        binding.roomDetailsRetry.setOnClickListener(button -> {
            if (model.state() == RoomDetailsViewModel.State.GONE) {
                closeScreen();
            } else {
                model.load();
            }
        });
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.roomDetailsTopBar.setPadding(bars.left + spacing(), bars.top + spacing(),
                    bars.right + spacing(), spacing());
            binding.roomDetailsScroll.setPadding(bars.left, 0, bars.right, bars.bottom);
            int margin = getResources().getDimensionPixelSize(R.dimen.screen_margin);
            binding.roomDetailsState.setPadding(bars.left + margin, bars.top + margin,
                    bars.right + margin, bars.bottom + margin);
            return insets;
        });
        // Over the photo the top bar is clear; once the content reaches it, it gets the surface colour so text
        // never runs under the status bar or the buttons.
        binding.roomDetailsScroll.setOnScrollChangeListener((View.OnScrollChangeListener)
                (scroll, x, y, oldX, oldY) -> renderTopBar(y));
        binding.roomDetailsCommuteRetry.setOnClickListener(button -> commute.retry());
        binding.roomDetailsCommuteRows.setOnTransit(() -> openRoute(model.details()));
        commute.changes().observe(getViewLifecycleOwner(), ignored -> renderCommute());
        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
        ViewCompat.requestApplyInsets(view);
    }

    private void renderTopBar(int scrollY) {
        if (binding == null) { return; }
        int photo = getResources().getDimensionPixelSize(R.dimen.room_details_photo_height);
        boolean covered = scrollY > photo - binding.roomDetailsTopBar.getHeight();
        binding.roomDetailsTopBar.setBackgroundColor(covered
                ? ContextCompat.getColor(requireContext(), R.color.color_bg_surface) : android.graphics.Color.TRANSPARENT);
        binding.roomDetailsTopBar.setElevation(covered
                ? getResources().getDimension(R.dimen.elevation_raised) : 0f);
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private int spacing() { return getResources().getDimensionPixelSize(R.dimen.spacing_8); }

    private void render() {
        if (binding == null) { return; }
        showNotice(model.takeNotice());
        RoomDetailsViewModel.State state = model.state();
        boolean ready = state == RoomDetailsViewModel.State.READY && model.details() != null;
        binding.roomDetailsScroll.setVisibility(ready ? View.VISIBLE : View.GONE);
        binding.roomDetailsState.setVisibility(ready ? View.GONE : View.VISIBLE);
        binding.roomDetailsSave.setVisibility(ready ? View.VISIBLE : View.GONE);
        binding.roomDetailsShare.setVisibility(ready ? View.VISIBLE : View.GONE);
        if (!ready) {
            renderState(state);
            return;
        }
        RoomDetails details = model.details();
        photos.submit(details.photoUrls);
        binding.roomDetailsPhotoPlaceholder.setContentDescription(details.photoUrls.isEmpty()
                ? getString(R.string.room_details_no_photo) : null);
        renderPhotoCount();

        binding.roomDetailsSave.setIconResource(details.saved ? R.drawable.ic_bookmark_filled : R.drawable.ic_bookmark);
        binding.roomDetailsSave.setContentDescription(getString(details.saved
                ? R.string.room_details_unsave : R.string.room_details_save));
        binding.roomDetailsSave.setEnabled(!model.saving());

        binding.roomDetailsType.setText(RoomDetailsText.typeBadge(requireContext(), details));
        binding.roomDetailsSample.setVisibility(details.isSample ? View.VISIBLE : View.GONE);
        binding.roomDetailsBuilding.setText(details.buildingName);
        binding.roomDetailsPrice.setText(RoomDetailsText.price(requireContext(), details.priceSen));

        String initials = details.hostInitials.isEmpty() ? getString(R.string.room_details_host_label)
                : details.hostInitials;
        binding.roomDetailsHostAvatar.setInitial(initials);
        binding.roomDetailsHostInitials.setText(initials);
        binding.roomDetailsHostMeta.setText(RoomDetailsText.hostMeta(requireContext(), details, now()));
        binding.roomDetailsHost.setContentDescription(getString(R.string.room_details_host_a11y, initials)
                + ". " + binding.roomDetailsHostMeta.getText());

        binding.roomDetailsAddress.setText(details.buildingAddress.isEmpty()
                ? getString(R.string.room_details_address_none) : details.buildingAddress);
        binding.roomDetailsTerms.setText(RoomDetailsText.terms(requireContext(), details));
        renderAmenities(details);
        renderRequest(details);

        binding.roomDetailsReportAction.setVisibility(details.canReport() ? View.VISIBLE : View.GONE);
        binding.roomDetailsReportLabel.setText(model.reported() ? R.string.room_details_action_reported
                : R.string.room_details_action_report);
        binding.roomDetailsReportAction.setEnabled(!model.reported());
        binding.roomDetailsReportAction.setAlpha(model.reported() ? 0.5f : 1f);

        binding.roomDetailsCommuteTitle.setText(details.faculty.isEmpty()
                ? getString(R.string.room_details_commute_title_none)
                : getString(R.string.room_details_commute_title,
                        ProfileText.faculty(requireContext(), details.faculty)));
        if (!details.faculty.isEmpty()) { commute.start(details.listingId, details.roomId); }
        renderCommute();

        renderUnit(details);
    }

    private void renderCommute() {
        if (binding == null || model.details() == null) { return; }
        RoomCommuteViewModel.State state = commute.state();
        boolean ready = state == RoomCommuteViewModel.State.READY;
        boolean failed = state == RoomCommuteViewModel.State.ERROR;
        binding.roomDetailsCommuteRows.setVisibility(ready ? View.VISIBLE : View.GONE);
        binding.roomDetailsCommute.setVisibility(ready ? View.GONE : View.VISIBLE);
        binding.roomDetailsCommuteRetry.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (ready) {
            binding.roomDetailsCommuteRows.show(commute.summary());
            return;
        }
        binding.roomDetailsCommute.setKind(failed ? InfoBannerView.Kind.WARNING : InfoBannerView.Kind.INFO);
        binding.roomDetailsCommute.setText(getString(model.details().faculty.isEmpty()
                ? R.string.room_details_commute_no_faculty
                : failed ? R.string.commute_card_error
                : state == RoomCommuteViewModel.State.LOADING ? R.string.commute_card_loading
                : R.string.room_details_commute_unavailable));
    }

    private void renderState(RoomDetailsViewModel.State state) {
        boolean loading = state == RoomDetailsViewModel.State.LOADING;
        binding.roomDetailsProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.roomDetailsMessage.setVisibility(loading ? View.GONE : View.VISIBLE);
        binding.roomDetailsRetry.setVisibility(loading || state == RoomDetailsViewModel.State.AUTH
                ? View.GONE : View.VISIBLE);
        if (loading) { return; }
        if (state == RoomDetailsViewModel.State.GONE) {
            binding.roomDetailsMessage.setKind(InfoBannerView.Kind.WARNING);
            binding.roomDetailsMessage.setText(getString(R.string.room_details_gone));
            binding.roomDetailsRetry.setText(R.string.room_details_back);
        } else if (state == RoomDetailsViewModel.State.AUTH) {
            binding.roomDetailsMessage.setKind(InfoBannerView.Kind.WARNING);
            binding.roomDetailsMessage.setText(getString(R.string.room_details_auth));
        } else {
            binding.roomDetailsMessage.setKind(InfoBannerView.Kind.DANGER);
            binding.roomDetailsMessage.setText(getString(R.string.room_details_error));
            binding.roomDetailsRetry.setText(R.string.room_details_retry);
        }
    }

    private void renderAmenities(RoomDetails details) {
        binding.roomDetailsAmenities.removeAllViews();
        for (String name : RoomDetailsText.amenities(requireContext(), details.amenities)) {
            Chip chip = new Chip(requireContext());
            chip.setText(name);
            chip.setClickable(false);
            chip.setCheckable(false);
            chip.setChipBackgroundColorResource(R.color.color_bg_surface);
            chip.setChipStrokeColorResource(R.color.color_border_strong);
            chip.setChipStrokeWidth(getResources().getDimension(R.dimen.stroke_thin));
            chip.setTextAppearance(R.style.TextAppearance_Jiran_LabelSmall);
            binding.roomDetailsAmenities.addView(chip);
        }
        binding.roomDetailsAmenities.setVisibility(details.amenities.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void renderRequest(RoomDetails details) {
        boolean can = details.canRequest();
        binding.roomDetailsRequest.setVisibility(can ? View.VISIBLE : View.GONE);
        binding.roomDetailsRequestBlocked.setVisibility(can ? View.GONE : View.VISIBLE);
        if (can) { return; }
        int text = details.viewerIsHost ? R.string.room_details_own_listing
                : !details.listingActive() ? R.string.room_details_closed : R.string.room_details_occupied;
        binding.roomDetailsRequestBlocked.setKind(details.viewerIsHost ? InfoBannerView.Kind.INFO
                : InfoBannerView.Kind.WARNING);
        binding.roomDetailsRequestBlocked.setText(getString(text));
    }

    private void renderUnit(RoomDetails details) {
        binding.roomDetailsUnitRows.removeAllViews();
        java.util.List<RoomDetails.UnitRow> rows = details.unitRows();
        for (int i = 0; i < rows.size(); i++) {
            RoomDetails.UnitRow row = rows.get(i);
            ListRowView view = new ListRowView(requireContext());
            String type = getString(R.string.room_details_unit_type,
                    RoomDetailsText.roomType(requireContext(), row.room.type));
            String status = RoomDetailsText.unitStatus(requireContext(), row);
            String price = VacantRoomCard.formatRinggit(row.room.priceSen);
            view.setIcon(row.room.vacant ? R.drawable.ic_bed : R.drawable.ic_bed_filled);
            view.setTitle(type);
            if (row.current) {
                // Figma marks the viewed row with brand-coloured status text.
                android.text.SpannableString marked = new android.text.SpannableString(status);
                marked.setSpan(new android.text.style.ForegroundColorSpan(ContextCompat.getColor(requireContext(),
                        R.color.color_brand_primary)), 0, status.length(),
                        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                view.setSubtitle(marked);
            } else {
                view.setSubtitle(status);
            }
            view.setTrailing(price);
            view.setShowChevron(row.opensDetails);
            view.setDividerVisible(i < rows.size() - 1);
            view.setContentDescription(type + ", " + status + ", " + price);
            if (row.current) {
                view.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.color_brand_tint));
                int inset = getResources().getDimensionPixelSize(R.dimen.spacing_8);
                view.setPaddingRelative(inset, view.getPaddingTop(), inset, view.getPaddingBottom());
            }
            if (row.opensDetails) {
                view.setOnClickListener(button -> openRoom(row.room.roomId));
            } else {
                view.setClickable(false);
            }
            binding.roomDetailsUnitRows.addView(view);
        }
        binding.roomDetailsUnitTotal.setText(getString(R.string.room_details_unit_total,
                VacantRoomCard.formatRinggit(details.totalRentSen)));
    }

    private void renderPhotoCount() {
        if (binding == null) { return; }
        int count = photos.getItemCount();
        binding.roomDetailsPhotoCount.setVisibility(count > 1 ? View.VISIBLE : View.GONE);
        if (count <= 1) { return; }
        RecyclerView.LayoutManager layout = binding.roomDetailsPhotos.getLayoutManager();
        int position = layout instanceof LinearLayoutManager
                ? Math.max(0, ((LinearLayoutManager) layout).findFirstCompletelyVisibleItemPosition()) : 0;
        binding.roomDetailsPhotoCount.setText(getString(R.string.room_details_photo, position + 1, count));
    }

    private void showNotice(RoomDetailsViewModel.Notice notice) {
        int text;
        switch (notice) {
            case SAVED:
                text = R.string.room_details_saved;
                break;
            case UNSAVED:
                text = R.string.room_details_unsaved;
                break;
            case SAVE_FAILED:
                text = R.string.room_details_save_failed;
                break;
            case REPORT_SENT:
                text = R.string.report_sent;
                break;
            case REPORT_ALREADY:
                text = R.string.report_already;
                break;
            case REPORT_FAILED:
                text = R.string.report_failed;
                break;
            default:
                return;
        }
        JiranSnackbar.make(binding.getRoot(), getString(text)).show();
    }

    private void share() {
        RoomDetails details = model.details();
        if (details == null) { return; }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, RoomDetailsText.shareText(requireContext(), details));
        startActivity(Intent.createChooser(send, getString(R.string.room_details_share_chooser)));
    }

    /** One page per Listing photo; a photo that cannot load leaves the grey placeholder. */
    private final class PhotoAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private final java.util.List<String> urls = new java.util.ArrayList<>();

        void submit(java.util.List<String> values) {
            if (urls.equals(values)) { return; }
            urls.clear();
            urls.addAll(values);
            notifyDataSetChanged();
        }

        @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_room_photo, parent, false);
            return new RecyclerView.ViewHolder(view) { };
        }

        @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            ImageView image = (ImageView) holder.itemView;
            String url = urls.get(position);
            image.setTag(url);
            image.setImageDrawable(null);
            image.setContentDescription(getString(R.string.room_details_photo, position + 1, urls.size()));
            loadPhoto(url, bitmap -> {
                if (url.equals(image.getTag()) && bitmap != null) { image.setImageBitmap(bitmap); }
            });
        }

        @Override public int getItemCount() { return urls.size(); }
    }
}
