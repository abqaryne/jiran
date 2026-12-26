package com.jiran.app.data;

import static org.junit.Assert.assertEquals;

import java.util.Map;
import org.junit.Test;

public final class WorkerNotifierTest {
    @Test
    public void sendsOnlyWhereTheStepIsStored() {
        assertEquals(Map.of("source", "listingRequest", "id", "l1_student"),
                WorkerNotifier.body("listingRequest", "l1_student", null));
        assertEquals(Map.of("source", "message", "id", "amy_ben", "messageId", "m1"),
                WorkerNotifier.body("message", "amy_ben", "m1"));
    }
}
