package com.jiran.app.domain.request;

/** E4.3: the short message of a Connection request. Required, at most 300 characters after trimming. */
public final class RequestMessage {
    public static final int MAX = 300;

    private RequestMessage() { }

    public static String clean(String typed) {
        return typed == null ? "" : typed.trim().replaceAll("[\\p{Z}\\s]+", " ");
    }

    public static boolean valid(String typed) {
        String text = clean(typed);
        return !text.isEmpty() && text.length() <= MAX && text.codePoints().noneMatch(Character::isISOControl);
    }
}
