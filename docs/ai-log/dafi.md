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


## 2026-12-21 · Expenses and balances screens (Unit tab) · FR5.1 (E7.3)

- **Human owner:** Dafi
- **AI tool and model:** Antigravity (Gemini)
- **Task:** Build the E7.3 Unit tab UI (Money section, Add expense sheet, Balances & settle up sheet, Create Household sheet, loading/empty/error/closed/no-Household states) on top of E7.1 and E7.2 Row 1, with unit tests for `MoneyFormat` and `UnitViewModel`.
- **Prompts (exact):**
  > Okay, do the next task and pr
  > continue and pr ya
- **Output used:** `MoneyFormat.java`, `UnitDataSource.java`, `FirestoreUnitDataSource.java`, `UnitViewModel.java`, `UnitFragment.java`, `AddExpenseSheet.java`, `BalancesSheet.java`, `CreateHouseholdSheet.java`, `fragment_unit.xml`, `item_expense.xml`, `item_balance_row.xml`, `sheet_add_expense.xml`, `sheet_balances.xml`, `sheet_create_household.xml`, `strings_unit.xml`, `MoneyFormatTest.java`, `UnitViewModelTest.java`, `TASKS/E7/E7.3.md`, `TASK.md`.
- **How it was tested or checked:** Ran `android/gradlew.bat -p android --no-daemon lintDebug testDebugUnitTest checkstyleMain assembleDebug --console=plain` with Studio JBR (`D:\Android Studio\jbr`, OpenJDK 25.0.3) and SDK (`C:\Users\dafia\AppData\Local\Android\Sdk`): `BUILD SUCCESSFUL in 1m 2s` (53 tasks executed; 259 total unit tests, 0 failures, 0 errors, 0 skipped; 2 new in `MoneyFormatTest`, 8 new in `UnitViewModelTest`). Earlier runs caught an unescaped `%` in `strings_unit.xml` (`add_expense_custom_hint_percent`, fixed to `%%`) and OneDrive file locks under `android/app/build/intermediates/` (resolved by removing `android/app/build` before running `--no-daemon`).
- **What the human changed or rejected:** TODO (Dafi)
- **What the human understands and can explain:** TODO (Dafi) — review how `UnitViewModel` delegates all arithmetic to E7.1 (`ExpenseSplitter` and `BalanceCalculator`), how `MoneyFormat.memberLabel` hides personal data for `occupant_*` entries, and how `UnitFragment` handles loading, empty, error, closed, and no-Household states.
- **Limits:** Stacked on `feature/e7.1-balance-logic` (PR #31). Not verified: emulator/device walkthrough, Figma side-by-side screenshots, TalkBack/200% font scale, live Firestore integration, invite code redemption (E7.2 Row 2), edit-expense form, automatic Room price prefill (E5.3/E7.2 Row 2), Ary's Unit commute guide subtask, and Aly's QA acceptance checks. Local build ran on OpenJDK 25 (project targets Java 17). Actual hours not recorded here (log in ClickUp).


## 2026-12-22 · Move out flow and Host hand-over · FR5.1 (E7.4)

- **Human owner:** Dafi
- **AI tool and model:** Antigravity (Gemini)
- **Task:** Implement E7.4 move-out policy (`planMoveOut`, `validateRoomPriceUpdate`), `MoveOutSheet` UI, last-member `closeHousehold` wiring in `UnitViewModel`, and JUnit tests.
- **Prompts (exact):**
  > do my next task and pr
  > continue and pr
- **Output used:** `MoveOutPolicy.java`, `MoveOutPolicyTest.java`, `MoveOutSheet.java`, `sheet_move_out.xml`, updates to `UnitDataSource.java`, `FirestoreUnitDataSource.java`, `UnitViewModel.java`, `UnitFragment.java`, `fragment_unit.xml`, `strings_unit.xml`, `UnitViewModelTest.java`, `TASKS/E7/E7.4.md`, `TASK.md`.
- **How it was tested or checked:** Ran `android/gradlew.bat -p android --no-daemon lintDebug testDebugUnitTest checkstyleMain assembleDebug --console=plain` with Studio JBR (`D:\Android Studio\jbr`, OpenJDK 25.0.3) and SDK (`C:\Users\dafia\AppData\Local\Android\Sdk`) after wiping stale `android/app/build`: `BUILD SUCCESSFUL in 1m 7s` (53 tasks executed; 268 total unit tests, 0 failures, 0 errors, 0 skipped; 7 new in `MoveOutPolicyTest`, 2 new in `UnitViewModelTest`). Earlier runs hit stale `mergeDebugResources` cache under OneDrive sync; fixed by removing `android/app/build`.
- **What the human changed or rejected:** TODO (Dafi)
- **What the human understands and can explain:** TODO (Dafi) — review `MoveOutPolicy.planMoveOut` (4 actions: `MEMBER_LEAVES`, `HANDOVER_HOST`, `CLOSE_LISTING_AND_STAY`, `CLOSE_HOUSEHOLD`) and `validateRoomPriceUpdate` (vacant price limit within Unit rent and member acceptance check for other rooms).
- **Limits:** Stacked on `feature/e7.3-expenses-ui`. Not verified: emulator/device walkthrough, Figma side-by-side screenshots, server-side roster removal / Room vacancy / Listing closure / `balanceHistory/{uid}` persistence (E7.2 Row 2), and Aly's QA acceptance checks. Local build ran on OpenJDK 25 (project targets Java 17). Actual hours not recorded here (log in ClickUp).

- **Review fixes (2026-12-23):** Removed developer text and sheet auto-dismiss when multi-member move-out is unavailable, replaced raw exception messages in `UnitViewModel` with plain student-facing messages, and removed automatic Host successor pre-selection in `MoveOutSheet`. Re-ran Android checks (`BUILD SUCCESSFUL in 1m 19s`).

## 2026-12-22 · Household Group conversion, invite code redemption, and leave snapshot · FR5.1 (E7.2 Row 2)

- **Human owner:** Dafi
- **AI tool and model:** Antigravity (Gemini)
- **Task:** Implement Dafi's Row 2 of E7.2: `createHouseholdFromGroup`, `redeemInviteCode`, and `leaveHousehold` (with E7.1 `balanceHistory/{uid}` snapshot) in `backend/worker/household-lifecycle.js`, Jest tests, and Android `InviteCodePolicy` + `JoinHouseholdSheet`.
- **Prompts (exact):**
  > okay, do the next task and pr
- **Output used:** `backend/worker/household-lifecycle.js`, `backend/functions/test/household-lifecycle.test.js`, `InviteCodePolicy.java`, `InviteCodePolicyTest.java`, `JoinHouseholdSheet.java`, `sheet_join_household.xml`, updates to `UnitDataSource.java`, `FirestoreUnitDataSource.java`, `UnitViewModel.java`, `UnitFragment.java`, `strings_unit.xml`, `UnitViewModelTest.java`, `TASKS/E7/E7.2.md`.
- **How it was tested or checked:** Ran `android/gradlew.bat -p android --no-daemon lintDebug testDebugUnitTest checkstyleMain assembleDebug --console=plain` with Studio JBR (`D:\Android Studio\jbr`, OpenJDK 25.0.3): `BUILD SUCCESSFUL in 1m 14s` (53 tasks executed; `InviteCodePolicyTest` 2/2 passed, `UnitViewModelTest` 11/11 passed). `npm test` in `backend/functions` could not run locally because Node.js/npm is not installed on this machine (runs in GitHub CI).
- **What the human changed or rejected:** TODO (Dafi)
- **What the human understands and can explain:** TODO (Dafi) — review `createHouseholdFromGroup` (atomic membership checks across all 2–8 members + dissolving Group), `redeemInviteCode` (7-day TTL, ambiguity check, max 8 members), and `leaveHousehold` (E7.1 balance snapshot + Host handover / Listing closure / last-member closure).
- **Limits:** Stacked on `feature/e7.4-move-out`. Not verified locally: `npm test` (Node.js/npm absent locally), Worker HTTP route wiring, admin OAuth token injection (Aaron), live Firestore emulator / production deployment, and Aly's QA acceptance checks. Actual hours not recorded here (log in ClickUp).

- **Review fixes (2026-12-23):** Removed developer text from `FirestoreUnitDataSource.redeemInviteCode`, cleared `hostUid` (`null`) in `leaveHousehold` when a Host leaves with no successor, passed `expectedUpdateTime` to `commitJoinHousehold` with a concurrent-join Jest test (`memberUids` <= 8, no overwrite), and documented invite-code regeneration after 7 days as unfinished in `TASKS/E7/E7.2.md`.

## 2026-12-22 · UM shuttle timetable and commute estimates · T1.4 (FR4.1–FR4.3 supporting)

- **Human owner:** Dafi
- **AI tool and model:** Antigravity (Gemini)
- **Task:** Transcribe the official UM JPPHB shuttle bus schedule PDF (Routes A, B, B1, C, C1, D, E) and route diagram into `docs/research/um-shuttle-timetable.md` and `docs/research/um-shuttle-seed.json`, add 4 example route estimates, and update `ASSUMPTIONS.md` #5.
- **Prompts (exact):**
  > okay, do next task, btw this is the um bus informations
- **Output used:** `docs/research/um-shuttle-timetable.md`, `docs/research/um-shuttle-seed.json`, `docs/product/ASSUMPTIONS.md`, `TASKS/T1/T1.4.md`, `TASK.md`.
- **How it was tested or checked:** Verified JSON syntax of `um-shuttle-seed.json` and cross-checked all departure/arrival times, stops, exclusions, and JPPHB contact details against the supplied 3-page PDF and route diagram.
- **What the human changed or rejected:** TODO (Dafi)
- **What the human understands and can explain:** TODO (Dafi) — review the off-campus routes (C for Pantai Permai/Bangsar South excluding Kondo Rakyat & Pantai Hill Park; D for International House/13 RC; E for KK9), Mon–Fri 12:30–14:30 break, and why shuttle fare/parking remain unverified until confirmed by UM.
- **Limits:** Shuttle fare/free status and UM parking fee (#4) are not printed on the schedule and remain unverified. Route 13 appears on the route diagram without timetable times in the 3-page PDF. Aaron's transit seed integration and Aly's QA acceptance checks are not verified. Actual hours not recorded here (log in ClickUp).


## 2026-12-22 · Verify assumed numbers (#4, #5, #8 PDPA retention) · T1.3

- **Human owner:** Dafi
- **AI tool and model:** Antigravity (Gemini)
- **Task:** Update `docs/product/ASSUMPTIONS.md` and `TASKS/T1/T1.3.md` for Dafi's assigned rows (#4 car parking, #5 UM shuttle timetable, and #8 PDPA 2010 Retention Principle reasoning aligned with `docs/engineering/schema.md` §3).
- **Prompts (exact):**
  > okay, do next task and pr
- **Output used:** `docs/product/ASSUMPTIONS.md`, `TASKS/T1/T1.3.md`.
- **How it was tested or checked:** Cross-checked `ASSUMPTIONS.md` rows #4, #5, and #8 against `docs/research/commute-input-evidence.md`, `docs/research/um-shuttle-timetable.md`, and `docs/engineering/schema.md` §3.
- **What the human changed or rejected:** TODO (Dafi)
- **What the human understands and can explain:** TODO (Dafi) — review the PDPA 2010 Retention Principle (s.10) justification for each retention window (30d contract checks, 6m closed Households, 90d unattached Evaluations, 30d Listings, 30d ended Chats) and why UM parking/shuttle fares stay marked unverified.
- **Limits:** UM student parking tariff (#4), UM shuttle fare/free status (#5), and lecturer sign-off on PDPA retention periods (#8) remain unverified. Teammates' rows (#1, #3, #6, #9, #10, #11) and Aly's QA acceptance checks are not verified here. Actual hours not recorded here (log in ClickUp).


## 2026-12-22 · Requirements freeze proposal · T1.5

- **Human owner:** Dafi
- **AI tool and model:** Antigravity (Gemini)
- **Task:** Draft `ADR-0013` (Requirements freeze: P0, P1, P2, and dropped items) and update `TASKS/T1/T1.5.md` and `TASK.md` to `inreview` for Ary's sign-off.
- **Prompts (exact):**
  > okay, do next task and pr
- **Output used:** `ADR.md` (`ADR-0013`), `TASKS/T1/T1.5.md`, `TASK.md`.
- **How it was tested or checked:** Cross-checked P0/P1/P2 scope and settled/dropped decisions against `docs/product/PRD.md`, `ADR-0006`, `ADR-0010`, and `TASKS/E9/E9.4.md`.
- **What the human changed or rejected:** TODO (Dafi)
- **What the human understands and can explain:** TODO (Dafi) — review the P0 vs P1 vs P2 cut-off and why `ADR-0013` stays `Proposed` until Ary confirms it.
- **Limits:** Ary's sign-off on `ADR-0013`, `T1.2` survey analysis, postgraduate email domain confirmation, and Aly's QA acceptance checks are not verified. Actual hours not recorded here (log in ClickUp).

- **Review update (2026-12-24):** Merged `origin/main` through PR #48/#50 into `feature/t1.5-requirements-freeze`, updated `ADR-0013` (`Accepted`) per Ary's PR #51 review so all P1 work (including `E7.5` Chores and `E7.6` House rules) stays in scope and only P2 moves to future work.

## 2026-12-25 - E7.2 / E7.3 / E7.4 / E5.3: Wire Household join, leave, move-in auto-creation, room-price split, and non-account occupants

- **Human owner:** Dafi (Dafisya)
- **Tool and model:** Antigravity (Gemini 3.1 Pro / Claude-assisted coding session)
- **Task:** Complete the 5 remaining P0 `FR5.1` Household & expense gaps on `feature/e7-fr51-household-flows`:
  1. Server + Android join by invite code (`POST /households/join`)
  2. Server + Android move-out with remaining housemates and Host handover (`POST /households/{id}/leave`)
  3. Automatic Household creation/join when a tenant confirms move-in (`POST /households/from-move-in` + `FirestoreMoveInRepository.confirm`)
  4. Rent split by Room price in `AddExpenseSheet` (`SplitMode.ROOM_PRICE` via `ExpenseSplitter.splitByRoomPrice`)
  5. Non-account occupants (`occupant_<room>`) in `AddExpenseSheet` splits and `firestore.rules` (`validSplit`)
- **Prompts (concise summary):**
  - "try to check this part and fix if there is problem" (with Ary's checklist of the 5 remaining P0 FR5.1 Household items)
- **Output used:**
  - `backend/worker/household-lifecycle.js`, `backend/worker/household-api.js`, `backend/worker/index.mjs`, `backend/functions/test/household-lifecycle.test.js`, `backend/firestore.rules`
  - `android/app/src/main/java/com/jiran/app/data/WorkerHouseholdGateway.java`, `android/app/src/main/java/com/jiran/app/data/FirestoreMoveInRepository.java`
  - `android/app/src/main/java/com/jiran/app/ui/unit/UnitDataSource.java`, `android/app/src/main/java/com/jiran/app/ui/unit/FirestoreUnitDataSource.java`, `android/app/src/main/java/com/jiran/app/ui/unit/UnitViewModel.java`, `android/app/src/main/java/com/jiran/app/ui/unit/AddExpenseSheet.java`
  - `android/app/src/main/res/layout/sheet_add_expense.xml`, `android/app/src/main/res/values/strings_unit.xml`
  - `android/app/src/test/java/com/jiran/app/ui/unit/UnitViewModelTest.java`
  - `TASKS/E7/E7.2.md`, `TASKS/E7/E7.4.md`
- **How it was tested / checked:**
  - `android/gradlew.bat -p android --no-daemon --init-script ... lintDebug testDebugUnitTest checkstyleMain assembleDebug --console=plain`: `checkstyleMain`, `testDebugUnitTest`, `assembleDebug`, and `lintAnalyzeDebug` passed; `lintAnalyzeDebugUnitTest` and `lintAnalyzeDebugAndroidTest` failed on pre-existing OneDrive cloud placeholder `ArchivedChoreTest.java` (`The cloud operation is invalid`).
  - `git diff --check`: passed with no whitespace errors.
  - `backend/functions` (`npm test`) and Firebase Emulator / live Worker routes: `not verified` locally (Node.js/npm not installed on this Windows machine; runs in GitHub Actions CI).
- **What the human changed:** TODO (Dafi)
- **What the human understands:** TODO (Dafi)
- **Limits:** Worker HTTP routes and `firestore.rules` `occupant_*` split rule were not executed against a live Firebase Emulator or `npm test` locally; verify in CI / emulator before merge.
- **Review update (2026-12-25):** Addressed Ary's review on PR #118:
  - Fixed `backend/worker/household-api.js` helper calls (`firebaseGateway(request, env)`, `jsonBody(request, 16384)`, `json(value, status)`, `createAdminTokens({fetchImpl})`, `tokens.get(env)`) and verified ID tokens via `createTokenVerifier` / `readEmulatorToken` like `house-rules.js`.
  - Fixed `commitLeaveHousehold` to use `expectedUpdateTime` from the initial `households` read and vacate the leaving member's Room (`status: 'vacant'`, clearing `occupiedByUid` and `movedInAt`).
  - Added atomic `listings/{listingId}.activeHouseholdId` + `currentDocument.updateTime` guard in `commitCreateHousehold` so concurrent move-ins cannot create two Households for one Listing.
  - Updated `FirestoreMoveInRepository.confirm` so a Household-step failure does not surface a move-in error after `movedInAt` is committed.
  - Excluded non-Household account-holding occupants from `UnitViewModel.expenseParticipants()` and `roomPricesByUid()`.
  - Added expense editing (`AddExpenseSheet.forExpense`, `UnitViewModel.editExpense`) and expired invite-code renewal (`POST /households/{id}/invite-code`, `UnitViewModel.renewInviteCode`, `HouseholdSettingsFragment`), plus Jest tests in `backend/functions/test/household-api.test.js` and `household-lifecycle.test.js`. Re-ran `checkstyleMain`, `testDebugUnitTest`, `assembleDebug`, and `lintAnalyzeDebug` (`BUILD SUCCESSFUL`).
- **Emulator & CI follow-up (2026-12-26):**
  - Added `aud`, `iss`, `iat`, `auth_time`, and future `exp` claims to `emulatorToken` in `backend/functions/test/household-api.test.js` so `readEmulatorToken` passes in CI.
  - Updated `backend/firestore.rules` and `docs/engineering/schema.md` for `inviteCodeCreatedAt`, `hostUid: null` (when Host leaves with no successor), and server-only `listings.activeHouseholdId`, with emulator checks added to `backend/scripts/household-rules-smoke.cjs`.
  - Added server-side retry in `createOrJoinHouseholdFromMoveIn` on concurrent move-in conflict and Unit-tab recovery (`UnitDataSource.recoverConfirmedMoveIn`, `FirestoreUnitDataSource`, `UnitViewModel.load`, `UnitViewModelTest`). Re-ran `checkstyleMain`, `testDebugUnitTest`, `assembleDebug`, and `lintAnalyzeDebug` (`BUILD SUCCESSFUL`).
- **Final emulator & CI fixes (2026-12-26):**
  - Rewrote the added emulator test block in `backend/scripts/household-rules-smoke.cjs` to use the file's `ok`, `no`, `write`, and `Date` helpers instead of undefined `nowTs`/`serverTime`/`deny`.
  - Updated `createOrJoinHouseholdFromMoveIn` in `backend/worker/household-lifecycle.js` (and `mapHousehold` in `backend/worker/household-api.js`) so a closed Household is never recreated for the same move-in (`movedInAt <= closedAt`), with a new test in `backend/functions/test/household-lifecycle.test.js`.
  - Updated `UnitViewModel.requestMoveOut` (and `UnitViewModelTest`) so the last member uses `POST /households/{id}/leave` even when `hostUid` is `null`.
  - Handled Firestore's `400 FAILED_PRECONDITION`/`ABORTED` response in `backend/worker/household-api.js` so concurrent move-in retries trigger cleanly. Re-ran `checkstyleMain`, `testDebugUnitTest`, `assembleDebug`, and `lintAnalyzeDebug` (`BUILD SUCCESSFUL`).
  - Updated `backend/scripts/household-rules-smoke.cjs` (`new Date()` for `inviteCodeCreatedAt` mutation test and `expiresAt` on the active sample Listing) and updated the last-member closure message in `UnitViewModel.java`.
