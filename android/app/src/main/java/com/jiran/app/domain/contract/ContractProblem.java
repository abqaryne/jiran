package com.jiran.app.domain.contract;

/**
 * Why a contract check gave no result. The server reasons come from checkContract (E8.2,
 * docs/engineering/api-contracts.md); the app adds the file checks and sign-in.
 */
public enum ContractProblem {
    /** The service is down, not connected yet, out of quota or timed out: "Try again". */
    UNAVAILABLE,
    /** Not one of the team's sample agreements (ADR-0011): nothing was sent to the AI. */
    NOT_A_SAMPLE,
    /** The AI answer failed the code checks, or a flag is malformed, so nothing is shown. */
    UNCHECKED_OUTPUT,
    /** The file could not be read as an agreement. */
    INVALID_INPUT,
    /** Larger than the 5 MB limit (E8.3 task file, Constraints). */
    TOO_LARGE,
    /** Not a PDF or a photo. */
    WRONG_TYPE,
    /** No verified session: send the student back to sign in. */
    SIGN_IN_REQUIRED;

    /** Maps a checkContract or gemini-client failure reason. Unknown reasons are UNAVAILABLE. */
    public static ContractProblem fromReason(Object reason) {
        if ("not-a-sample".equals(reason)) {
            return NOT_A_SAMPLE;
        }
        if ("invalid-input".equals(reason)) {
            return INVALID_INPUT;
        }
        if ("unchecked-output".equals(reason) || "bad-output".equals(reason) || "blocked".equals(reason)) {
            return UNCHECKED_OUTPUT;
        }
        // not-configured, quota, timeout, provider-error and anything new: the student can only try again.
        return UNAVAILABLE;
    }
}
