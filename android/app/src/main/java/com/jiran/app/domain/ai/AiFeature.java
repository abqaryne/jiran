package com.jiran.app.domain.ai;

/**
 * The three places where Jiran shows AI output (FR6.1, FR3.2, FR6.2). {@link #stored} is the value written to
 * {@code aiReports.feature} and checked by the Security Rules. The order matches {@code app:aiFeature} in attrs.xml.
 */
public enum AiFeature {
    SEARCH_FILTERS("search_filters"),
    MATCH_REASONS("match_reasons"),
    CONTRACT_CHECK("contract_check");

    public final String stored;

    AiFeature(String stored) { this.stored = stored; }

    /** Falls back to the contract check, the only AI output with its own report link. */
    public static AiFeature fromStored(String value) {
        for (AiFeature feature : values()) {
            if (feature.stored.equals(value)) { return feature; }
        }
        return CONTRACT_CHECK;
    }
}
