package com.jiran.app.domain.contract;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * A checked agreement (FR6.2), read from the checkContract result or a stored {@code contractChecks}
 * document. The app never changes a level or a summary; it only checks the shape and orders the clauses.
 *
 * <p>Needs human review (Ilham): {@link #parse} decides what may be shown. A result with any malformed
 * flag is refused as a whole, so a half-checked agreement is never shown (same rule as E8.2 on the server).
 */
public final class ContractResult {

    /** Either a result or a problem, never both. */
    public static final class Outcome {
        public final ContractResult result;
        public final ContractProblem problem;

        private Outcome(ContractResult result, ContractProblem problem) {
            this.result = result;
            this.problem = problem;
        }

        static Outcome of(ContractResult result) {
            return new Outcome(result, null);
        }

        static Outcome failed(ContractProblem problem) {
            return new Outcome(null, problem);
        }
    }

    public final String checkId;
    public final String summary;
    /** In the order the server returned them (agreement order). */
    public final List<ContractFlag> flags;
    public final boolean aiGenerated;

    public ContractResult(String checkId, String summary, List<ContractFlag> flags, boolean aiGenerated) {
        this.checkId = checkId;
        this.summary = summary;
        this.flags = Collections.unmodifiableList(new ArrayList<>(flags));
        this.aiGenerated = aiGenerated;
    }

    /** No clause was found: the empty state, not an error. */
    public boolean isEmpty() {
        return flags.isEmpty();
    }

    /** How many clauses carry this level, for the summary badges ("1 Red flag"). */
    public int count(ContractFlag.Level level) {
        int count = 0;
        for (ContractFlag flag : flags) {
            if (flag.level == level) {
                count++;
            }
        }
        return count;
    }

    /**
     * Red flags first, then Check, then OK, as in the Figma frame "Contract check · Result" (31:588).
     * Within one level the agreement order is kept.
     */
    public List<ContractFlag> ordered() {
        List<ContractFlag> ordered = new ArrayList<>(flags.size());
        for (ContractFlag.Level level : ContractFlag.Level.values()) {
            for (ContractFlag flag : flags) {
                if (flag.level == level) {
                    ordered.add(flag);
                }
            }
        }
        return ordered;
    }

    /**
     * Reads {@code {ok, reason, checkId, summary, flags:[{level, clause, text}], aiGenerated}}.
     * Success needs {@code ok == true}, a string summary and a list of flags whose every entry has a known
     * level and a non-empty clause and text. Anything else is a problem; nothing is filled in.
     */
    public static Outcome parse(Map<String, ?> response) {
        if (response == null) {
            return Outcome.failed(ContractProblem.UNAVAILABLE);
        }
        if (!Boolean.TRUE.equals(response.get("ok"))) {
            return Outcome.failed(ContractProblem.fromReason(response.get("reason")));
        }
        Object summary = response.get("summary");
        Object rawFlags = response.get("flags");
        if (!(summary instanceof String) || !(rawFlags instanceof List)) {
            return Outcome.failed(ContractProblem.UNCHECKED_OUTPUT);
        }
        List<ContractFlag> flags = new ArrayList<>();
        for (Object item : (List<?>) rawFlags) {
            ContractFlag flag = flag(item);
            if (flag == null) {
                return Outcome.failed(ContractProblem.UNCHECKED_OUTPUT);
            }
            flags.add(flag);
        }
        Object checkId = response.get("checkId");
        return Outcome.of(new ContractResult(checkId instanceof String ? (String) checkId : "",
                ((String) summary).trim(), flags, Boolean.TRUE.equals(response.get("aiGenerated"))));
    }

    private static ContractFlag flag(Object item) {
        if (!(item instanceof Map)) {
            return null;
        }
        Map<?, ?> map = (Map<?, ?>) item;
        ContractFlag.Level level = ContractFlag.Level.fromCode(map.get("level"));
        Object clause = map.get("clause");
        Object text = map.get("text");
        if (level == null || !(clause instanceof String) || !(text instanceof String)
                || ((String) clause).trim().isEmpty() || ((String) text).trim().isEmpty()) {
            return null;
        }
        return new ContractFlag(level, ((String) clause).trim(), ((String) text).trim());
    }
}
