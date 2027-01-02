package com.jiran.app.ui.gallery;

import android.content.Intent;
import android.graphics.Bitmap;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.jiran.app.data.AiReportRepository;
import com.jiran.app.data.ChatRepository;
import com.jiran.app.data.CommuteLookup;
import com.jiran.app.data.ConnectionGateway;
import com.jiran.app.data.ContractCheckRepository;
import com.jiran.app.data.ListingGateway;
import com.jiran.app.data.ListingPublisher;
import com.jiran.app.data.MatchListRepository;
import com.jiran.app.data.MatchProfileRepository;
import com.jiran.app.data.MoveIn;
import com.jiran.app.data.MoveInRepository;
import com.jiran.app.data.MyListingRepository;
import com.jiran.app.data.NotificationsRepository;
import com.jiran.app.data.ProfileRepository;
import com.jiran.app.data.RequestsRepository;
import com.jiran.app.data.RoomCommuteGateway;
import com.jiran.app.data.RoomDetailsRepository;
import com.jiran.app.data.RoomRepository;
import com.jiran.app.data.RoomsRepository;
import com.jiran.app.data.SearchRequestRepository;
import com.jiran.app.data.TransitRouteGateway;
import com.jiran.app.data.UnitCommuteGateway;
import com.jiran.app.domain.rooms.VacantRoomCard;
import com.jiran.app.domain.contract.ContractFile;
import com.jiran.app.domain.request.ConnectionRequest;
import com.jiran.app.domain.rooms.RoomDetails;
import com.jiran.app.ui.chat.ChatFragment;
import com.jiran.app.ui.contract.ContractResultFragment;
import com.jiran.app.ui.contract.ContractUploadFragment;
import com.jiran.app.ui.home.HomeFragment;
import com.jiran.app.ui.listing.BuildingPickerDialog;
import com.jiran.app.ui.listing.MyListingFragment;
import com.jiran.app.ui.listing.PostListingFragment;
import com.jiran.app.ui.listing.RoomPricesFragment;
import com.jiran.app.ui.match.MatchConnectSheet;
import com.jiran.app.ui.match.MatchFragment;
import com.jiran.app.ui.match.MatchProfileFragment;
import com.jiran.app.ui.match.MatchQuestionsFragment;
import com.jiran.app.ui.messages.MessagesFragment;
import com.jiran.app.ui.messages.RequestDetailFragment;
import com.jiran.app.ui.movein.MoveInCardFragment;
import com.jiran.app.ui.movein.MoveInFragment;
import com.jiran.app.ui.notifications.NotificationsFragment;
import com.jiran.app.ui.profile.PrivacyFragment;
import com.jiran.app.ui.profile.ProfileFragment;
import com.jiran.app.ui.profile.ProfileSetupActivity;
import com.jiran.app.ui.rooms.PlainSearchFragment;
import com.jiran.app.ui.rooms.RoomDetailsFragment;
import com.jiran.app.ui.rooms.RoomsFragment;
import com.jiran.app.ui.rooms.SavedRoomsFragment;
import com.jiran.app.ui.route.TransitRouteFragment;
import com.jiran.app.ui.unit.ChoresActivity;
import com.jiran.app.ui.unit.HouseRulesActivity;
import com.jiran.app.ui.unit.HouseholdSettingsFragment;
import com.jiran.app.ui.unit.SampleChoresActivity;
import com.jiran.app.ui.unit.SampleHouseRulesActivity;
import com.jiran.app.ui.unit.UnitDataSource;
import com.jiran.app.ui.unit.UnitFragment;
import com.jiran.app.ui.unit.UnitViewModel;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The screens of the sample app (T3.1). Each class changes only where the data comes from; layout, view model and
 * navigation are the real ones. Screens that are not listed (Group, Evaluate, Compare) need no change.
 */
public final class SampleScreens {
    private static final Map<String, Supplier<Fragment>> SCREENS = new HashMap<>();
    private static MyListingRepository myListing = SampleMyListingFragment.sample();

    static {
        SCREENS.put(HomeFragment.class.getName(), Home::new);
        SCREENS.put(RoomsFragment.class.getName(), Rooms::new);
        SCREENS.put(PlainSearchFragment.class.getName(), PlainSearch::new);
        SCREENS.put(SavedRoomsFragment.class.getName(), SavedRooms::new);
        SCREENS.put(RoomDetailsFragment.class.getName(), Details::new);
        SCREENS.put(TransitRouteFragment.class.getName(), Route::new);
        SCREENS.put(MatchFragment.class.getName(), Matches::new);
        SCREENS.put(MatchQuestionsFragment.class.getName(), Questions::new);
        SCREENS.put(MatchProfileFragment.class.getName(), MatchProfile::new);
        SCREENS.put(MessagesFragment.class.getName(), Messages::new);
        SCREENS.put(NotificationsFragment.class.getName(), Notifications::new);
        SCREENS.put(RequestDetailFragment.class.getName(), Request::new);
        SCREENS.put(ChatFragment.class.getName(), Chat::new);
        SCREENS.put(MoveInFragment.class.getName(), ConfirmMoveIn::new);
        SCREENS.put(ContractUploadFragment.class.getName(), ContractUpload::new);
        SCREENS.put(ContractResultFragment.class.getName(), ContractResult::new);
        SCREENS.put(MyListingFragment.class.getName(), MyListing::new);
        SCREENS.put(PostListingFragment.class.getName(), Post::new);
        SCREENS.put(RoomPricesFragment.class.getName(), Prices::new);
        SCREENS.put(ProfileFragment.class.getName(), Profile::new);
        SCREENS.put(PrivacyFragment.class.getName(), Privacy::new);
        SCREENS.put(UnitFragment.class.getName(), Unit::new);
        SCREENS.put(HouseholdSettingsFragment.class.getName(), HouseholdSettings::new);
    }

    private SampleScreens() { }

    static boolean has(String className) { return SCREENS.containsKey(className); }

    static Fragment forScreen(String className) {
        Supplier<Fragment> sample = SCREENS.get(className);
        return sample == null ? null : sample.get();
    }

    /** A fresh start of the sample app begins with the same data every time. */
    static void reset() {
        SampleRequestsRepository.INSTANCE.reset();
        SampleChatRepository.INSTANCE.reset();
        SampleNotificationsRepository.INSTANCE.reset();
        SampleMatchListRepository.INSTANCE.reset();
        SampleMatchProfileRepository.INSTANCE.reset();
        SampleRoomDetailsRepository.INSTANCE.reset();
        SampleSendRequestRepository.INSTANCE.reset();
        SampleMoveInRepository.INSTANCE.reset();
        SampleProfileRepository.INSTANCE.reset();
        SampleUnitDataSource.INSTANCE.reset();
        SampleContractCheckRepository.INSTANCE.use(SampleContractCheckRepository.Scenario.RESULT);
        myListing = SampleMyListingFragment.sample();
    }

    /** Fictional minutes for the travel-time filter: 10, 15, 20 and so on, in the order of the list. */
    private static void travelTimes(List<VacantRoomCard> rooms, String faculty, CommuteLookup.Callback callback) {
        Map<String, CommuteLookup.Estimate> times = new HashMap<>();
        for (VacantRoomCard room : rooms) {
            int minutes = 5 * (times.size() + 2);
            times.putIfAbsent(room.listingId, new CommuteLookup.Estimate("walking", minutes, minutes * 80, 0L));
        }
        callback.success(times);
    }

    /** What the Worker will do after an accept (E5.1, Aaron's part): make the Connection and open its chat. */
    private static final class Connections implements ConnectionGateway {
        @Override public void connect(ConnectionRequest request, Callback callback) {
            callback.connected(SampleChatRepository.INSTANCE.connect(request));
        }
    }

    /** Confirming the move-in also gives the Unit tab its Household, like the Worker does. */
    private static final class MoveIns implements MoveInRepository {
        @Override public void pending(RoomRepository.Callback<MoveIn> callback) {
            SampleMoveInRepository.INSTANCE.pending(callback);
        }

        @Override public void confirm(String roomId, RoomRepository.Callback<Void> callback) {
            SampleUnitDataSource.INSTANCE.moveIn("Residensi Melur");
            SampleMoveInRepository.INSTANCE.confirm(roomId, callback);
        }
    }

    public static final class Home extends HomeFragment {
        @Override protected void loadPhoto(String name, Consumer<Bitmap> done) {
            SamplePhotos.load(requireContext(), name, done);
        }

        @Override protected ProfileRepository createProfileRepository() { return SampleProfileRepository.INSTANCE; }

        @Override protected MatchProfileRepository createAnswersRepository() {
            return SampleMatchProfileRepository.INSTANCE;
        }

        @Override protected RoomsRepository createRoomsRepository() { return new SampleRoomsRepository(); }

        @Override protected UnitDataSource createUnitDataSource() { return SampleUnitDataSource.INSTANCE; }

        @Override protected NotificationsRepository createNotificationsRepository() {
            return SampleNotificationsRepository.INSTANCE;
        }
    }

    public static final class Rooms extends RoomsFragment {
        @Override protected void loadPhoto(String name, Consumer<Bitmap> done) {
            SamplePhotos.load(requireContext(), name, done);
        }

        @Override protected RoomsRepository createRepository() { return new SampleRoomsRepository(); }

        @Override protected CommuteLookup createCommuteLookup() { return SampleScreens::travelTimes; }
    }

    /** Fixed, fictional answer; the rooms are the ones of the Rooms tab. */
    public static final class PlainSearch extends PlainSearchFragment {
        @Override protected SearchRequestRepository createRepository() { return SampleSearch.INSTANCE; }

        @Override protected RoomsRepository createRoomsRepository() { return new SampleRoomsRepository(); }

        @Override protected CommuteLookup createCommuteLookup() { return SampleScreens::travelTimes; }

        @Override protected AiReportRepository createReportRepository() { return SampleAiReportRepository.INSTANCE; }
    }

    public static final class SavedRooms extends SavedRoomsFragment {
        @Override protected void loadPhoto(String name, Consumer<Bitmap> done) {
            SamplePhotos.load(requireContext(), name, done);
        }

        @Override protected RoomsRepository createRepository() { return new SampleRoomsRepository(); }

        @Override protected CommuteLookup createCommuteLookup() { return SampleScreens::travelTimes; }
    }

    public static final class Route extends TransitRouteFragment {
        @Override protected TransitRouteGateway createGateway() { return new SampleTransitRouteGateway(); }
    }

    public static final class Details extends RoomDetailsFragment {
        @Override protected void loadPhoto(String name, Consumer<Bitmap> done) {
            SamplePhotos.load(requireContext(), name, done);
        }

        @Override protected RoomDetailsRepository createRepository() { return SampleRoomDetailsRepository.INSTANCE; }

        @Override protected RoomCommuteGateway createCommuteGateway() { return new SampleRoomCommuteGateway(false); }

        @Override protected void openRequest(RoomDetails details) {
            SampleSendRequestSheet sheet = new SampleSendRequestSheet();
            sheet.setArguments(requestArgs(details));
            sheet.show(getChildFragmentManager(), "send-request");
        }
    }

    private static void connect(Fragment screen, String matchId) {
        SampleMatchConnectSheet sheet = new SampleMatchConnectSheet();
        sheet.setArguments(MatchConnectSheet.args(matchId));
        sheet.show(screen.getChildFragmentManager(), "connect");
    }

    public static final class Matches extends MatchFragment {
        @Override protected MatchProfileRepository createRepository() { return SampleMatchProfileRepository.INSTANCE; }

        @Override protected MatchListRepository createListRepository() { return SampleMatchListRepository.INSTANCE; }

        @Override protected void openConnect(String matchId) { connect(this, matchId); }
    }

    public static final class Questions extends MatchQuestionsFragment {
        @Override protected MatchProfileRepository createRepository() { return SampleMatchProfileRepository.INSTANCE; }
    }

    public static final class MatchProfile extends MatchProfileFragment {
        @Override protected MatchListRepository createRepository() { return SampleMatchListRepository.INSTANCE; }

        @Override protected void openConnect(String matchId) { connect(this, matchId); }
    }

    public static final class Messages extends MessagesFragment {
        @Override protected RequestsRepository createRepository() { return SampleRequestsRepository.INSTANCE; }

        @Override protected ConnectionGateway createGateway() { return new Connections(); }

        @Override protected ChatRepository createChatRepository() { return SampleChatRepository.INSTANCE; }

        @Override protected MoveInCardFragment createMoveInCard() { return new MoveInCard(); }
    }

    public static final class Notifications extends NotificationsFragment {
        @Override protected NotificationsRepository createRepository() { return SampleNotificationsRepository.INSTANCE; }
    }

    public static final class Request extends RequestDetailFragment {
        @Override protected RequestsRepository createRepository() { return SampleRequestsRepository.INSTANCE; }

        @Override protected ConnectionGateway createGateway() { return new Connections(); }
    }

    public static final class Chat extends ChatFragment {
        @Override protected ChatRepository createRepository() { return SampleChatRepository.INSTANCE; }
    }

    public static final class MoveInCard extends MoveInCardFragment {
        @Override protected MoveInRepository createRepository() { return new MoveIns(); }
    }

    public static final class ConfirmMoveIn extends MoveInFragment {
        @Override protected MoveInRepository createRepository() { return new MoveIns(); }
    }

    public static final class ContractUpload extends ContractUploadFragment {
        @Override protected ContractCheckRepository createRepository() { return SampleContractCheckRepository.INSTANCE; }

        /** A fictional agreement is picked in advance, so the flow needs no file on the phone. */
        @Override protected ContractFile sharedFile() { return SampleContractUploadFragment.sampleFile(); }
    }

    public static final class ContractResult extends ContractResultFragment {
        @Override protected ContractCheckRepository createRepository() { return SampleContractCheckRepository.INSTANCE; }

        @Override protected AiReportRepository createReportRepository() { return SampleAiReportRepository.INSTANCE; }
    }

    public static final class MyListing extends MyListingFragment {
        @Override protected void loadPhoto(String name, Consumer<Bitmap> done) {
            SamplePhotos.load(requireContext(), name, done);
        }

        @Override protected boolean allowsSampleData() { return true; }

        @Override protected boolean showsSampleNote() { return false; }

        @Override protected MyListingRepository createRepository() { return myListing; }
    }

    public static final class Post extends PostListingFragment {
        @Override protected boolean allowsSampleData() { return true; }

        @Override protected boolean showsSampleNote() { return false; }

        @Override protected BuildingPickerDialog createPicker() { return new SampleBuildingPickerDialog(); }

        @Override protected ListingGateway createGateway() { return SamplePostFragment.sample(); }
    }

    public static final class Prices extends RoomPricesFragment {
        @Override protected boolean allowsSampleData() { return true; }

        @Override protected boolean showsSampleNote() { return false; }

        @Override protected RoomRepository createRepository() { return SampleRoomPricesFragment.sample(); }

        @Override protected ListingPublisher createPublisher() { return (id, callback) -> callback.published(); }
    }

    public static final class Profile extends ProfileFragment {
        @Override protected ProfileRepository createRepository() { return SampleProfileRepository.INSTANCE; }

        @Override protected void openEdit() {
            startActivity(new Intent(requireContext(), SampleProfileSetupActivity.class)
                    .putExtra(ProfileSetupActivity.EXTRA_EDIT, true));
        }

        /** There is no session to end; the sample app closes and starts fresh the next time. */
        @Override protected void logOut() { requireActivity().finish(); }
    }

    public static final class Privacy extends PrivacyFragment {
        @Override protected ProfileRepository createRepository() { return SampleProfileRepository.INSTANCE; }
    }

    public static final class HouseholdSettings extends HouseholdSettingsFragment {
        @Override protected UnitDataSource createDataSource() { return SampleUnitDataSource.INSTANCE; }
    }

    public static final class Unit extends UnitFragment {
        @Override protected UnitDataSource createDataSource() { return SampleUnitDataSource.INSTANCE; }

        @Override protected ProfileRepository createProfileRepository() { return SampleProfileRepository.INSTANCE; }

        @Override protected Class<? extends ChoresActivity> choresScreen() { return SampleChoresActivity.class; }

        @Override protected Class<? extends HouseRulesActivity> houseRulesScreen() {
            return SampleHouseRulesActivity.class;
        }

        /** Back from Chores or House rules: the overview shows what changed there. */
        @Override public void onStart() {
            super.onStart();
            UnitViewModel model = new ViewModelProvider(requireActivity()).get(UnitViewModel.class);
            if (model.household() != null) { model.load(); }
        }

        /** Fictional: 1.2 km from the Unit to the faculty. */
        @Override protected UnitCommuteGateway createCommuteGateway() {
            return (householdId, callback) -> callback.success(SampleRoomCommuteGateway.summary(1200));
        }
    }
}
