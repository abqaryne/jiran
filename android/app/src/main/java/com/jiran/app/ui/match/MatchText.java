package com.jiran.app.ui.match;

import android.content.Context;
import com.jiran.app.R;
import com.jiran.app.domain.match.MatchCandidate;
import com.jiran.app.ui.profile.ProfileText;
import java.util.ArrayList;
import java.util.List;

/** E6.4 labels shared by the list, the profile and the Connect sheet. Only Match-stage fields appear. */
final class MatchText {
    private MatchText() { }

    /** "S.A." from the stored initials; never a name. */
    static String initials(MatchCandidate match) {
        StringBuilder text = new StringBuilder();
        for (char letter : match.initials.toCharArray()) {
            if (Character.isLetter(letter)) { text.append(Character.toUpperCase(letter)).append('.'); }
        }
        return text.length() == 0 ? match.initials : text.toString();
    }

    static String firstInitial(MatchCandidate match) {
        String dotted = initials(match);
        return dotted.isEmpty() ? "?" : dotted.substring(0, 1);
    }

    static String facultyYear(Context context, MatchCandidate match) {
        if (match.faculty.isEmpty()) { return ""; }
        return match.year > 0 ? context.getString(R.string.request_faculty_year_detail,
                        ProfileText.faculty(context, match.faculty), match.year)
                : ProfileText.faculty(context, match.faculty);
    }

    static String tag(Context context, String key) {
        String[] keys = context.getResources().getStringArray(R.array.profile_lifestyle_keys);
        String[] labels = context.getResources().getStringArray(R.array.profile_lifestyle_labels);
        for (int index = 0; index < keys.length && index < labels.length; index++) {
            if (keys[index].equals(key)) { return labels[index]; }
        }
        return key;
    }

    static String factor(Context context, String name) {
        return context.getString(factorRes(name, false));
    }

    static String factorTitle(Context context, String name) {
        return context.getString(factorRes(name, true));
    }

    private static int factorRes(String name, boolean title) {
        switch (name) {
            case "sleep": return title ? R.string.match_factor_sleep_title : R.string.match_factor_sleep;
            case "cleanliness": return title ? R.string.match_factor_cleanliness_title : R.string.match_factor_cleanliness;
            case "noise": return title ? R.string.match_factor_noise_title : R.string.match_factor_noise;
            case "cooking": return title ? R.string.match_factor_cooking_title : R.string.match_factor_cooking;
            case "smoking": return title ? R.string.match_factor_smoking_title : R.string.match_factor_smoking;
            case "pets": return title ? R.string.match_factor_pets_title : R.string.match_factor_pets;
            default: return title ? R.string.match_factor_budget_title : R.string.match_factor_budget;
        }
    }

    /** The level of a factor in one word. Not a percentage: that would show how the other student answered. */
    static String level(Context context, MatchCandidate match, String factor) {
        String code = match.level(factor);
        return context.getString(code == null ? R.string.match_profile_not_answered
                : "similar".equals(code) ? R.string.match_level_similar
                : "different".equals(code) ? R.string.match_level_different : R.string.match_level_partial);
    }

    /** Rule-generated reason text from a reason code (E6.3 replaces it with labelled AI text when that ships). */
    static String reason(Context context, MatchCandidate.Reason reason) {
        int format = "similar".equals(reason.code) ? R.string.match_reason_similar
                : "different".equals(reason.code) ? R.string.match_reason_different : R.string.match_reason_partial;
        return context.getString(format, factor(context, reason.factor));
    }

    /**
     * The card shows two reasons: the best fit first, then one to talk about if there is one, so a card never
     * hides a difference behind good points only.
     */
    static List<MatchCandidate.Reason> cardReasons(MatchCandidate match) {
        List<MatchCandidate.Reason> similar = new ArrayList<>();
        List<MatchCandidate.Reason> different = new ArrayList<>();
        List<MatchCandidate.Reason> partial = new ArrayList<>();
        for (MatchCandidate.Reason reason : match.reasons) {
            ("similar".equals(reason.code) ? similar : "different".equals(reason.code) ? different : partial).add(reason);
        }
        List<MatchCandidate.Reason> picked = new ArrayList<>();
        if (!similar.isEmpty()) { picked.add(similar.get(0)); }
        if (!different.isEmpty()) { picked.add(different.get(0)); }
        List<MatchCandidate.Reason> rest = new ArrayList<>(similar);
        rest.addAll(partial);
        for (MatchCandidate.Reason reason : rest) {
            if (picked.size() >= 2) { break; }
            if (!picked.contains(reason)) { picked.add(reason); }
        }
        return picked;
    }
}
