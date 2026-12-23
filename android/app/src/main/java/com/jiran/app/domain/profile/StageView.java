package com.jiran.app.domain.profile;

/**
 * E10.1 "Preview as": what another student can see of a profile at each stage (PRD section 5). This mirrors
 * backend/firestore.rules, which decide; change both together.
 */
public final class StageView {
    public enum Stage { MATCH, REQUEST, CONNECTION, HOUSEHOLD }

    public enum Item { INITIALS, STUDY, TAGS, FIRST_NAME, UNIT_ADDRESS, PHONE, BUDGET, PHOTO }

    private StageView() { }

    public static boolean shown(Stage stage, Item item, OwnProfile profile) {
        boolean connected = stage == Stage.CONNECTION || stage == Stage.HOUSEHOLD;
        switch (item) {
            case INITIALS:
            case STUDY:
            case TAGS:
                return true;
            case FIRST_NAME:
            case UNIT_ADDRESS:
                return connected;
            case PHONE:
                // The Rules let housemates read a saved number whatever the switch says.
                return !profile.phone.isEmpty()
                        && (stage == Stage.HOUSEHOLD || stage == Stage.CONNECTION && profile.phoneShared);
            default:
                // Nobody else can read the budget, and the app stores no profile photo yet.
                return false;
        }
    }
}
