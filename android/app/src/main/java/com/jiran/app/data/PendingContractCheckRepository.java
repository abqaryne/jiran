package com.jiran.app.data;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.jiran.app.domain.contract.ContractFile;
import com.jiran.app.domain.contract.ContractProblem;
import com.jiran.app.domain.contract.ContractResult;

/**
 * Stub until the Worker upload route exists (proposed to Aaron in PR #37, not built). {@link #check} answers
 * "not available right now", so the screen shows its error state and "Try again"; it never makes up a result.
 * {@link #delete} is real: Rules let only the uploader delete {@code contractChecks/{checkId}} (schema 2.14).
 * Replace {@link #check} with the Worker call when the route is merged.
 */
public final class PendingContractCheckRepository implements ContractCheckRepository {

    @Override
    public void check(ContractFile file, Callback<ContractResult> callback) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || !user.isEmailVerified()) {
            callback.failure(ContractProblem.SIGN_IN_REQUIRED);
            return;
        }
        callback.failure(ContractProblem.UNAVAILABLE);
    }

    @Override
    public void delete(String checkId, Callback<Void> callback) {
        if (checkId == null || checkId.isEmpty()) {
            callback.success(null);
            return;
        }
        if (!checkId.matches("[A-Za-z0-9_-]{1,128}")) {
            callback.failure(ContractProblem.INVALID_INPUT);
            return;
        }
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            callback.failure(ContractProblem.SIGN_IN_REQUIRED);
            return;
        }
        FirebaseFirestore.getInstance().collection("contractChecks").document(checkId).delete()
                .addOnSuccessListener(ignored -> callback.success(null))
                .addOnFailureListener(error -> callback.failure(ContractProblem.UNAVAILABLE));
    }
}
