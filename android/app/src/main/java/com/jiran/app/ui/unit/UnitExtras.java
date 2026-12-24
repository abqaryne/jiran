package com.jiran.app.ui.unit;

/**
 * What the Unit tab shows beside the expenses: my rent share, the next chore and the newest house rule. An empty value
 * means "not there yet": the real source has none of them until E7.5, E7.6 and the Room price of a Household exist.
 */
public final class UnitExtras {
    public static final UnitExtras NONE = new UnitExtras(0L, "", "", "", "", "", "");

    /** 0 when my Room price is not known. */
    public final long rentSen;
    public final String rentDetail;
    public final String chore;
    public final String choreDetail;
    public final String choreDue;
    public final String rule;
    public final String ruleDetail;

    public UnitExtras(long rentSen, String rentDetail, String chore, String choreDetail, String choreDue, String rule,
            String ruleDetail) {
        this.rentSen = rentSen;
        this.rentDetail = rentDetail;
        this.chore = chore;
        this.choreDetail = choreDetail;
        this.choreDue = choreDue;
        this.rule = rule;
        this.ruleDetail = ruleDetail;
    }
}
