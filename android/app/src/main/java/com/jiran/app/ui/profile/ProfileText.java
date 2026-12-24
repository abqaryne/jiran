package com.jiran.app.ui.profile;

import android.content.Context;
import androidx.annotation.ArrayRes;
import com.jiran.app.R;
import com.jiran.app.domain.profile.OwnProfile;
import com.jiran.app.domain.profile.ProfileCheck;
import java.util.ArrayList;
import java.util.List;

/** Words for a student's profile. */
public final class ProfileText {
    private ProfileText() { }

    static String study(Context context, OwnProfile profile) {
        String faculty = faculty(context, profile.faculty);
        if (profile.year < ProfileCheck.MIN_YEAR) { return faculty; }
        String year = profile.year == ProfileCheck.POSTGRADUATE ? context.getString(R.string.profile_year_postgraduate)
                : context.getString(R.string.profile_year_n, profile.year);
        return faculty + " · " + year;
    }

    /** The word students know ("FSKTM") for a stored faculty key; the key itself when it is not in the list. */
    public static String faculty(Context context, String key) {
        return key == null ? "" : label(context, R.array.profile_faculty_keys, R.array.profile_faculty_labels, key);
    }

    static List<String> tags(Context context, OwnProfile profile) {
        List<String> labels = new ArrayList<>();
        for (String tag : profile.tags) {
            labels.add(label(context, R.array.profile_lifestyle_keys, R.array.profile_lifestyle_labels, tag));
        }
        return labels;
    }

    private static String label(Context context, @ArrayRes int keysRes, @ArrayRes int labelsRes, String key) {
        String[] keys = context.getResources().getStringArray(keysRes);
        String[] labels = context.getResources().getStringArray(labelsRes);
        for (int i = 0; i < keys.length; i++) {
            if (keys[i].equals(key)) { return labels[i]; }
        }
        return key;
    }
}
