package com.jiran.app.domain.profile;

/** E10.1: accepts a phone number as typed, with spaces or dashes. */
public final class PhoneNumber {
    private PhoneNumber() { }

    /** The number without spaces and dashes, or null when it is not 8 to 15 digits with an optional leading +. */
    public static String clean(String typed) {
        String value = typed == null ? "" : typed.replaceAll("[\\s-]", "");
        return value.matches("\\+?\\d{8,15}") ? value : null;
    }
}
