package com.jiran.app.ui.unit;

import com.jiran.app.data.Chore;
import java.time.LocalDate;
import java.util.List;

/** The real Chores screen with the chores of {@link SampleHousehold}; no Firebase calls. */
public final class SampleChoresActivity extends ChoresActivity {
    @Override Class<? extends ChoresViewModel> modelClass() { return Model.class; }

    @Override void registerReminders() { }

    public static final class Model extends ChoresViewModel {
        private final SampleHousehold sample = SampleHousehold.INSTANCE;

        public Model() { super(SampleHousehold.INSTANCE.me); }

        /** False when Android restarted the app on this screen: the data in memory is gone. */
        @Override boolean signedIn() { return sample.home != null; }

        @Override void start(String id) { show(); }

        @Override void add(String task, String frequency, List<String> order, LocalDate due) {
            sample.add(task, frequency, order, due);
            show();
        }

        @Override void complete(Chore chore) {
            sample.complete(chore);
            show();
        }

        private void show() {
            home = sample.home;
            chores = sample.chores();
            for (String member : home.memberUids) { initials.put(member, SampleHousehold.initials(member)); }
            state.setValue(State.READY);
        }
    }
}
