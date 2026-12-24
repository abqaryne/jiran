package com.jiran.app.domain.profile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** E10.1: the signed-in student's own profile, from the public document and the owner-only ones. */
public final class OwnProfile {
    public final String fullName;
    public final String initials;
    public final String gender;
    public final String faculty;
    public final int year;
    public final List<String> tags;
    public final Long budgetMinSen;
    public final Long budgetMaxSen;
    public final boolean hasCar;
    /** Empty when the student has not added a number. */
    public final String phone;
    public final boolean phoneShared;

    private OwnProfile(String fullName, String initials, String gender, String faculty, int year, List<String> tags,
            Long budgetMinSen, Long budgetMaxSen, boolean hasCar, String phone, boolean phoneShared) {
        this.fullName = fullName;
        this.initials = initials;
        this.gender = gender;
        this.faculty = faculty;
        this.year = year;
        this.tags = Collections.unmodifiableList(new ArrayList<>(tags));
        this.budgetMinSen = budgetMinSen;
        this.budgetMaxSen = budgetMaxSen;
        this.hasCar = hasCar;
        this.phone = phone;
        this.phoneShared = phoneShared;
    }

    /** Field names follow docs/engineering/schema.md; a missing or odd value reads as "not set", never as shared. */
    public static OwnProfile fromFields(Map<String, ?> publicFields, Map<String, ?> privateFields,
            Map<String, ?> phoneFields) {
        Map<String, ?> pub = publicFields == null ? Collections.emptyMap() : publicFields;
        Map<String, ?> own = privateFields == null ? Collections.emptyMap() : privateFields;
        Map<String, ?> phone = phoneFields == null ? Collections.emptyMap() : phoneFields;
        List<String> tags = new ArrayList<>();
        if (pub.get("lifestyleTags") instanceof List) {
            for (Object tag : (List<?>) pub.get("lifestyleTags")) {
                if (tag instanceof String) { tags.add((String) tag); }
            }
        }
        Object privacy = own.get("privacy");
        boolean shared = privacy instanceof Map
                && Boolean.TRUE.equals(((Map<?, ?>) privacy).get("showPhoneToConnections"));
        Long year = number(pub.get("year"));
        return new OwnProfile(text(own.get("fullName")), text(pub.get("initials")), text(pub.get("gender")),
                text(pub.get("faculty")), year == null ? 0 : year.intValue(), tags, number(own.get("budgetMinSen")),
                number(own.get("budgetMaxSen")), Boolean.TRUE.equals(own.get("hasCar")),
                text(phone.get("phoneNumber")), shared);
    }

    public String firstName() { return DisplayName.firstName(fullName); }

    public OwnProfile withPhone(String number) {
        return new OwnProfile(fullName, initials, gender, faculty, year, tags, budgetMinSen, budgetMaxSen, hasCar,
                number, phoneShared);
    }

    public OwnProfile withPhoneShared(boolean shared) {
        return new OwnProfile(fullName, initials, gender, faculty, year, tags, budgetMinSen, budgetMaxSen, hasCar,
                phone, shared);
    }

    public OwnProfile withBasics(String name, String newGender, String newFaculty, int newYear) {
        return new OwnProfile(name.trim(), DisplayName.initials(name), newGender, newFaculty, newYear, tags,
                budgetMinSen, budgetMaxSen, hasCar, phone, phoneShared);
    }

    private static String text(Object value) { return value instanceof String ? ((String) value).trim() : ""; }

    private static Long number(Object value) { return value instanceof Number ? ((Number) value).longValue() : null; }
}
