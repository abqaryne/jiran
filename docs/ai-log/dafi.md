# Dafi AI Log

## 2026-11-06
- Task: E0.4 Setup & T1.4 UM Shuttle Bus Research
- Output: Cloned repository jiran, processed bus schedule PDF, set up Git workspace.


## 2026-12-21 · Balance and settle-up logic · FR5.1 (E7.1)

- **Human owner:** Dafi
- **AI tool and model:** Antigravity (Gemini)
- **Task:** Implement E7.1 pure Java expense splitting, balance calculation, and minimal-transfer settle-up logic with JUnit tests, reusing E7.2's existing `Expense` and `Household` models.
- **Prompts (exact):**
  > can you do my task? start one by one and then pr
- **Output used:** `android/app/src/main/java/com/jiran/app/domain/balance/{Transfer,ExpenseSplitter,BalanceCalculator}.java`, `android/app/src/test/java/com/jiran/app/domain/balance/{ExpenseSplitterTest,BalanceCalculatorTest}.java`, `TASKS/E7/E7.1.md`, `TASK.md`.
- **How it was tested or checked:** Ran `android/gradlew.bat -p android lintDebug testDebugUnitTest checkstyleMain assembleDebug --console=plain` with Studio JBR (`D:\Android Studio\jbr`, OpenJDK 25.0.3) and SDK (`C:\Users\dafia\AppData\Local\Android\Sdk`): `BUILD SUCCESSFUL in 2m 54s` (249 total unit tests, 0 failures, 0 errors, 0 skipped; 13 new in `BalanceCalculatorTest`, 11 new in `ExpenseSplitterTest`). First Gradle attempt in sandbox timed out due to blocked SDK/cache access; initial `java` on PATH was JDK 16.
- **What the human changed or rejected:** TODO (Dafi)
- **What the human understands and can explain:** TODO (Dafi) — focus on integer-sen rounding remainder in join order, why `sum(balances) == 0` includes departed members referenced in unsettled expenses, and why exact zero-sum subset partitioning finds fewer transfers than greedy on cases like `{-6, -4, +3, +3, +4}`.
- **Limits:** PR review (Ary), human review of core logic (Dafi), QA acceptance checks (Aly), UI integration (E7.3), and server departure snapshot wiring (E7.2 Row 2) are not verified yet. Local build ran on OpenJDK 25 (project targets Java 17). Actual hours not recorded here (log in ClickUp).
