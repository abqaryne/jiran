package com.jiran.app.data;

import com.jiran.app.domain.match.MatchCandidate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** E6.4: the signed-in student's Matches ({@code matches/{uidA_uidB}}) and their own side of each one. */
public interface MatchListRepository {
    enum Problem { SIGN_IN_REQUIRED, NETWORK, DENIED, CHANGED }

    interface Callback<T> {
        void success(T value);
        void failure(Problem problem);
    }

    final class Loaded {
        /** The student's own faculty, for the Same faculty filter; may be empty. */
        public final String myFaculty;
        public final List<MatchCandidate> matches;

        public Loaded(String myFaculty, List<MatchCandidate> matches) {
            this.myFaculty = myFaculty == null ? "" : myFaculty;
            this.matches = Collections.unmodifiableList(new ArrayList<>(matches));
        }
    }

    void load(Callback<Loaded> callback);

    /** Connect: my side becomes "requested" with the message (FR3.3, same request flow as E5.1). */
    void connect(MatchCandidate match, String message, Callback<Void> callback);

    /** Pass on an open Match, or withdraw my pending request: my side becomes "rejected". */
    void pass(MatchCandidate match, Callback<Void> callback);
}
