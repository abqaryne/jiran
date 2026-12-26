package com.jiran.app.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** E9.3: which Units this student compares. Only IDs, per account, on this phone; a comparison is a view, not shared data. */
class ComparisonStore {
    private final SharedPreferences preferences;

    ComparisonStore(Context context) {
        preferences = context.getSharedPreferences("unit_comparison", Context.MODE_PRIVATE);
    }

    List<String> read(String uid) {
        String saved = preferences.getString(uid, "");
        return saved.isEmpty() ? new ArrayList<>() : new ArrayList<>(Arrays.asList(saved.split(",")));
    }

    void write(String uid, List<String> ids) { preferences.edit().putString(uid, TextUtils.join(",", ids)).apply(); }
}
