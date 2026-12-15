# Dad's Diary – Android App Plan

## 1. Goal

A simple Android app for Dad that lets him:

1. **Dictate** a diary entry by speaking to his phone.
2. **Search** and **read** past diary entries.
3. **Log the metres he swam** each day and look back over his swims.

Everything in `Diary.xlsx` comes in on first launch.

---

## 2. What's in the spreadsheet

| Sheet | Contents | Notes for import |
|---|---|---|
| **Diary** | Date, Day, Entry. 2 Aug 2017 to 16 Jun 2025. 2,854 dated rows, **2,606 with text** | Entries average about 350 characters, the longest about 2,300. Dad separates events with ` / `. **Two dates appear twice** (21 Apr 2022, 15 Dec 2022). These are merged into one entry per day on import. A few days are missing (for example 9–26 Dec 2017). These are fine to leave as gaps. |
| **Exercise** | Date, Day, Distance (m) | **409 swims, 610,120 m in total.** Many values are formulas such as `=46*25` (lengths × 25 m pool), which have to be worked out on import. The last swim is 7 Oct 2024. The yearly SUM rows have **wrong ranges** (2021 is `C1227:C2857`, which overlaps 2022), so the spreadsheet's totals can't be trusted. The app will work totals out itself. |
| **Ste P Sayings** | Free-text list of 35 quotes | Imported into a separate **Sayings** list (see §4.4). |

Swim totals by year, worked out from the raw rows:
2017: 94,000 · 2018: 209,050 · 2019: 133,600 · 2020: 75,625 · 2021: 37,925 · 2022: 53,800 · 2023: 1,000 · 2024: 5,120

---

## 3. Design principles (for Dad)

- **Big and simple.** Large text (respects the phone's font size setting), large buttons, high contrast, three tabs at most.
- **One tap to start talking.** Opening the app goes straight to today's entry with a big microphone button.
- **Nothing gets lost.** Autosave while typing or dictating. No "Save" button to forget. Deleting asks to confirm, and there's an undo.
- **Works offline.** Data stays on the phone. No account, no login.
- **Backups** happen automatically (see §7).

---

## 4. Screens

### 4.1 Today (home screen)
- Header: *"Tuesday 15 December 2026"* with ◀ ▶ to move between days and a tap to pick a date.
- Large text area showing the day's entry.
- **Big 🎤 "Tap to talk" button.** Speech is added to the end of the entry and shows live as he talks. Tap again to stop.
- A keyboard edit option for fixing mistakes.
- **Swim row:** "Swam today: [ ____ ] metres", plus a **"Lengths" mode** (enter 46 and it saves 1,150 m) because he counts lengths of a 25 m pool. Pool length is a setting.

### 4.2 Diary (search and browse)
- Search box at the top (type or 🎤 speak the search).
- Results list: date, then a snippet with the **matching words highlighted**, newest first.
- With no search: a scrolling list of all entries grouped by month/year, with a quick-jump year picker.
- Tap a result to open the full entry (same view as Today, for that date).
- Optional filters: year, date range.
- An **"On this day"** card showing entries from the same date in past years. This is cheap to build and nice to have.

### 4.3 Swimming
- Summary cards: **this week / this month / this year / all time** metres.
- Bar chart of metres per month (switch to per year).
- List of swims (date, metres, lengths), with tap to edit or delete.
- Add a swim for any date, not just today.

### 4.4 Sayings
- A simple list of the "Ste P sayings" from the spreadsheet.
- Add a new one by voice (🎤) or keyboard, with tap to edit or delete.
- Reached from a menu button on the Diary screen, so the main tabs stay at three.

### 4.5 Settings (small)
- Pool length (default 25 m).
- Text size boost.
- Export / Backup now / Restore.

---

## 5. Technical approach

| Area | Choice | Why |
|---|---|---|
| Language/UI | **Kotlin + Jetpack Compose** (Material 3) | Current standard, and large-text layouts are easy |
| Min SDK | Android 8.0 (API 26) and up | Covers almost any phone Dad might have |
| Storage | **Room (SQLite)** | Local, fast, reliable |
| Search | **SQLite FTS4** virtual table over entry text | Instant full-text search over 2,600+ entries, with snippets and highlighting |
| Dictation | Android **`SpeechRecognizer`**, continuous mode with partial results | Live text as he speaks. Uses Google's on-device model where available, so it can work offline. It restarts on pauses so long entries aren't cut off. |
| Charts | Vico (Compose chart library), or simple custom Canvas bars | Lightweight |
| Architecture | Single activity, MVVM (ViewModel + Flow), Hilt or manual DI | Kept small on purpose |
| Build/CI | Gradle + **GitHub Actions** builds a signed APK on each push | No local Android Studio needed to get an installable file |

### Data model

```
diary_entry(id PK, date TEXT 'YYYY-MM-DD' UNIQUE, text TEXT, created_at, updated_at)
  -- one entry per day; the 2 duplicate source dates are merged on import
diary_fts  (FTS4, content='diary_entry', text)   -- kept in sync by triggers

swim(id PK, date TEXT, metres INTEGER, lengths INTEGER NULL, pool_m INTEGER NULL, note TEXT NULL)

saying(id PK, text TEXT, position INTEGER, created_at)
```

### Dictation details
- Ask for microphone permission the first time, with a plain-English explanation.
- `RecognizerIntent.EXTRA_PARTIAL_RESULTS` for live text. When the recognizer stops after a pause, restart it automatically until Dad taps stop.
- Voice commands such as "slash" → ` / ` and "new line" → line break, to match how he already writes entries.
- Fallback: if speech recognition isn't available, the keyboard's own mic button still works in the text box.

---

## 6. Importing the starting data

**Recommended: convert once, ship it inside the app.**

1. A Python script (`tools/import_xlsx.py`, using openpyxl) reads `Diary.xlsx`:
   - Diary: skips blank entries, keeps dates as ISO strings, and merges duplicate-date rows into one entry (joined with ` / `).
   - Exercise: evaluates `=N*25` formulas to metres, stores the lengths too, and ignores the SUM/total rows.
   - Sayings: imports each non-empty row of "Ste P Sayings" in order.
   - Prints totals per year so they can be checked against §2.
2. Writes `app/src/main/assets/seed.db` (or `seed.json`).
3. On first launch Room loads it with `createFromAsset()`.

*Alternative:* an in-app "Import spreadsheet" button using Apache POI. That adds about 10 MB to the app and is slower to build. Only worth it if more spreadsheets will need importing later.

The xlsx holds personal data, so it should **not** be committed to a public repo. Keep the repo private, or keep the generated seed file out of git and add it only at build time.

---

## 7. Backup and export

- **Android Auto Backup** (to Dad's Google account) turned on for the database. This is free and needs no setup on his side.
- **Export to Excel/CSV** from Settings, in the same Date / Day / Entry and Date / Day / Distance layout, so the data is never locked in the app.
- Exporting now and then is how you'll see his diary and swims. There's no cloud sync, by choice.

---

## 8. Build phases

| Phase | Deliverable | Rough effort |
|---|---|---|
| 0 | Project skeleton, CI building an APK, import script and seed DB | 0.5 day |
| 1 | Room DB, Today screen with typing and autosave, date navigation | 1 day |
| 2 | **Dictation** (continuous, live, append, voice punctuation) | 1 day |
| 3 | Diary search (FTS, highlights) and browse list, entry view | 1 day |
| 4 | Swim input (metres/lengths), swim list, totals, chart | 1 day |
| 5 | Sayings list, settings, export to CSV/XLSX, backups, large-text and accessibility pass | 0.5–1 day |
| 6 | Test on a real phone with Dad, then adjust button sizes and wording | ongoing |

**Install:** download the APK from GitHub Actions, then sideload it onto Dad's phone (allow "install unknown apps" once). The Play Store isn't needed for one user. Google Play internal testing is an option if you want automatic updates.

---

## 9. Decisions

| Question | Decision |
|---|---|
| "Ste P Sayings" sheet | Imported as a separate **Sayings** list that he can add to |
| Duplicate dates | **Merged** into one entry per day |
| Your access | **Occasional export** to Excel. No cloud sync. |
| Exercise types | **Swimming only** |

Still open: **Dad's phone model and Android version.** Offline dictation needs Android 13+ or a recent Google app/Gboard. The app works on Android 8+ either way and falls back to online recognition.
