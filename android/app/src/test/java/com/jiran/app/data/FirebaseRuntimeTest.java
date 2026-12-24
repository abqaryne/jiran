package com.jiran.app.data;

import static org.junit.Assert.assertNotNull;

import org.junit.Test;

/**
 * Firestore and Auth crash at the first call when the build picks the plain JVM edition of DataStore instead of the
 * Android one, which happened with {@code enableKotlin = false}. The build and every other test still passed.
 */
public final class FirebaseRuntimeTest {
    @Test public void theAndroidEditionOfDataStoreIsInTheApp() throws Exception {
        assertNotNull(Class.forName("androidx.datastore.preferences.PreferenceDataStoreDelegateKt", false,
                getClass().getClassLoader()));
    }
}
