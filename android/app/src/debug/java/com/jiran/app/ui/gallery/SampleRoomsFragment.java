package com.jiran.app.ui.gallery;

import com.jiran.app.data.RoomsRepository;
import com.jiran.app.ui.rooms.RoomsFragment;

/** E3.5 offline preview: the Rooms screen with fictional rooms. */
public final class SampleRoomsFragment extends RoomsFragment {
    @Override protected RoomsRepository createRepository() { return SampleSearch.INSTANCE; }

    @Override protected void openSearch() {
        getParentFragmentManager().beginTransaction().replace(android.R.id.content, new SamplePlainSearchFragment())
                .addToBackStack(null).commit();
    }
}
