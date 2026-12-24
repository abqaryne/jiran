package com.jiran.app.domain.balance;

import java.util.Objects;

/**
 * Immutable settlement transfer suggestion computed by {@link BalanceCalculator}.
 * Indicates that {@code fromUid} pays {@code amountSen} to {@code toUid}.
 */
public final class Transfer {
    public final String fromUid;
    public final String toUid;
    public final long amountSen;

    public Transfer(String fromUid, String toUid, long amountSen) {
        if (isBlank(fromUid) || isBlank(toUid)) {
            throw new IllegalArgumentException("Transfer UIDs must be non-blank");
        }
        if (fromUid.equals(toUid)) {
            throw new IllegalArgumentException("Transfer sender and receiver must differ");
        }
        if (amountSen <= 0) {
            throw new IllegalArgumentException("Transfer amount must be positive sen");
        }
        this.fromUid = fromUid;
        this.toUid = toUid;
        this.amountSen = amountSen;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Transfer)) {
            return false;
        }
        Transfer that = (Transfer) other;
        return amountSen == that.amountSen
                && fromUid.equals(that.fromUid)
                && toUid.equals(that.toUid);
    }

    @Override
    public int hashCode() {
        return Objects.hash(fromUid, toUid, amountSen);
    }

    @Override
    public String toString() {
        return fromUid + " -> " + toUid + ": " + amountSen + " sen";
    }
}
