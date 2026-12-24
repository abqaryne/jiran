package com.jiran.app.ui.rooms;

import android.content.Context;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.jiran.app.R;
import com.jiran.app.domain.rooms.VacantRoomCard;
import com.jiran.app.ui.common.RoomCardView;

import com.jiran.app.ui.profile.ProfileText;
import java.util.Objects;

/**
 * E3.1: Shared adapter for 2-column Room card grids on both Rooms and Saved rooms screens.
 */
public final class RoomCardAdapter extends ListAdapter<VacantRoomCard, RoomCardAdapter.ViewHolder> {

    public interface OnCardActionListener {
        void onRoomSelected(VacantRoomCard card);

        void onSaveToggled(VacantRoomCard card);
    }

    private final OnCardActionListener listener;

    public RoomCardAdapter(OnCardActionListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        RoomCardView cardView = new RoomCardView(parent.getContext());
        cardView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return new ViewHolder(cardView);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        VacantRoomCard item = getItem(position);
        Context context = holder.cardView.getContext();
        holder.cardView.setSampleData(item.isSample);
        holder.cardView.setRoomType(formatRoomType(context, item.roomType));
        holder.cardView.setPrice(context.getString(
                R.string.rooms_price_month, VacantRoomCard.formatRinggit(item.priceSen)));
        holder.cardView.setTitle(item.buildingName);

        long days = VacantRoomCard.daysSinceListed(item.listedAtMillis, System.currentTimeMillis());
        if (days == 0L) {
            holder.cardView.setMeta(context.getString(R.string.rooms_listed_today, item.areaName));
        } else {
            holder.cardView.setMeta(context.getString(R.string.rooms_listed_days_ago, item.areaName, days));
        }

        if (item.hasCommuteEstimate()) {
            holder.cardView.setCommute(context.getString(
                    R.string.rooms_commute_estimate,
                    item.commuteDurationMin,
                    VacantRoomCard.formatDistance(item.commuteDistanceMeters),
                    ProfileText.faculty(context, item.faculty)));
        } else if (item.faculty != null && !item.faculty.trim().isEmpty()) {
            holder.cardView.setCommute(context.getString(
                    R.string.rooms_commute_unavailable_faculty,
                    ProfileText.faculty(context, item.faculty)));
        } else {
            holder.cardView.setCommute(context.getString(R.string.rooms_commute_unavailable));
        }

        holder.cardView.setSaved(item.saved);
        holder.cardView.setOnSaveClickListener(v -> listener.onSaveToggled(item));
        holder.cardView.setOnClickListener(v -> listener.onRoomSelected(item));
    }

    private static String formatRoomType(Context context, String type) {
        if ("master".equals(type)) {
            return context.getString(R.string.rooms_type_master);
        }
        if ("medium".equals(type)) {
            return context.getString(R.string.rooms_type_medium);
        }
        if ("small".equals(type)) {
            return context.getString(R.string.rooms_type_small);
        }
        return type;
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final RoomCardView cardView;

        ViewHolder(RoomCardView cardView) {
            super(cardView);
            this.cardView = cardView;
        }
    }

    private static final DiffUtil.ItemCallback<VacantRoomCard> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<VacantRoomCard>() {
                @Override
                public boolean areItemsTheSame(@NonNull VacantRoomCard oldItem, @NonNull VacantRoomCard newItem) {
                    return Objects.equals(oldItem.roomId, newItem.roomId);
                }

                @Override
                public boolean areContentsTheSame(@NonNull VacantRoomCard oldItem, @NonNull VacantRoomCard newItem) {
                    return oldItem.priceSen == newItem.priceSen
                            && oldItem.saved == newItem.saved
                            && oldItem.isSample == newItem.isSample
                            && oldItem.listedAtMillis == newItem.listedAtMillis
                            && Objects.equals(oldItem.roomType, newItem.roomType)
                            && Objects.equals(oldItem.buildingName, newItem.buildingName)
                            && Objects.equals(oldItem.areaName, newItem.areaName)
                            && Objects.equals(oldItem.photoUrl, newItem.photoUrl)
                            && Objects.equals(oldItem.faculty, newItem.faculty)
                            && Objects.equals(oldItem.commuteDurationMin, newItem.commuteDurationMin)
                            && Objects.equals(oldItem.commuteDistanceMeters, newItem.commuteDistanceMeters);
                }
            };
}
