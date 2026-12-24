package com.jiran.app.ui.gallery;

import com.jiran.app.data.AiReportRepository;
import com.jiran.app.data.ContractCheckRepository;
import com.jiran.app.ui.contract.ContractResultFragment;

/** Contract check result with the in-memory repository; leaving the flow closes the preview. */
public final class SampleContractResultFragment extends ContractResultFragment {
    @Override protected ContractCheckRepository createRepository() { return SampleContractCheckRepository.INSTANCE; }

    @Override protected AiReportRepository createReportRepository() { return SampleAiReportRepository.INSTANCE; }

    @Override protected void leaveFlow() { requireActivity().finish(); }
}
