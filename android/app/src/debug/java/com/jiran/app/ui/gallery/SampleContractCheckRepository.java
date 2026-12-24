package com.jiran.app.ui.gallery;

import android.os.Handler;
import android.os.Looper;
import com.jiran.app.data.ContractCheckRepository;
import com.jiran.app.domain.contract.ContractFile;
import com.jiran.app.domain.contract.ContractFlag;
import com.jiran.app.domain.contract.ContractProblem;
import com.jiran.app.domain.contract.ContractResult;
import java.util.Arrays;
import java.util.Collections;

/**
 * E8.3 offline preview only (debug build). No upload, no AI, no Firebase. The "result" scenario shows the
 * fictional clauses drawn in the Figma frame "Contract check · Result" (31:588) so the screen can be compared with
 * it; it is design sample text, not an AI answer. Other scenarios show the empty and error states.
 */
final class SampleContractCheckRepository implements ContractCheckRepository {

    /** Which answer the preview gives. */
    enum Scenario { RESULT, EMPTY, UNAVAILABLE, NOT_A_SAMPLE, LOADING }

    static final SampleContractCheckRepository INSTANCE = new SampleContractCheckRepository();

    /** Long enough to see the loading skeleton. */
    private static final long DELAY_MS = 1500;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Scenario scenario = Scenario.RESULT;

    void use(Scenario value) {
        scenario = value;
    }

    @Override
    public void check(ContractFile file, Callback<ContractResult> callback) {
        if (scenario == Scenario.LOADING) {
            return;
        }
        main.postDelayed(() -> {
            switch (scenario) {
                case EMPTY:
                    callback.success(new ContractResult("sample-empty", "", Collections.emptyList(), true));
                    break;
                case UNAVAILABLE:
                    callback.failure(ContractProblem.UNAVAILABLE);
                    break;
                case NOT_A_SAMPLE:
                    callback.failure(ContractProblem.NOT_A_SAMPLE);
                    break;
                case RESULT:
                default:
                    callback.success(figmaSample());
                    break;
            }
        }, DELAY_MS);
    }

    @Override
    public void delete(String checkId, Callback<Void> callback) {
        main.postDelayed(() -> callback.success(null), DELAY_MS / 3);
    }

    /** The clauses as drawn in Figma 31:588 (agreement order: 2, 4, 9, 11; the screen orders by level). */
    private static ContractResult figmaSample() {
        return new ContractResult("sample-check", "", Arrays.asList(
                new ContractFlag(ContractFlag.Level.OK, "2. Tenancy length",
                        "12 months, ends after the semester. Standard."),
                new ContractFlag(ContractFlag.Level.RED_FLAG, "4. Advance rent",
                        "Three months' rent before moving in, on top of the deposit. Ask to reduce it to one month."),
                new ContractFlag(ContractFlag.Level.CHECK, "9. Repairs",
                        "Does not say who pays for air-con repairs. Confirm it in writing."),
                new ContractFlag(ContractFlag.Level.CHECK, "11. Early exit",
                        "Leaving early costs two months of rent. Ask if a replacement tenant is allowed.")), true);
    }
}
