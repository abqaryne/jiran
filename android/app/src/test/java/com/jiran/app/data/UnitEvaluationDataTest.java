package com.jiran.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.jiran.app.domain.unit.EvaluationRules;
import com.jiran.app.domain.unit.UnitEvaluation;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

public class UnitEvaluationDataTest {
    private final AreaOption area = new AreaOption("sample_area", "Fictional area", 3.1, 101.6);
    private final UnitEvaluation unit = EvaluationRules.create("Fictional Building", "sample_area", 150000, 30000L, 1, 1, 1);

    @Test public void aDocumentReadsBackAsTheSameEvaluation() {
        Map<String, Object> data = UnitEvaluationData.create("e1", "me", EvaluationRules.pick(unit, 1, "me"), area);
        assertEquals("me", data.get("createdByUid"));
        assertTrue(data.containsKey("groupId"));
        assertNull(data.get("groupId"));
        assertEquals(3.1, data.get("lat"));
        UnitEvaluation read = UnitEvaluationData.from("e1", data);
        assertEquals("e1", read.id);
        assertEquals("sample_area", read.areaId);
        assertEquals(Long.valueOf(30000), read.depositSen);
        assertEquals("medium", read.roomOf("me").type);
        assertEquals(150000, EvaluationRules.totalSen(read));
    }

    @Test public void anEmptyDepositIsNotWrittenAsZero() {
        UnitEvaluation none = EvaluationRules.create("Fictional Building", "sample_area", 150000, null, 1, 0, 0);
        Map<String, Object> data = UnitEvaluationData.create("e1", "me", none, area);
        assertFalse(data.containsKey("depositSen"));
        assertNull(UnitEvaluationData.from("e1", data).depositSen);
    }

    @Test public void pricesThatDoNotAddUpAreNeverWritten() {
        assertThrows(IllegalArgumentException.class,
                () -> UnitEvaluationData.rooms(EvaluationRules.price(unit, 0, 1)));
    }

    @Test public void aBrokenDocumentIsRefused() {
        Map<String, Object> good = UnitEvaluationData.create("e1", "me", unit, area);
        for (String field : new String[] {"buildingName", "totalRentSen", "rooms"}) {
            Map<String, Object> broken = new HashMap<>(good);
            broken.remove(field);
            assertThrows(field, IllegalArgumentException.class, () -> UnitEvaluationData.from("e1", broken));
        }
        Map<String, Object> room = new HashMap<>();
        room.put("type", "penthouse");
        room.put("priceSen", 150000L);
        Map<String, Object> broken = new HashMap<>(good);
        broken.put("rooms", Collections.singletonList(room));
        assertThrows(IllegalArgumentException.class, () -> UnitEvaluationData.from("e1", broken));
        assertThrows(IllegalArgumentException.class, () -> UnitEvaluationData.from("e1", null));
    }
}
