package com.jiran.app.domain.contract;

import java.util.Locale;

/**
 * The agreement the student picked: a PDF or a photo, at most 5 MB (E8.3 task file, Constraints).
 * Only its name, type, size and on-device address are kept here; the bytes go to the Worker, which reads
 * them in memory and keeps nothing (docs/engineering/schema.md 2.14).
 */
public final class ContractFile {

    /**
     * "At most 5 MB" (E8.3 Constraints). Counted in decimal megabytes, the unit Android shows file sizes in,
     * so a file the phone shows as "5.0 MB" or less is accepted.
     */
    public static final long MAX_BYTES = 5_000_000L;

    /** What the file is, from its MIME type. */
    public enum Kind { PDF, PHOTO, OTHER }

    public final String uri;
    public final String name;
    public final String mimeType;
    public final long sizeBytes;
    /** Page count of a PDF, or 0 when unknown or a photo. */
    public final int pages;

    public ContractFile(String uri, String name, String mimeType, long sizeBytes, int pages) {
        this.uri = uri;
        this.name = name == null ? "" : name;
        this.mimeType = mimeType == null ? "" : mimeType.toLowerCase(Locale.ROOT);
        this.sizeBytes = sizeBytes;
        this.pages = Math.max(0, pages);
    }

    /**
     * PDF, or a JPEG or PNG photo (camera and gallery formats). Other types are refused before upload
     * because the Worker route only promises "PDF or photo" (docs/engineering/api-contracts.md).
     */
    public Kind kind() {
        if ("application/pdf".equals(mimeType)) {
            return Kind.PDF;
        }
        if ("image/jpeg".equals(mimeType) || "image/png".equals(mimeType)) {
            return Kind.PHOTO;
        }
        return Kind.OTHER;
    }

    /** Null when the file may be sent; otherwise why not. Checked again on the server. */
    public ContractProblem problem() {
        if (mimeType.isEmpty() && sizeBytes < 0) {
            return ContractProblem.INVALID_INPUT;
        }
        if (kind() == Kind.OTHER) {
            return ContractProblem.WRONG_TYPE;
        }
        if (sizeBytes <= 0) {
            return ContractProblem.INVALID_INPUT;
        }
        if (sizeBytes > MAX_BYTES) {
            return ContractProblem.TOO_LARGE;
        }
        return null;
    }
}
