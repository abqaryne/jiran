package com.jiran.app.ui.contract;

import android.net.Uri;
import android.os.Bundle;
import androidx.annotation.Nullable;
import androidx.navigation.NavController;
import com.jiran.app.R;

/**
 * The only ways into the private Contract check (ADR-0005, PRD Module 6, DESIGN.md "Contracts are private"):
 * an agreement the Host shared in a Connection chat, "Upload a contract" in that chat's + menu (E5.2), or the
 * Contract check row in Profile (E10.1). There is deliberately no entry for a Listing, Room card or room details.
 *
 * <p>Hand-over: E5.2 (chat) calls {@link #openSharedAgreement} or {@link #openUploadFromChat}; E10.1 (Profile) calls
 * {@link #openFromProfile}. Until those screens are on main, the debug "Contract check" preview stands in for them.
 */
public final class ContractCheckEntry {

    /** Where the student came from: decides the body text and "Back to chat" or "Back to profile". */
    public enum Source { CHAT_SHARED, CHAT_UPLOAD, PROFILE }

    static final String ARG_SOURCE = "source";
    static final String ARG_SHARER = "sharerName";
    static final String ARG_FILE = "fileUri";

    private ContractCheckEntry() { }

    /**
     * Arguments for the upload screen. {@code sharerName} is the Connection's display name, shown only for a shared
     * agreement; {@code file} is the shared attachment, picked in advance.
     */
    public static Bundle args(Source source, @Nullable String sharerName, @Nullable Uri file) {
        Bundle args = new Bundle();
        args.putString(ARG_SOURCE, source.name());
        if (sharerName != null) {
            args.putString(ARG_SHARER, sharerName);
        }
        if (file != null) {
            args.putString(ARG_FILE, file.toString());
        }
        return args;
    }

    /** E5.2: the student taps an agreement the Host shared in the Connection chat. */
    public static void openSharedAgreement(NavController nav, String sharerName, Uri file) {
        nav.navigate(R.id.contractUploadFragment, args(Source.CHAT_SHARED, sharerName, file));
    }

    /** E5.2: "Upload a contract" in the chat's + menu ("Add to this chat"). */
    public static void openUploadFromChat(NavController nav) {
        nav.navigate(R.id.contractUploadFragment, args(Source.CHAT_UPLOAD, null, null));
    }

    /** E10.1: the Contract check row in Profile. */
    public static void openFromProfile(NavController nav) {
        nav.navigate(R.id.contractUploadFragment, args(Source.PROFILE, null, null));
    }

    static Source source(@Nullable Bundle args) {
        String name = args == null ? null : args.getString(ARG_SOURCE);
        for (Source source : Source.values()) {
            if (source.name().equals(name)) {
                return source;
            }
        }
        return Source.PROFILE;
    }
}
