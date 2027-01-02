package com.jiran.app.ui.unit;

/** The real House rules screen with the rules of {@link SampleHousehold}; no Firebase or Worker calls. */
public final class SampleHouseRulesActivity extends HouseRulesActivity {
    @Override Class<? extends HouseRulesViewModel> modelClass() { return Model.class; }

    public static final class Model extends HouseRulesViewModel {
        private final SampleHousehold sample = SampleHousehold.INSTANCE;

        public Model() { super(null, null); }

        @Override void watch(String id) {
            uid = sample.me;
            error = sample.home == null;
            if (!error) {
                members = sample.home.memberUids;
                active = "active".equals(sample.home.status);
                for (String member : members) {
                    if (!member.equals(uid)) { initials.put(member, SampleHousehold.initials(member)); }
                }
                snapshot = sample.rules;
                selected = Math.max(0, Math.min(selected, snapshot.rules.size() - 1));
            }
            changes.setValue(true);
        }

        @Override void write(String action, int index, String previous, String text) {
            switch (action) {
                case "add":
                    sample.rules = sample.rules.add(text);
                    selected = sample.rules.rules.size() - 1;
                    break;
                case "edit":
                    sample.rules = sample.rules.edit(index, text);
                    break;
                case "accept":
                    sample.rules = sample.rules.accept(index, uid);
                    break;
                case "remove":
                    sample.rules = sample.rules.remove(index);
                    break;
                default:
                    throw new IllegalArgumentException(action);
            }
            watch(null);
        }

        @Override void stop() { snapshot = null; }
    }
}
