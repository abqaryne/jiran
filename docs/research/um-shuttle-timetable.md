# UM Shuttle Bus Timetable and Per-Trip Commute Estimates

**Source:** Official Universiti Malaya shuttle schedule PDF (*Shuttle Bus Operation Schedule: Route A, B & B1 / C & C1 / D & E*) and *UM Shuttle Bus Service Route* diagram, issued by **Jabatan Pembangunan & Penyelenggaraan Harta Benda (JPPHB), Universiti Malaya** (recorded 22 Dec 2026; contact: `03-7967 7022 ext. 2630/3311/7984`, `eshuttlebus@um.edu.my`).

**Machine-readable seed for Aaron:** [`um-shuttle-seed.json`](um-shuttle-seed.json).

---

## 1. Operating Rules & Exclusions

- **Operating days:** Monday – Friday (`[1, 2, 3, 4, 5]` in ISO weekday format).
- **Non-operating days:**
  - Weekend (Saturday & Sunday)
  - Public Holidays
  - Mid-Semester Break, Semester Break & Study Week
- **Daily service break (Lunch, Zohor & Friday Prayer):** **12:30 – 14:30** (`12.30 pm - 2.30 pm`).
- **Schedule precision:** All times are **scheduled** (`* Bus schedule depends on traffic situations`), never live tracking.
- **Fare (24 Dec 2026):** free. The schedule PDF prints no fare; the [UM student booklet, p. 19](https://ebook.um.edu.my/MRC/Brochures/YURAN_UG_INTERNATIONAL/files/basic-html/page19.html) says the University runs a free campus shuttle during the study semester. The booklet does not name the off-campus routes (C, C1, D, E); Ary (UM student) confirms they are free too.
- **Parking (24 Dec 2026):** no per-visit fee for students (Ary). A student vehicle sticker costs RM3.00 and is valid for one year ([UM Registrar](https://registrar.um.edu.my/news/security-info); the page has no date, so the price may have changed).

---

## 2. Routes & Stops (from UM Shuttle Bus Service Route Diagram)

| Route | Area / Scope | Ordered Stops |
|---|---|---|
| **AB** | In-Campus | UM Central (UMS) → Kurshiah / Bestari / Za'ba RC → Kinabalu & Tun Ahmad Zaidi RC → Academy of Islamic Studies (API) → Ungku Aziz RC → Raja Dr Nazrin Shah RC → Tunku Abdul Rahman RC → Faculty of Engineering (F. Eng) → UM Central |
| **BA** | In-Campus | UM Central (UMS) → Pusat Asasi Sains → Dayasari RC → Academy of Islamic Studies (API) → Kinabalu & Tun Ahmad Zaidi RC → Academy of Malay Studies → Kurshiah / Bestari / Za'ba RC → UM Central |
| **B1** | In-Campus | KK5 → Faculty of Engineering (F. Eng) |
| **C** | Off-Campus | UM Central (UMS) → Pusat Asasi Sains → KTM Angkasapuri Station → Pantai Permai (PP) → Bangsar South → Faculty of Engineering (F. Eng) → UM Central *(Reminder: does **not** pass through Kondo Rakyat or Pantai Hill Park)* |
| **C1** | Off-Campus | Pantai Permai (PP) loop *(morning only; see schedule)* |
| **D** | Off-Campus | UM Central (UMS) → International House (IH) → Rapid Stop 1, 2, 3, 4 & 5 → International House (outside 13 RC) → 13 Residential College (outside) → UM Central |
| **E** | Off-Campus | UM Central (UMS) → Tun Syed Zahiruddin Residential College (KK9) → UM Central |
| **13** | In/Near Campus | UM Central (UMS) → 13 Residential College → UM Central *(stops shown in route diagram; timetable not included in the 3-page PDF)* |

---

## 3. Scheduled Operation Times (24-hour, Asia/Kuala_Lumpur)

### In-Campus: Route A & B (UMS → UMS, ~15 min loop)
`07:30–07:45`, `07:50–08:05`, `08:10–08:25`, `08:30–08:45`, `08:50–09:05`, `09:10–09:25`, `09:30–09:45`, `10:30–10:45`, `11:00–11:15`, `11:30–11:45`, `12:00–12:15`, `15:00–15:15`, `16:00–16:15`, `18:00–18:15`, `19:00–19:15`, `20:00–20:15`, `21:00–21:15` (17 trips).

### In-Campus: Route B1 (KK5 → F. Eng, ~20 min)
`07:30–07:50`, `07:50–08:10`, `08:10–08:30`, `08:30–08:50`, `08:50–09:10`, `09:10–09:30`, `09:30–09:50` (7 trips; morning schedule only).

### Off-Campus: Route C (Pantai Permai / Bangsar South, ~25 min loop)
- **From PP → PP (Trips 1–5):** `07:30–07:55`, `08:00–08:25`, `08:30–08:55`, `09:00–09:25`, `09:30–09:55`
- **From UMS → UMS (Trips 6–15):** `10:30–10:55`, `11:00–11:25`, `11:30–11:55`, `12:00–12:25`, `15:00–15:25`, `16:00–16:25`, `18:00–18:25`, `19:00–19:25`, `20:00–20:25`, `21:00–21:25`

### Off-Campus: Route C1 (Pantai Permai, ~40 min loop)
- **From PP → PP (Trips 1–5):** `07:45–08:25`, `08:15–08:55`, `08:45–09:25`, `09:15–09:55`, `09:45–10:25` (morning schedule only).

### Off-Campus: Route D (International House / 13 RC, ~30 min)
- **From IH → UMS (Trips 1–5):** `07:30–08:00`, `08:00–08:30`, `08:30–09:00`, `09:00–10:00` *(printed as 9.00am → \*10.00am)*, `09:30–10:00`
- **From UMS → UMS (Trips 6–13):** `10:30–11:00`, `11:30–12:00`, `15:00–15:30`, `16:00–16:30`, `18:00–18:30`, `19:00–19:30`, `20:00–20:30`, `21:00–21:30`

### Off-Campus: Route E (KK9 → UMS, ~20 min)
- **From KK9 → UMS (Trips 1–7):** `07:30–07:50`, `07:50–08:10`, `08:10–08:30`, `08:30–08:50`, `08:50–09:10`, `09:10–09:30`, `09:30–09:50`
- **From UMS → UMS (Trips 6–11):** `12:00–12:20`, `14:30–14:50`, `18:00–18:20`, `19:00–19:20`, `20:00–20:20`, `21:00–21:20`

---

## 4. Example One-Way Route Estimates (for Leaving Now / Scheduled Reference)

All figures below are **estimates** derived from the scheduled loop/leg durations in the JPPHB PDF above (no live traffic, no pickup/transfer walking measured). The fare is for the shuttle leg only; see section 1 for its source.

| Example Route | Origin Area → Destination | Shuttle Leg(s) | Estimated One-Way In-Vehicle Time | Estimated One-Way Fare | Source & Notes |
|---|---|---|---|---|---|
| **E1** | Pantai Permai (PP) → Faculty of Engineering (F. Eng) | Route C (PP → Bangsar South → F. Eng) | **~15–25 min (estimate)** (full PP→PP loop is 25 min scheduled) | RM0 (free shuttle) | JPPHB Route C schedule & diagram; excludes Kondo Rakyat & Pantai Hill Park |
| **E2** | Bangsar South → UM Central (UMS) | Route C (Bangsar South → F. Eng → UMS) | **~10–25 min (estimate)** (full UMS→UMS loop is 25 min scheduled) | RM0 (free shuttle) | JPPHB Route C schedule & diagram; Mon–Fri except 12:30–14:30 break |
| **E3** | International House (IH) → UM Central (UMS) | Route D (IH → Rapid Stop 1–5 → 13 RC → UMS) | **~30 min (estimate)** (scheduled 30 min; 09:00/09:30 trips list 10:00 arrival) | RM0 (free shuttle) | JPPHB Route D schedule & diagram |
| **E4** | KK9 (Tun Syed Zahiruddin RC) → UM Central (UMS) | Route E (KK9 → UMS) | **~20 min (estimate)** (scheduled 20 min) | RM0 (free shuttle) | JPPHB Route E schedule & diagram |
