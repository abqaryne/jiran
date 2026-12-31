package com.jiran.app.ui.home;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.jiran.app.R;
import com.jiran.app.data.FirestoreMatchProfileRepository;
import com.jiran.app.data.FirestoreNotificationsRepository;
import com.jiran.app.data.FirestoreProfileRepository;
import com.jiran.app.data.FirestoreRoomsRepository;
import com.jiran.app.data.MatchProfileRepository;
import com.jiran.app.data.NotificationsRepository;
import com.jiran.app.data.ProfileRepository;
import com.jiran.app.data.RemotePhotoLoader;
import com.jiran.app.data.RoomsRepository;
import com.jiran.app.databinding.FragmentHomeBinding;
import com.jiran.app.domain.rooms.VacantRoomCard;
import com.jiran.app.ui.auth.LauncherActivity;
import com.jiran.app.ui.common.InfoBannerView;
import com.jiran.app.ui.rooms.RoomCardAdapter;
import com.jiran.app.ui.rooms.RoomDetailsFragment;
import com.jiran.app.ui.unit.FirestoreUnitDataSource;
import com.jiran.app.ui.unit.UnitDataSource;
import java.util.function.Consumer;

/** E1.4 Home tab (Figma "Home" 13:63): the next step for this student and the newest Rooms. No commute card. */
public class HomeFragment extends Fragment {
    /** Account and profile are done before Home opens (E1.3); the housemate questions are the third step. */
    private static final int START_STEP = 2;
    private static final int START_STEPS = 3;
    private FragmentHomeBinding binding;
    private HomeViewModel model;
    private RoomCardAdapter adapter;
    private boolean leaving;

    protected ProfileRepository createProfileRepository() { return new FirestoreProfileRepository(); }

    protected MatchProfileRepository createAnswersRepository() { return new FirestoreMatchProfileRepository(); }

    protected RoomsRepository createRoomsRepository() { return new FirestoreRoomsRepository(); }

    protected void loadPhoto(String url, Consumer<Bitmap> done) {
        RemotePhotoLoader.INSTANCE.loadForCard(url, done);
    }

    protected UnitDataSource createUnitDataSource() { return new FirestoreUnitDataSource(); }

    protected NotificationsRepository createNotificationsRepository() { return new FirestoreNotificationsRepository(); }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        model = new ViewModelProvider(this, new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new HomeViewModel(createProfileRepository(), createAnswersRepository(),
                        createRoomsRepository(), createUnitDataSource(), createNotificationsRepository());
            }
        }).get(HomeViewModel.class);
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, insets) -> {
            target.setPadding(0, insets.getInsets(WindowInsetsCompat.Type.systemBars()).top, 0, 0);
            return insets;
        });
        ViewCompat.requestApplyInsets(view);
        binding.homeMessages.setOnClickListener(button -> open(R.id.messagesFragment, null));
        binding.homeNotifications.setOnClickListener(button -> open(R.id.notificationsFragment, null));
        binding.homeProfile.setOnClickListener(button -> open(R.id.profileFragment, null));
        binding.homeStartAction.setOnClickListener(button -> open(R.id.matchQuestionsFragment, null));
        binding.homeUnitRow.setOnClickListener(row -> open(R.id.unitFragment, null));
        binding.homeFindRoom.setOnClickListener(card -> open(R.id.roomsFragment, null));
        binding.homeFindHousemates.setOnClickListener(card -> open(R.id.matchFragment, null));
        binding.homeJoin.setOnClickListener(link -> open(R.id.unitFragment, null));
        binding.homeRoomsHeader.setOnActionClickListener(link -> open(R.id.roomsFragment, null));
        binding.homeRoomsRetry.setOnClickListener(button -> model.loadRooms());
        adapter = new RoomCardAdapter(this::loadPhoto, new RoomCardAdapter.OnCardActionListener() {
            @Override public void onRoomSelected(VacantRoomCard card) {
                open(R.id.roomDetailsFragment, RoomDetailsFragment.args(card.roomId));
            }

            @Override public void onSaveToggled(VacantRoomCard card) { model.toggleSave(card); }
        });
        int width = getResources().getDimensionPixelSize(R.dimen.home_room_card_width);
        binding.homeRoomsList.setLayoutManager(
                new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false) {
                    @Override public boolean checkLayoutParams(RecyclerView.LayoutParams params) {
                        params.width = width;
                        return true;
                    }
                });
        binding.homeRoomsList.setAdapter(adapter);
        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
    }

    @Override public void onStart() {
        super.onStart();
        // Every visit: another screen may have answered questions, read notifications or joined a Household.
        model.load();
    }

    private void open(int destination, @Nullable Bundle args) {
        NavHostFragment.findNavController(this).navigate(destination, args);
    }

    private void render() {
        if (binding == null || leaving) { return; }
        if (model.signedOut()) {
            leaving = true;
            startActivity(new Intent(requireContext(), LauncherActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            return;
        }
        String name = model.firstName();
        binding.homeHello.setText(name.isEmpty() ? getString(R.string.home_title) : getString(R.string.home_hello, name));
        binding.homeAvatar.setInitial(name);
        binding.homeNotificationsDot.setVisibility(model.unread() ? View.VISIBLE : View.GONE);
        binding.homeNotifications.setContentDescription(getString(model.unread() ? R.string.home_notifications_new
                : R.string.notifications_title));
        binding.homeStart.setVisibility(model.needsQuestions() ? View.VISIBLE : View.GONE);
        binding.homeStartProgress.setProgress(START_STEP, START_STEPS);
        binding.homeStartAction.setText(model.answered() == 0 ? R.string.home_start_action
                : R.string.home_continue_action);
        binding.homeFind.setVisibility(model.home() == HomeViewModel.Home.NONE ? View.VISIBLE : View.GONE);
        binding.homeUnit.setVisibility(model.home() == HomeViewModel.Home.UNIT ? View.VISIBLE : View.GONE);
        binding.homeUnitRow.setTitle(model.unitName().isEmpty() ? getString(R.string.unit_title) : model.unitName());
        renderRooms();
    }

    private void renderRooms() {
        HomeViewModel.Rooms state = model.roomsState();
        boolean failed = state == HomeViewModel.Rooms.ERROR && model.rooms().isEmpty();
        boolean empty = state == HomeViewModel.Rooms.READY && model.rooms().isEmpty();
        binding.homeRoomsProgress.setVisibility(state == HomeViewModel.Rooms.LOADING ? View.VISIBLE : View.GONE);
        binding.homeRoomsMessage.setVisibility(failed || empty ? View.VISIBLE : View.GONE);
        binding.homeRoomsMessage.setKind(failed ? InfoBannerView.Kind.DANGER : InfoBannerView.Kind.INFO);
        binding.homeRoomsMessage.setText(getString(failed ? R.string.home_rooms_error : R.string.home_rooms_empty));
        binding.homeRoomsRetry.setVisibility(failed ? View.VISIBLE : View.GONE);
        binding.homeRoomsList.setVisibility(model.rooms().isEmpty() ? View.GONE : View.VISIBLE);
        adapter.submitList(model.rooms());
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
