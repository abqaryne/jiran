# E3.5 screens

Taken on 22 Dec 2026 on the `Medium_Phone_API_37.0` emulator. Differences from Figma and the reasons: [E3.5.md](../../../../TASKS/E3/E3.5.md#figma-differences). **No picture shows a real AI answer.**

## Next to Figma

From the debug "AI search preview (offline)", which has fixed, fictional answers and no tab bar.

| Figma `31:326` | App | Figma `41:1278` | App |
|---|---|---|---|
| <img src="figma-search-31-326.png" width="200"> | <img src="app-result.png" width="200"> | <img src="figma-unavailable-41-1278.png" width="200"> | <img src="app-unavailable.png" width="200"> |

## In the real app

Logged in with a fictional student in the Firebase emulators. The request goes through the real Worker route on the same computer with a fake AI. Rooms are the E2.4 sample data.

| Request read | Travel time removed | Show rooms | Worker not reachable |
|---|---|---|---|
| <img src="emulator-result.png" width="200"> | <img src="emulator-edited.png" width="200"> | <img src="emulator-rooms.png" width="200"> | <img src="emulator-worker-down.png" width="200"> |

## Other states

| Empty | Loading | Edit (draft) | Confirmed |
|---|---|---|---|
| <img src="app-empty.png" width="200"> | <img src="app-reading.png" width="200"> | <img src="app-edit.png" width="200"> | <img src="app-confirmed.png" width="200"> |

| Nothing understood | Signed out | Minimum equals maximum | Minimum removed |
|---|---|---|---|
| <img src="app-nothing.png" width="200"> | <img src="app-sign-in.png" width="200"> | <img src="app-budget-warning.png" width="200"> | <img src="app-budget-fixed.png" width="200"> |

| AI label help | Report a wrong result | After rotating | Largest text |
|---|---|---|---|
| <img src="app-label-help.png" width="200"> | <img src="app-report.png" width="200"> | <img src="app-unavailable-rotated.png" width="200"> | <img src="app-large-text.png" width="200"> |

The white icons on "Saved" and "Filters" in Rooms were already there before this story (E3.1, E3.2).
