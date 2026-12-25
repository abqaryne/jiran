package com.jiran.app.ui.unit;

import static org.junit.Assert.assertTrue;

import com.jiran.app.data.WorkerUnitCommuteGateway;
import org.junit.Test;

public final class UnitCommuteWiringTest {
    /** The real app asked nobody and always said "not available yet" until 25 Dec 2026. */
    @Test
    public void theRealUnitTabAsksTheServer() {
        assertTrue(new UnitFragment().createCommuteGateway() instanceof WorkerUnitCommuteGateway);
    }
}
