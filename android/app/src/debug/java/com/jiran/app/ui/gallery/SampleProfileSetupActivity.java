package com.jiran.app.ui.gallery;

import com.jiran.app.data.ProfileRepository;
import com.jiran.app.ui.profile.ProfileSetupActivity;

/** Edit profile of the sample app; saves in memory. */
public final class SampleProfileSetupActivity extends ProfileSetupActivity {
    @Override protected ProfileRepository createRepository() { return SampleProfileRepository.INSTANCE; }
}
