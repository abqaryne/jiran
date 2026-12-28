package com.jiran.app.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * E9.2: two things no student may read on the server, kept per account on this phone: whose Group I asked to join, and
 * which Connections got the current code from me.
 */
class GroupStore {
    private final SharedPreferences preferences;

    GroupStore(Context context) { preferences = context.getSharedPreferences("groups", Context.MODE_PRIVATE); }

    /** The creator's name, or null. */
    String waitingFor(String uid) { return preferences.getString("waiting." + uid, null); }

    void waitFor(String uid, String creator) { preferences.edit().putString("waiting." + uid, creator).apply(); }

    void clearWaiting(String uid) { preferences.edit().remove("waiting." + uid).apply(); }

    /** An invitation counts only for the code that was sent. */
    List<String> invited(String uid, String code) {
        List<String> saved = new ArrayList<>(Arrays.asList(preferences.getString("invited." + uid, "").split(",")));
        return saved.remove(0).equals(code) ? saved : new ArrayList<>();
    }

    void invite(String uid, String code, String person) {
        List<String> entries = invited(uid, code);
        entries.add(0, code);
        entries.add(person);
        preferences.edit().putString("invited." + uid, TextUtils.join(",", entries)).apply();
    }
}
