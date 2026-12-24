package com.jiran.app.ui.home;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.Household;
import com.jiran.app.data.MatchProfileRepository;
import com.jiran.app.data.NotificationsRepository;
import com.jiran.app.data.ProfileRepository;
import com.jiran.app.data.RoomsRepository;
import com.jiran.app.domain.match.MatchAnswers;
import com.jiran.app.domain.notification.AppNotification;
import com.jiran.app.domain.profile.OwnProfile;
import com.jiran.app.domain.rooms.VacantRoomCard;
import com.jiran.app.ui.unit.UnitDataSource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * E1.4 Home. Every part loads on its own: one that fails is left out and never blocks the others. Only the Rooms part
 * shows an error, because it always has a place on the screen.
 */
public final class HomeViewModel extends ViewModel {
    public enum Rooms { LOADING, READY, ERROR }

    /** UNKNOWN until the answer is here, so Home never offers "Find a room" to a student who has a home. */
    public enum Home { UNKNOWN, NONE, UNIT }

    static final int MAX_ROOMS = 6;
    private static final int LATEST = 20;

    private final ProfileRepository profiles;
    private final MatchProfileRepository answers;
    private final RoomsRepository rooms;
    private final UnitDataSource unit;
    private final NotificationsRepository notifications;
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private String firstName = "";
    private int answered = MatchAnswers.QUESTIONS;
    private Rooms roomsState = Rooms.LOADING;
    private List<VacantRoomCard> cards = Collections.emptyList();
    private Home home = Home.UNKNOWN;
    private String unitName = "";
    private boolean unread;
    private boolean signedOut;

    public HomeViewModel(ProfileRepository profiles, MatchProfileRepository answers, RoomsRepository rooms,
            UnitDataSource unit, NotificationsRepository notifications) {
        this.profiles = profiles;
        this.answers = answers;
        this.rooms = rooms;
        this.unit = unit;
        this.notifications = notifications;
    }

    public LiveData<Integer> changes() { return changes; }

    /** "" until it is known. */
    public String firstName() { return firstName; }

    /** Answered housemate questions; all of them while this is not known, so the card does not flash. */
    public int answered() { return answered; }

    public boolean needsQuestions() { return answered < MatchAnswers.QUESTIONS; }

    public Rooms roomsState() { return roomsState; }

    public List<VacantRoomCard> rooms() { return cards; }

    public Home home() { return home; }

    /** "" when the Household has no name. */
    public String unitName() { return unitName; }

    public boolean unread() { return unread; }

    public boolean signedOut() { return signedOut; }

    public void load() {
        loadProfile();
        loadAnswers();
        loadRooms();
        loadUnit();
        loadNotifications();
    }

    private void loadProfile() {
        profiles.loadOwn(new ProfileRepository.OwnCallback() {
            @Override public void onLoaded(OwnProfile profile) {
                firstName = profile.firstName();
                changed();
            }

            @Override public void onError(ProfileRepository.Problem problem) { failed(problem.name()); }
        });
    }

    private void loadAnswers() {
        answers.load(new MatchProfileRepository.Callback<MatchProfileRepository.Loaded>() {
            @Override public void success(MatchProfileRepository.Loaded value) {
                answered = value.exists && value.answers != null ? value.answers.answeredCount() : 0;
                changed();
            }

            @Override public void failure(MatchProfileRepository.Problem problem) { failed(problem.name()); }
        });
    }

    public void loadRooms() {
        if (cards.isEmpty()) { roomsState = Rooms.LOADING; }
        changed();
        rooms.loadVacantRooms(new RoomsRepository.Callback<RoomsRepository.Loaded>() {
            @Override public void success(RoomsRepository.Loaded value) {
                List<VacantRoomCard> newest = VacantRoomCard.sortNewestFirst(value.rooms);
                cards = new ArrayList<>(newest.subList(0, Math.min(MAX_ROOMS, newest.size())));
                roomsState = Rooms.READY;
                changed();
            }

            @Override public void failure(RoomsRepository.Problem problem) {
                if (problem == RoomsRepository.Problem.AUTH) { signedOut = true; }
                roomsState = Rooms.ERROR;
                changed();
            }
        });
    }

    private void loadUnit() {
        unit.loadMembership(new UnitDataSource.Callback<String>() {
            @Override public void onSuccess(String householdId) {
                if (householdId == null || householdId.trim().isEmpty()) {
                    home = Home.NONE;
                    changed();
                    return;
                }
                home = Home.UNIT;
                changed();
                loadUnitName(householdId);
            }

            @Override public void onError(Exception error) { changed(); }
        });
    }

    private void loadUnitName(String householdId) {
        unit.loadHousehold(householdId, new UnitDataSource.Callback<Household>() {
            @Override public void onSuccess(Household household) {
                unitName = household == null || household.name == null ? "" : household.name.trim();
                changed();
            }

            @Override public void onError(Exception error) { changed(); }
        });
    }

    private void loadNotifications() {
        notifications.listLatest(LATEST, new NotificationsRepository.Callback<List<AppNotification>>() {
            @Override public void success(List<AppNotification> value) {
                unread = false;
                for (AppNotification item : value) { unread |= !item.read; }
                changed();
            }

            @Override public void failure(NotificationsRepository.Problem problem) { failed(problem.name()); }
        });
    }

    /** The bookmark changes at once and goes back when it could not be saved. */
    public void toggleSave(VacantRoomCard card) {
        boolean next = !card.saved;
        replace(card.withSaved(next));
        RoomsRepository.Callback<Void> callback = new RoomsRepository.Callback<Void>() {
            @Override public void success(Void ignored) { }

            @Override public void failure(RoomsRepository.Problem problem) { replace(card); }
        };
        if (next) {
            rooms.saveRoom(card.roomId, card.listingId, callback);
        } else {
            rooms.unsaveRoom(card.roomId, callback);
        }
    }

    private void replace(VacantRoomCard next) {
        List<VacantRoomCard> changed = new ArrayList<>(cards);
        changed.replaceAll(old -> old.roomId.equals(next.roomId) ? next : old);
        cards = changed;
        changed();
    }

    /** All repositories name a missing session SIGN_IN_REQUIRED; any other problem only leaves that part out. */
    private void failed(String problem) {
        if ("SIGN_IN_REQUIRED".equals(problem)) { signedOut = true; }
        changed();
    }

    private void changed() { changes.setValue(changes.getValue() + 1); }
}
