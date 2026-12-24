package com.jiran.app.ui.gallery;

import com.jiran.app.data.ContractCheckRepository;
import com.jiran.app.domain.contract.ContractFile;
import com.jiran.app.ui.contract.ContractResultFragment;
import com.jiran.app.ui.contract.ContractUploadFragment;

/** Contract check upload with the in-memory repository and the shared agreement drawn in Figma 31:562. */
public final class SampleContractUploadFragment extends ContractUploadFragment {
    @Override protected ContractCheckRepository createRepository() { return SampleContractCheckRepository.INSTANCE; }

    @Override protected ContractFile sharedFile() {
        if (!ContractCheckPreviewActivity.sharesFile(getArguments())) { return null; }
        return sampleFile();
    }

    /** File name, size and pages as drawn in Figma; a fictional sample, not a real agreement. */
    static ContractFile sampleFile() {
        return new ContractFile("sample://agreement", "Tenancy_Agreement_Pantai_Dalam.pdf", "application/pdf",
                2_100_000L, 9);
    }

    @Override protected void openResult() {
        ContractResultFragment result = new SampleContractResultFragment();
        result.setArguments(getArguments());
        getParentFragmentManager().beginTransaction().replace(android.R.id.content, result)
                .addToBackStack(null).commit();
    }
}
