package com.jiran.app.domain.contract;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One clause of a checked tenancy agreement (FR6.2). Names follow docs/engineering/schema.md 2.14:
 * {@code level} is red_flag, check or ok; {@code clause} is the number and heading as in the agreement
 * ("4. Deposit"); {@code text} is the plain-language summary of that clause.
 */
public final class ContractFlag {

    /** The mark on a clause. The order here is the order on the result screen: Red flag first. */
    public enum Level {
        RED_FLAG("red_flag"), CHECK("check"), OK("ok");

        public final String code;

        Level(String code) {
            this.code = code;
        }

        /** The level for a stored or returned code, or null when the code is unknown. */
        public static Level fromCode(Object code) {
            for (Level level : values()) {
                if (level.code.equals(code)) {
                    return level;
                }
            }
            return null;
        }
    }

    private static final Pattern NUMBERED = Pattern.compile("^(\\d{1,2})\\.\\s+(\\S.*)$");

    public final Level level;
    public final String clause;
    public final String text;

    public ContractFlag(Level level, String clause, String text) {
        this.level = level;
        this.clause = clause;
        this.text = text;
    }

    /** "4" for "4. Deposit"; empty when the clause has no leading number. */
    public String number() {
        Matcher match = NUMBERED.matcher(clause.trim());
        return match.matches() ? match.group(1) : "";
    }

    /** "Deposit" for "4. Deposit"; the whole clause text when it has no leading number. */
    public String heading() {
        Matcher match = NUMBERED.matcher(clause.trim());
        return match.matches() ? match.group(2).trim() : clause.trim();
    }
}
