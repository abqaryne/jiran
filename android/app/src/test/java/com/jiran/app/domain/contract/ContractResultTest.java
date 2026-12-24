package com.jiran.app.domain.contract;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/** E8.3: what the app may show from a checkContract answer (shape from docs/engineering/api-contracts.md). */
public final class ContractResultTest {

    private static Map<String, Object> flag(String level, String clause, String text) {
        Map<String, Object> flag = new HashMap<>();
        flag.put("level", level);
        flag.put("clause", clause);
        flag.put("text", text);
        return flag;
    }

    private static Map<String, Object> success(List<?> flags) {
        Map<String, Object> response = new HashMap<>();
        response.put("ok", true);
        response.put("checkId", "check1");
        response.put("summary", " A fictional sample agreement. ");
        response.put("flags", flags);
        response.put("aiGenerated", true);
        response.put("notLegalAdvice", true);
        return response;
    }

    private static Map<String, Object> failure(String reason) {
        Map<String, Object> response = new HashMap<>();
        response.put("ok", false);
        response.put("reason", reason);
        response.put("notLegalAdvice", true);
        return response;
    }

    private static List<Map<String, Object>> sampleFlags() {
        return Arrays.asList(
                flag("ok", "2. Tenancy length", "Twelve months."),
                flag("red_flag", "4. Advance rent", "Three months before moving in."),
                flag("check", "9. Repairs", "Who pays is not said."),
                flag("check", "11. Early exit", "Two months of rent."));
    }

    @Test
    public void readsASuccessfulCheck() {
        ContractResult.Outcome outcome = ContractResult.parse(success(sampleFlags()));
        assertNull(outcome.problem);
        ContractResult result = outcome.result;
        assertEquals("check1", result.checkId);
        assertEquals("A fictional sample agreement.", result.summary);
        assertEquals(4, result.flags.size());
        assertTrue(result.aiGenerated);
        assertFalse(result.isEmpty());
    }

    @Test
    public void countsEachLevel() {
        ContractResult result = ContractResult.parse(success(sampleFlags())).result;
        assertEquals(1, result.count(ContractFlag.Level.RED_FLAG));
        assertEquals(2, result.count(ContractFlag.Level.CHECK));
        assertEquals(1, result.count(ContractFlag.Level.OK));
    }

    @Test
    public void ordersRedFlagsThenChecksThenOkKeepingAgreementOrder() {
        List<ContractFlag> ordered = ContractResult.parse(success(sampleFlags())).result.ordered();
        assertEquals("4. Advance rent", ordered.get(0).clause);
        assertEquals("9. Repairs", ordered.get(1).clause);
        assertEquals("11. Early exit", ordered.get(2).clause);
        assertEquals("2. Tenancy length", ordered.get(3).clause);
    }

    @Test
    public void noFlagsIsTheEmptyStateNotAnError() {
        ContractResult.Outcome outcome = ContractResult.parse(success(Collections.emptyList()));
        assertNull(outcome.problem);
        assertTrue(outcome.result.isEmpty());
    }

    @Test
    public void refusesTheWholeResultWhenOneFlagHasAnUnknownLevel() {
        List<Map<String, Object>> flags = new ArrayList<>(sampleFlags());
        flags.add(flag("maybe", "12. Pets", "No pets."));
        ContractResult.Outcome outcome = ContractResult.parse(success(flags));
        assertNull(outcome.result);
        assertEquals(ContractProblem.UNCHECKED_OUTPUT, outcome.problem);
    }

    @Test
    public void refusesAFlagWithAnEmptyTextOrClause() {
        assertEquals(ContractProblem.UNCHECKED_OUTPUT, ContractResult.parse(success(Collections.singletonList(
                flag("ok", "1. Parties", "  ")))).problem);
        assertEquals(ContractProblem.UNCHECKED_OUTPUT, ContractResult.parse(success(Collections.singletonList(
                flag("ok", "", "Fine.")))).problem);
        assertEquals(ContractProblem.UNCHECKED_OUTPUT, ContractResult.parse(success(Collections.singletonList(
                "not a map"))).problem);
    }

    @Test
    public void refusesASuccessWithoutSummaryOrFlags() {
        Map<String, Object> noSummary = success(sampleFlags());
        noSummary.remove("summary");
        assertEquals(ContractProblem.UNCHECKED_OUTPUT, ContractResult.parse(noSummary).problem);
        Map<String, Object> noFlags = success(sampleFlags());
        noFlags.put("flags", "none");
        assertEquals(ContractProblem.UNCHECKED_OUTPUT, ContractResult.parse(noFlags).problem);
    }

    @Test
    public void mapsServerFailureReasons() {
        assertEquals(ContractProblem.NOT_A_SAMPLE, ContractResult.parse(failure("not-a-sample")).problem);
        assertEquals(ContractProblem.INVALID_INPUT, ContractResult.parse(failure("invalid-input")).problem);
        assertEquals(ContractProblem.UNCHECKED_OUTPUT, ContractResult.parse(failure("unchecked-output")).problem);
        assertEquals(ContractProblem.UNCHECKED_OUTPUT, ContractResult.parse(failure("bad-output")).problem);
        assertEquals(ContractProblem.UNCHECKED_OUTPUT, ContractResult.parse(failure("blocked")).problem);
        assertEquals(ContractProblem.UNAVAILABLE, ContractResult.parse(failure("quota")).problem);
        assertEquals(ContractProblem.UNAVAILABLE, ContractResult.parse(failure("timeout")).problem);
        assertEquals(ContractProblem.UNAVAILABLE, ContractResult.parse(failure("not-configured")).problem);
        assertEquals(ContractProblem.UNAVAILABLE, ContractResult.parse(failure("something-new")).problem);
    }

    @Test
    public void aMissingOrNonTrueOkIsAFailure() {
        assertEquals(ContractProblem.UNAVAILABLE, ContractResult.parse(null).problem);
        Map<String, Object> noOk = success(sampleFlags());
        noOk.put("ok", "true");
        assertNull(ContractResult.parse(noOk).result);
    }

    @Test
    public void aiGeneratedIsOnlyTrueWhenTheServerSaysSo() {
        Map<String, Object> response = success(sampleFlags());
        response.remove("aiGenerated");
        assertFalse(ContractResult.parse(response).result.aiGenerated);
    }

    @Test
    public void splitsClauseNumberAndHeading() {
        ContractFlag numbered = new ContractFlag(ContractFlag.Level.OK, "4. Deposit", "x");
        assertEquals("4", numbered.number());
        assertEquals("Deposit", numbered.heading());
        ContractFlag plain = new ContractFlag(ContractFlag.Level.OK, "Schedule A", "x");
        assertEquals("", plain.number());
        assertEquals("Schedule A", plain.heading());
    }
}
