package com.jiran.app.data;

import com.jiran.app.domain.request.ConnectionRequest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** FR3.3 Requests inbox: received and sent Connection requests of the signed-in student. */
public interface RequestsRepository {
    enum Problem { SIGN_IN_REQUIRED, NETWORK, DENIED, CHANGED }

    interface Callback<T> {
        void success(T value);
        void failure(Problem problem);
    }

    final class Inbox {
        public final List<ConnectionRequest> received;
        public final List<ConnectionRequest> sent;

        public Inbox(List<ConnectionRequest> received, List<ConnectionRequest> sent) {
            this.received = Collections.unmodifiableList(new ArrayList<>(received));
            this.sent = Collections.unmodifiableList(new ArrayList<>(sent));
        }
    }

    void load(Callback<Inbox> callback);

    /** Accept or decline a received pending request. A request from a Match and one to a Host share this path. */
    void decide(ConnectionRequest request, boolean accept, Callback<Void> callback);
}
