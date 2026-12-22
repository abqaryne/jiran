# T2.1 | Jiran test plan

Aly owns execution. Use the [PRD](../../product/PRD.md#4-scope-modules-and-functional-requirements) and record each run in [test-runs.csv](test-runs.csv). A planned case is untested until a result is recorded. Run P0 first on an emulator and a physical Android device. Use fictional data in demo-jiran only. Start with verified students A and B, unrelated student C, and a fresh account for registration. Reset fixtures between cases.

For every run record the build, date, device, Android version, actual outcome and redacted evidence. Mark unavailable flows Blocked and name the dependency. For Fail, link a ClickUp bug with steps and expected vs actual results. Append a new row for a retest. Never record passwords, contact data or tokens.

| ID | Requirement | Priority | Test case and steps | Expected result | Method | Owner |
|---|---|---|---|---|---|---|
| S01 | FR1.1 | P0 | From Welcome open Sign up, go back, then try a non-UM address. Register a new UM student. Try entering before and after using the test verification link. | Back restores Welcome. Invalid domain rejected. Verification gates entry and opens setup for a new student. | Espresso + manual | Aly |
| S02 | FR1.2 | P0 | Open Log in, select Forgot password, return and open Sign up. Return to login, reset a test password, try old and new passwords, log out and reopen. | Reset opens and Back restores login. Sign up opens. Only the new password works and logout persists. | Espresso + manual | Aly |
| S03 | FR1.3 | P0 | Omit gender, then save basics. Relaunch, try reversed rent limits, correct them and save car ownership and a lifestyle tag. Leave phone hidden, turn off budget hiding and finish. Relaunch. Check a public profile from an unrelated account. | Missing gender and reversed limits blocked. Setup resumes at budget. Home shows four tabs after completion. Saved preferences match. Unrelated students see initials, faculty, gender and year but cannot read private profile or contact. | Espresso + Firestore | Aly |
| L01 | FR2.1 | P0 | As Host add a fictional photo, Building, area, rent, deposit, gender preference, amenities and three vacant Room types. Set prices summing to rent. Publish and reopen. | One Listing retains all fields and prices. Public preview omits exact Unit. | Manual | Aly |
| L02 | FR2.2 | P0 | Seed one vacant Room at the budget and travel limits, an occupied twin and one over budget. Apply area, price, type, gender, amenities and faculty travel filters. Tighten then clear. | Only eligible vacancy at limits appears. Empty state appears when none match. Clearing restores vacancies. | Manual | Aly |
| L03 | FR2.3 | P1 | Evaluate an external Unit with total rent and one of each Room type. Omit deposit. Assign members with different faculties. | Prices sum to rent. Each person sees their Room price and separate one-way options to their faculty. | Manual | Aly |
| M01 | FR3.1 | P0 | Answer sleep, cleanliness, noise, cooking, smoking, pets and budget questions. Save and reopen. | All seven answers persist and can be edited. | Manual | Aly |
| M02 | FR3.2 | P0 | Compare candidates with identical and conflicting answers to A. Open their score explanations. | Better match ranks first. Scores and reasons agree with the supplied answers. | Manual | Aly |
| M03 | FR3.3 | P0 | Request a Match and separately a Room from its Host. Check pending, rejected and mutually accepted pairs. | Only an accepted Connection opens chat and contact details. Rejected and pending pairs stay private. | Manual | Aly |
| M04 | FR3.3 | P1 | Set Group cap to two. Invite B by code, try joining as C, compare two Units and agree a split. | Third member blocked. Split options, member status, comparison and checklist are available. | Manual | Aly |
| C01 | FR4.1 | P0 | Choose a supported Listing and faculty without a timetable. Compare walking, transit, e-hailing and driving where available. | Supported modes show one-way time and estimated fare. Missing data is not fabricated. | Manual | Aly |
| C02 | FR4.2 | P0 | Compare Room cards with and without commute data. | Both show monthly Room price, Building, area and listing age. Time and distance appear when known, otherwise unavailable. No monthly commute total. | Manual | Aly |
| C03 | FR4.3 | P0 | Open Room details, compare modes for leaving now and select public transport. | Faculty, one-way times, fares and basic route instructions appear. No peak selector. CO₂ only with a source. | Manual | Aly |
| C04 | FR4.3 | P1 | Open a supported transit route with multiple legs. | Map and timeline show the same ordered journey. | Manual | Aly |
| H01 | FR5.1 | P0 | Create a Household, invite B by code. A pays RM60 for groceries shared equally with B. Reopen both accounts. Repeat with a Group starting tenancy. | Both members see B owes A RM30, with no charge to C or duplicate expense. | Manual | Aly |
| H02 | FR5.2 | P1 | Set a weekly chore for A then B. Complete twice and advance past a due date in a test fixture. | Current member receives a reminder. Each completion or expiry advances one turn and due date. Both members get a turn before repeating. | Manual | Aly |
| H03 | FR5.3 | P1 | A adds quiet hours. A and B accept, then A edits the rule. | Members see who accepted. Editing clears all acceptances and requires both again. | Manual | Aly |
| A01 | FR6.1 | P0 | Enter “Room under RM500” and “Bilik bawah RM500” separately. Edit budget before applying. | Both yield visible, editable budget filters. Results use the edited value only after confirmation. | Manual | Aly |
| A02 | FR6.2 | P0 | Privately check a fictional agreement as PDF then photo using clauses from a reviewed test set. | Plain-language summary and Red flag, Check or OK labels match the reference. No public Listing exposes the check. | Manual | Aly |
| A03 | FR6.3 | P0 | Inspect AI search, match explanations and contract output. Report a wrong result. | Each AI output is labelled AI-generated. Contract check disclaims legal advice. Report submission is acknowledged. | Manual | Aly |
| N01 | NFR1 | P0 | Run real search with commute estimates on 50 fictional listings and 100 test accounts at 50 then 100 concurrent users. | Save raw k6 output, error counts and p95 at both loads. Target p95 below 3 s at 100. Synthetic commute alone cannot pass. | Automated k6, T2.2 | Aly |
| N02 | NFR2 | P0 | Run Rules tests for every collection with signed-out, unverified, owner, unrelated, pending, connected and household-member actors. Probe reads and writes before and after access changes. | All unauthorized operations denied and allowed controls succeed. Only a Connection unlocks another user's contact and exact Unit. Contract checks stay owner-only. Household data stays member-only. | Automated emulator suite, T2.3 | Aly |

## Integration evidence

Use a disposable Android Virtual Device with debug builds only. StudentAccountFlowTest signs out the current test session and grants local network access on Android 17+. It uses the Android emulator host alias 10.0.2.2. Do not use a personal account. From backend/ start the local services in a separate terminal.

    npx -y firebase-tools@15.34.1 emulators:start --only auth,firestore --project demo-jiran

From android/ run each class separately and record its results before the next run replaces the report.

    ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.jiran.app.StartingFlowTest
    ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.jiran.app.StudentAccountFlowTest

The second class consumes the verification code issued for its unique synthetic student via the local Auth emulator. It resumes the verification screen, checks the profile setup form and repeats login for the same account. For S02 the test creates a returning student through the profile repository. It requests a reset in the UI, consumes the emulator code with the Auth SDK, checks both passwords and taps Log out on Home. Back must not restore Home and a fresh launch must show Welcome. An unknown address must receive the same confirmation as a registered address. Stop the disposable services without exporting accounts. Keep verification links out of evidence.

| PRD §11 flow | Existing coverage and remaining work |
|---|---|
| Sign-up | StartingFlowTest covers navigation. EmailPasswordFlowTest exercises local account operations. StudentAccountFlowTest covers domain checks, registration, rejected password, unverified login, verification and verified login into profile setup. |
| Profile setup | StudentAccountFlowTest exercises all three screens and relaunches the launcher Activity without killing the process. A separate owner and unrelated student check server reads, including explicit permission denials. Connected-user opt-in is outside this check. |
| Posting | PostListingScreenTest and RoomPricesScreenTest cover form and price steps. Confirm publication and reload with the full flow. |
| Search | SampleRoomCardTest checks the badge. CommuteIntegrationTest checks fixtures. Add filter-to-results coverage when E3.1 and E3.2 are available. |
| Connect | MatchIntegrationTest covers ranked fixtures. Add two-account request, acceptance and chat access checks. |
| Household and expense | Add create, join, expense and balance assertions when the Household screens are available. |
