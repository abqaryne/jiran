package com.jiran.app;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.navigation.fragment.NavHostFragment;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.WriteBatch;
import com.jiran.app.data.AreaOption;
import com.jiran.app.data.ListingForm;
import com.jiran.app.data.RoomAllocation;
import com.jiran.app.ui.shell.ShellActivity;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import org.junit.runner.RunWith;

/** FR2.1. Real Host screens and server reads on demo-jiran. No Worker or photo provider calls. */
@RunWith(AndroidJUnit4.class)
public final class HousingListingFlowTest extends DemoStudentFixture {
    @Test public void hostSavesThreeRoomsAndReopensDraft() throws Exception {
        exerciseEditor(false);
    }

    @Test public void hostRepricesExistingRoomsAndReopensDraft() throws Exception {
        exerciseEditor(true);
    }

    private void exerciseEditor(boolean existing) throws Exception {
        String uid = createVerifiedStudent("host" + System.nanoTime() + "@siswa.um.edu.my");
        completeProfile();
        DocumentReference listing = createDraft(uid);
        if (existing) {
            seedExistingRooms(listing.getId());
        }
        try (ActivityScenario<ShellActivity> screen = ActivityScenario.launch(ShellActivity.class)) {
            openEditor(screen, listing.getId());
            if (!existing) {
                for (int type : new int[]{R.string.room_prices_master, R.string.room_prices_medium,
                        R.string.room_prices_small}) {
                    onView(withId(R.id.room_prices_add)).perform(scrollTo(), click());
                    onView(withText(type)).perform(click());
                }
                onView(withId(R.id.room_prices_save)).check(matches(not(isEnabled())));
            }
            onView(withId(R.id.room_prices_apply)).perform(scrollTo(), click());
            onView(withId(android.R.id.button1)).perform(click());
            checkPrices(screen);
            screen.onActivity(activity -> {
                TextView price = activity.findViewById(R.id.room_editor_price);
                String original = price.getText().toString();
                price.setText(original + ".01");
                assertFalse(activity.findViewById(R.id.room_prices_save).isEnabled());
                price.setText(original);
            });
            onView(withId(R.id.room_prices_save)).perform(click());
            // A denied transaction may restart the shell instead of showing a save error.
            AtomicBoolean exited = new AtomicBoolean();
            awaitView(android.R.id.content, root -> {
                View save = root.findViewById(R.id.room_prices_save);
                View home = root.findViewById(R.id.home_profile);
                exited.set(home != null && home.isShown());
                return exited.get() || (save != null && (save.isEnabled()
                        || root.findViewById(R.id.room_prices_reload).isShown()));
            });
            assertFalse("Returned to Home before confirming the Room save", exited.get());
            screen.onActivity(activity -> {
                TextView status = activity.findViewById(R.id.room_prices_status).findViewById(R.id.banner_text);
                assertEquals(activity.getString(R.string.room_prices_saved), status.getText().toString());
                assertEquals(activity.getString(R.string.room_prices_publish),
                        ((TextView) activity.findViewById(R.id.room_prices_save)).getText().toString());
            });
            // The primary action now publishes. Leave via Back to keep this draft private.
            onView(withId(R.id.room_prices_back)).perform(click());
            awaitShown(R.id.post_button);
        }
        assertEquals("draft", read(listing).getString("status"));
        assertFalse(read(listing).contains("exactAddress"));
        assertEquals("Fictional Unit A", read(listing.collection("private").document("location"))
                .getString("exactAddress"));
        Map<String, Long> prices = new HashMap<>();
        for (DocumentSnapshot room : Tasks.await(FirebaseFirestore.getInstance().collection("rooms")
                .whereEqualTo("listingId", listing.getId()).get(Source.SERVER), 15, TimeUnit.SECONDS)) {
            assertEquals("vacant", room.getString("status"));
            assertFalse(room.contains("utilitiesSen"));
            assertFalse(prices.containsKey(room.getString("type")));
            prices.put(room.getString("type"), room.getLong("priceSen"));
        }
        assertEquals(3, prices.size());
        assertEquals(Long.valueOf(65000), prices.get("master"));
        assertEquals(Long.valueOf(50000), prices.get("medium"));
        assertEquals(Long.valueOf(35000), prices.get("small"));
        try (ActivityScenario<ShellActivity> screen = ActivityScenario.launch(ShellActivity.class)) {
            openEditor(screen, listing.getId());
            checkPrices(screen);
        }
    }

    @Test public void unrelatedStudentCannotReadDraftOrExactUnit() throws Exception {
        DocumentReference listing = createDraft(createVerifiedStudent(
                "owner" + System.nanoTime() + "@siswa.um.edu.my"));
        assertTrue(read(listing).exists());
        auth.signOut();
        createVerifiedStudent("reader" + System.nanoTime() + "@siswa.um.edu.my");
        for (DocumentReference ref : new DocumentReference[]{listing, listing.collection("private").document("location")}) {
            try {
                read(ref);
                fail("Unrelated student could read " + ref.getPath());
            } catch (ExecutionException denied) {
                assertTrue(denied.getCause() instanceof FirebaseFirestoreException);
                assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED,
                        ((FirebaseFirestoreException) denied.getCause()).getCode());
            }
        }
    }

    private void openEditor(ActivityScenario<ShellActivity> screen, String id) {
        awaitShown(R.id.post_button);
        onView(withId(R.id.post_button)).perform(click());
        awaitShown(R.id.building);
        // Supply the draft ID at the normal handoff without contacting the external upload service.
        screen.onActivity(activity -> {
            NavHostFragment host = (NavHostFragment) activity.getSupportFragmentManager()
                    .findFragmentById(R.id.nav_host);
            assertEquals(R.id.postListingFragment, host.getNavController().getCurrentDestination().getId());
            Bundle args = new Bundle();
            args.putString("listingId", id);
            host.getNavController().navigate(R.id.roomPricesFragment, args);
        });
        awaitView(R.id.room_prices_add, View::isEnabled);
        onView(withId(R.id.room_prices_rent)).check(matches(withText("RM 1,500")));
    }

    private static void checkPrices(ActivityScenario<ShellActivity> screen) {
        screen.onActivity(activity -> {
            LinearLayout rows = activity.findViewById(R.id.room_price_rows);
            assertEquals(3, rows.getChildCount());
            Map<String, String> prices = new HashMap<>();
            for (int i = 0; i < rows.getChildCount(); i++) {
                View row = rows.getChildAt(i);
                TextView title = row.findViewById(R.id.room_editor_title);
                TextView price = row.findViewById(R.id.room_editor_price);
                prices.put(title.getText().toString(), price.getText().toString());
            }
            assertEquals("650", prices.get(activity.getString(R.string.room_prices_master)));
            assertEquals("500", prices.get(activity.getString(R.string.room_prices_medium)));
            assertEquals("350", prices.get(activity.getString(R.string.room_prices_small)));
        });
    }

    private static void seedExistingRooms(String listingId) throws Exception {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        WriteBatch batch = db.batch();
        for (String type : new String[]{"master", "medium", "small"}) {
            DocumentReference ref = db.collection("rooms").document();
            RoomAllocation room = new RoomAllocation(ref.getId(), type, 40000, false, null);
            Map<String, Object> fields = room.fields(listingId);
            fields.put("createdAt", FieldValue.serverTimestamp());
            fields.put("updatedAt", FieldValue.serverTimestamp());
            batch.set(ref, fields);
        }
        Tasks.await(batch.commit(), 15, TimeUnit.SECONDS);
    }

    // Seed through the signed-in client so the emulator enforces both sides of the atomic write.
    private static DocumentReference createDraft(String uid) throws Exception {
        ListingForm form = new ListingForm();
        form.area = new AreaOption("test_area", "Test area", 0, 0);
        form.buildingName = "Fictional Building";
        form.buildingAddress = "Fictional Street";
        form.address = "Fictional Unit A";
        form.rent = "1500";
        form.deposit = "500";
        form.amenities.add("wifi");
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference listing = db.collection("listings").document();
        Map<String, Object> draft = form.payload();
        Map<String, Object> location = new HashMap<>();
        location.put("exactAddress", draft.remove("exactAddress"));
        location.put("residentUids", Collections.singletonList(uid));
        draft.put("listingId", listing.getId());
        draft.put("ownerUid", uid);
        draft.put("createdAt", FieldValue.serverTimestamp());
        draft.put("updatedAt", FieldValue.serverTimestamp());
        draft.put("isSample", false);
        draft.put("photoUrls", Collections.emptyList());
        draft.put("status", "draft");
        WriteBatch batch = db.batch();
        batch.set(listing, draft);
        batch.set(listing.collection("private").document("location"), location);
        Tasks.await(batch.commit(), 15, TimeUnit.SECONDS);
        return listing;
    }
}
