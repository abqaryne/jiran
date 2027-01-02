package com.jiran.app.ui.gallery;

import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentFactory;
import com.jiran.app.data.ProfileRepository;
import com.jiran.app.data.SampleGroupRepository;
import com.jiran.app.ui.shell.ShellActivity;

/**
 * The "Jiran sample" launcher of debug builds (T3.1): the real screens and the real navigation, with fictional data in
 * memory instead of Firebase, so every flow can be clicked through and recorded without an account or a server.
 * {@link SampleScreens} swaps only the data source of a screen. Release builds do not contain this class.
 */
public final class SampleShellActivity extends ShellActivity {
    @Override protected void onCreate(Bundle state) {
        if (state == null) { SampleScreens.reset(); }
        SampleGroupRepository.showNote(false);
        getSupportFragmentManager().setFragmentFactory(new FragmentFactory() {
            @NonNull @Override public Fragment instantiate(@NonNull ClassLoader loader, @NonNull String name) {
                Fragment sample = SampleScreens.forScreen(name);
                return sample == null ? super.instantiate(loader, name) : sample;
            }
        });
        super.onCreate(state);
    }

    @Override protected void onDestroy() {
        SampleGroupRepository.showNote(true);
        super.onDestroy();
    }

    @Override protected ProfileRepository createProfileRepository() { return SampleProfileRepository.INSTANCE; }
}
