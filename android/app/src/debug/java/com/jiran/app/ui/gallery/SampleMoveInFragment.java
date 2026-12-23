package com.jiran.app.ui.gallery;

import com.jiran.app.data.MoveInRepository;
import com.jiran.app.ui.movein.MoveInFragment;

/** Confirm move-in with a fictional Room; no Firebase calls. */
public final class SampleMoveInFragment extends MoveInFragment {
    @Override protected MoveInRepository createRepository() { return SampleMoveInRepository.INSTANCE; }
    @Override protected void closeScreen() { requireActivity().getOnBackPressedDispatcher().onBackPressed(); }
    @Override protected void openUnitTab() { closeScreen(); }
}
