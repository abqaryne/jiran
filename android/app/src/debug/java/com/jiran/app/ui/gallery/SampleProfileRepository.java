package com.jiran.app.ui.gallery;

import com.jiran.app.data.ProfileRepository;
import com.jiran.app.domain.profile.DisplayName;
import com.jiran.app.domain.profile.OwnProfile;
import com.jiran.app.domain.profile.SetupProgress;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The profile of the fictional student of the sample app. Edits stay in memory. */
final class SampleProfileRepository implements ProfileRepository {
    static final SampleProfileRepository INSTANCE = new SampleProfileRepository();
    private final Map<String, Object> pub = new HashMap<>();
    private final Map<String, Object> own = new HashMap<>();
    private final Map<String, Object> phone = new HashMap<>();

    private SampleProfileRepository() { reset(); }

    void reset() {
        phone.clear();
        basics("Maya Lee", "female", "fsktm", 2);
        pub.put("lifestyleTags", Arrays.asList("sleeps_early", "tidy", "non_smoker"));
        own.put("budgetMinSen", 40000L);
        own.put("budgetMaxSen", 60000L);
        own.put("hasCar", false);
        own.put("privacy", Collections.singletonMap("showPhoneToConnections", false));
    }

    private void basics(String fullName, String gender, String faculty, int year) {
        own.put("fullName", fullName.trim());
        pub.put("initials", DisplayName.initials(fullName));
        pub.put("gender", gender);
        pub.put("faculty", faculty);
        pub.put("year", (long) year);
    }

    @Override public void loadOwn(OwnCallback callback) { callback.onLoaded(OwnProfile.fromFields(pub, own, phone)); }

    @Override public void savePhoneShared(boolean shared, Callback callback) {
        own.put("privacy", Collections.singletonMap("showPhoneToConnections", shared));
        callback.onSaved();
    }

    @Override public void savePhone(String phoneNumber, Callback callback) {
        phone.put("phoneNumber", phoneNumber);
        callback.onSaved();
    }

    @Override public String signUpName() { return (String) own.get("fullName"); }

    @Override public void loadProgress(ProgressCallback callback) {
        callback.onLoaded(SetupProgress.fromFields(pub, own));
    }

    @Override public void saveBasics(String fullName, String gender, String faculty, int year, Callback callback) {
        basics(fullName, gender, faculty, year);
        callback.onSaved();
    }

    @Override public void savePreferences(long budgetMinSen, long budgetMaxSen, List<String> lifestyleTags,
            boolean hasCar, Callback callback) {
        own.put("budgetMinSen", budgetMinSen);
        own.put("budgetMaxSen", budgetMaxSen);
        own.put("hasCar", hasCar);
        pub.put("lifestyleTags", lifestyleTags);
        callback.onSaved();
    }

    @Override public void savePrivacy(boolean showPhoneToConnections, boolean showBudgetToConnections,
            boolean showPhotoToHouseholdOnly, Callback callback) {
        savePhoneShared(showPhoneToConnections, callback);
    }
}
