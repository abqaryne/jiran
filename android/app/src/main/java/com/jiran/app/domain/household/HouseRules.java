package com.jiran.app.domain.household;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/** FR5.3 snapshot. Only current Household members count towards acceptance. */
public final class HouseRules {
    public static final int MAX_LENGTH = 200;
    public static final int MAX_RULES = 20;

    public static final class Rule {
        public final String text;
        public final List<String> acceptedBy;
        public final List<String> waitingFor;

        private Rule(String text, List<String> members, List<?> accepted) {
            this.text = clean(text);
            List<String> yes = new ArrayList<>();
            List<String> pending = new ArrayList<>();
            for (String member : members) {
                if (accepted.contains(member)) {
                    yes.add(member);
                } else {
                    pending.add(member);
                }
            }
            acceptedBy = Collections.unmodifiableList(yes);
            waitingFor = Collections.unmodifiableList(pending);
        }
    }

    private final List<String> members;
    public final List<Rule> rules;

    public HouseRules(List<String> members, List<Map<String, Object>> stored) {
        if (members.isEmpty() || new LinkedHashSet<>(members).size() != members.size()
                || stored.size() > MAX_RULES) {
            throw new IllegalArgumentException("Invalid Household");
        }
        for (String member : members) {
            if (member == null || member.trim().isEmpty()) {
                throw new IllegalArgumentException("Missing member");
            }
        }
        this.members = new ArrayList<>(members);
        List<Rule> parsed = new ArrayList<>();
        for (Map<String, Object> entry : stored) {
            if (!(entry.get("text") instanceof String text) || !(entry.get("acceptedBy") instanceof List<?> accepted)) {
                throw new IllegalArgumentException("Invalid rule");
            }
            parsed.add(new Rule(text, this.members, accepted));
        }
        rules = Collections.unmodifiableList(parsed);
    }

    private HouseRules(List<String> members, ArrayList<Rule> changed) {
        this.members = members;
        rules = Collections.unmodifiableList(changed);
    }

    private static String clean(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Enter a rule");
        }
        return value.trim();
    }

    private static String validate(String text) {
        String value = clean(text);
        if (value.codePointCount(0, value.length()) > MAX_LENGTH) {
            throw new IllegalArgumentException("Rule too long");
        }
        return value;
    }

    public HouseRules add(String text) {
        if (rules.size() >= MAX_RULES) {
            throw new IllegalStateException("Household rule limit reached");
        }
        ArrayList<Rule> copy = new ArrayList<>(rules);
        copy.add(new Rule(validate(text), members, Collections.emptyList()));
        return new HouseRules(members, copy);
    }

    public HouseRules edit(int index, String text) {
        if (rules.get(index).text.equals(validate(text))) {
            return this;
        }
        ArrayList<Rule> copy = new ArrayList<>(rules);
        copy.set(index, new Rule(text, members, Collections.emptyList()));
        return new HouseRules(members, copy);
    }

    public HouseRules accept(int index, String signedInUid) {
        if (!members.contains(signedInUid)) {
            throw new SecurityException("Household membership required");
        }
        Rule current = rules.get(index);
        if (current.acceptedBy.contains(signedInUid)) {
            return this;
        }
        List<String> accepted = new ArrayList<>(current.acceptedBy);
        accepted.add(signedInUid);
        ArrayList<Rule> copy = new ArrayList<>(rules);
        copy.set(index, new Rule(current.text, members, accepted));
        return new HouseRules(members, copy);
    }

    public HouseRules remove(int index) {
        ArrayList<Rule> copy = new ArrayList<>(rules);
        copy.remove(index);
        return new HouseRules(members, copy);
    }

    /** Return independent maps in the households.rules schema. */
    public List<Map<String, Object>> documents() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Rule rule : rules) {
            Map<String, Object> entry = new HashMap<>();
            entry.put("text", rule.text);
            entry.put("acceptedBy", new ArrayList<>(rule.acceptedBy));
            result.add(entry);
        }
        return result;
    }
}
