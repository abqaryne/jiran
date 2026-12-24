package com.jiran.app.data;

import com.jiran.app.domain.contract.ContractFile;
import com.jiran.app.domain.contract.ContractProblem;
import com.jiran.app.domain.contract.ContractResult;

/**
 * E8.3 private contract check (FR6.2, ADR-0005). The app sends the picked file to the Worker, which turns it
 * into text, runs checkContract (E8.2) and saves only the result in {@code contractChecks/{checkId}}
 * (docs/engineering/api-contracts.md). Results are read and deleted only by their uploader.
 */
public interface ContractCheckRepository {

    interface Callback<T> {
        void success(T value);

        void failure(ContractProblem problem);
    }

    /** Uploads the file and returns the checked result, or the problem. Never invents a result. */
    void check(ContractFile file, Callback<ContractResult> callback);

    /** Deletes the student's own result now (the file itself is never kept). An empty ID deletes nothing. */
    void delete(String checkId, Callback<Void> callback);
}
