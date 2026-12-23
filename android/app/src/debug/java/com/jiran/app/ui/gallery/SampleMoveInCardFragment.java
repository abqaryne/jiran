package com.jiran.app.ui.gallery;

import com.jiran.app.data.MoveInRepository;
import com.jiran.app.ui.movein.MoveInCardFragment;

/** The move-in card of the Messages preview; no Firebase calls. */
public final class SampleMoveInCardFragment extends MoveInCardFragment {
    @Override protected MoveInRepository createRepository() { return SampleMoveInRepository.INSTANCE; }
    @Override protected void openMoveIn() {
        requireActivity().getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, new SampleMoveInFragment()).addToBackStack(null).commit();
    }
}
