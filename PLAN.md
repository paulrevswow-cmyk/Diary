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

## 3a. Spy theme (added after phase 5)

The app is called **Mission Log**: black and gold, serif headings, a rifled gun-barrel
motif on the welcome screen and icon. It's inspired by spy films, but uses no official
007 logo, typeface or music. Wording is spy-flavoured throughout (tabs **Report**, **Files**,
**Training**; **Report in** to dictate; **Q Branch** for settings), with every label
still saying plainly what it does. All text keeps at least 7:1 contrast, apart from the
large white-on-red "listening" button at 5.6:1.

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
- Year buttons above the list jump straight to a year. (A date-range filter was left out; search plus year jumps cover it.)
- Search matches every typed word, each as the start of a word ("swim" finds "swimming", "bail" finds "Baildon").
- "Load a diary file…" lives in the Diary screen's ⋮ menu until Settings exists.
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

### 4.6 Golf (added after phase 5)
- **Golf tab** ("The Links"). It lists golf courses within **20 miles of where the phone is** (50 until December 2026), nearest first, with:
  - distance, town and "Members only"
  - par, holes, course rating and slope
  - played status, rounds, best score and best round against his handicap
  - his own rating out of 10
- **Finding courses**:
  - The phone's approximate location (Android's own location service; no Google Play library) is sent to OpenStreetMap's free Overpass service. It falls back to a second server if the first doesn't answer.
  - Driving ranges, pitch & putt, footgolf, indoor studios and closed courses are left out.
  - Par and holes are read from the map where they're known. On a real 50-mile test (central Birmingham) there were 296 courses; par was known for about 30% and websites for about 45%.
  - It rescans automatically after 30 days, or after moving 10+ miles. Dad can also pull the list down, or tap "Scan again"; either takes a fresh location fix first.
  - A rescan **never overwrites** anything Dad has entered.
- **Handicap**: Dad enters his WHS handicap index once, and can change it.
  - Each round stores the index on the day, so old rounds keep their verdict.
  - Course handicap = index × slope ÷ 113 + (course rating − par), rounded with .5 going up; a 9-hole course uses half the index. If rating or slope is missing, the index is used.
  - Net = gross − course handicap; "*N* better than / over your handicap" compares net with par.
- **Course page**:
  - Directions, Website and Ring buttons.
  - The scorecard (par, holes, course rating, slope, yards, notes), which Dad can fill in or correct.
  - His rating, from 1 to 10, as ten big buttons.
  - An "I've played here" switch, for courses played before the app.
  - His rounds: date, score, handicap that day and notes; tap a round to change or scrub it.
- **Other options**: add a course by hand; hide a course that isn't real or isn't for him (shown again from "Show hidden courses").
- **Backup and Excel**: golf is in the backup file (format version 2; version 1 files still load) and the Excel export adds "Golf rounds" and "Golf courses" sheets.
- **Database**: version 2, adding the `golf_course` and `golf_round` tables. The migration is device-tested on a version-1 database containing data.
- **Hole by hole** (added later; database version 3 adds `hole_pars` and `hole_scores` text columns, with migrations from versions 1 and 2 device-tested):
  - **Set the par for each hole**: 9 or 18 holes, with big 2 / 3 / 4 / 5 / 6 buttons; once every hole is set, the course par is their total.
  - **Score hole by hole**: a scorecard with − / + for each hole (+ on an empty hole starts at its par), each hole named birdie, par, bogey and so on, and a running total, against par, and Out/In, which stays in view.
  - **Saves after every tap**, through one queue so quick taps can't land out of order. An unfinished card is "in progress": tap it to carry on. It doesn't count towards best or average, or get a handicap verdict, until every hole has a score. A card left with nothing on it is thrown away.
  - **Log a total score** still works for rounds where only the total is known.
  - Backup format version 3 carries hole pars and scores; Excel adds "Hole by hole" and "Hole pars" columns.
  - **Hole-by-hole stats** (added later): once a course has a round scored hole by hole, its page shows a "Hole by hole" card: for every hole, the par, his average, the average against par and his best, plus his hardest and easiest hole (by average against par, or plain average if some pars aren't set; left out when every hole is within half a stroke). Unfinished cards count for the holes they have; total-only rounds can't, so they're left out. Worked out on the fly (`HoleStats`), so nothing new is stored.

### 4.7 SOS (added after golf)
- **SOS tab** in alert red, with a pint-glass icon. One tap from anywhere shows the **nearest Joseph Holt pub**:
  - its name and distance in large text (as the crow flies), and its address
  - a big **Get directions** button, which opens Google Maps with directions from where he is (in the browser if the Maps app isn't installed)
  - a **Ring the pub** button
  - the next four nearest pubs, each with its own directions button
- **The pub list** is built into the app (`app/src/main/assets/holts_pubs.json`), so it works instantly, with no server to wait for.
  - All 126 pubs come from the brewery's own pub finder (joseph-holt.com), each with address, phone and map position.
  - Each position is checked against the official postcode location (postcodes.io); one was 1.7 miles out, so its postcode is used.
  - OpenStreetMap was tried first, but only about 45 Holts pubs are tagged there.
  - To refresh the list when pubs open or close, run `python3 tools/holts_pubs.py`, then rebuild.
- **Location**: uses the same approximate location as Golf, and falls back to the last known place, with a note saying when that was.
- **Pull down to check again** (added later): pulling the SOS page down asks the phone for a fresh position and re-sorts the pubs from there, like the Golf list. If location isn't allowed yet, the pull asks for it. The "Check where I am again" button stays, and the line under the nearest pub says "Pull down to check again."

### 4.8 Daily reminder (added after SOS)
- **Q Branch → Daily reminder**: an on/off switch (off until he turns it on) and a time, 8:00 pm by default.
- At that time, if there's **no report for today**, a notification says "Today's report is due, Agent. Tap to report in." Tapping it opens today's Report. If he's already reported, nothing appears.
- An inexact daily alarm (it may be a few minutes late, but needs no special permission and is kind to the battery). It's set again after a restart, an app update, or a change of clock or time zone.
- Android 13+ asks once to allow notifications. If they're blocked, Q Branch says so and offers a button to the phone's settings.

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
- Voice commands: "slash" → ` / `, "new line", "new paragraph", "full stop", "comma", "question mark", "exclamation mark". Capital letters after `.`, `?`, `!`, ` / ` and new lines, to match how he already writes entries.
- Stops by itself after about 3 silent listening rounds (roughly 15–30 seconds of quiet), keeps the screen awake while listening, and stops when he changes day or leaves the app.
- Fallback: if speech recognition isn't available, the keyboard's own mic button still works in the text box.

---

### Library versions (December 2026)
- Compiles for and targets **Android 16 (API 36)**. Compose BOM 2026.06.01, Activity 1.13, Lifecycle 2.10, Room 2.8.
- **Held back on purpose:** Android Gradle plugin 9 and Kotlin 2.5. Compose BOM 2026.09+ and Lifecycle 2.11's Compose add-ons need Android Gradle plugin 9.1 and Android 17 (API 37), and plugin 9 changes how the build is set up. That is a job of its own, best done with a phone to test on.

### Swim goals (added after polish)
- On the Training tab, under the totals: **Set swim goals** for metres each week, month and/or year (an empty box means no goal). The dialog shows what he's done lately (average of the last 12 full weeks or months, and last year's total) to help pick a target.
- Each goal shows "1,500 of 2,000 m", a gold progress bar, and either "Goal met" or what's left and whether he's on track: "500 m to go · about 300 m behind", measured against an even pace through the week, month or year (rounded to 50 m; under 50 m behind counts as on track).
- **Weeks running**: "Weekly goal met 3 weeks running" once two or more weeks in a row (Monday to Sunday) are met; this week counts once it's met, so an unfinished week doesn't break the run.
- Kept in the swim settings on the phone (covered by Android's own backup), not in the backup file. Maths in `SwimGoalMaths`, unit tested.
- Found on the way: dialogs open in their own window and were ignoring the app's text size; every dialog now goes through `SpyAlertDialog`, which puts it back.

### Look (added after polish)
- **Bright mode**: Q Branch → Look: Dark (the original), Bright (ivory paper with deep-gold ink, for sunshine) or Match phone. Plain gold is too pale on ivory, so bright mode uses a darker gold for text and buttons; the status bar icons follow the choice.
- **One house style**: every tab opens with the gold "MISSION LOG · …" line, a serif title and a short gold rule; section titles get the same rule; every card is the same flat panel with a fine edge (`SpyCard`), so dark and bright match.
- **Report as a dossier page**: a "FILE · 16 DEC 2026" strip, a faint gun-barrel watermark while empty, and a gold SECURED stamp once a report is saved. The stamp thumps down when a save finishes, and is simply shown when opening a filed day.
- **Training**: big serif figures (shrinking to fit at big text sizes), this month's (or year's) bar strongest, and a dashed line at the best month or year, with a one-line key.
- **Golf list**: his rating as a gold "8/10" badge beside the course name, so the details below get the full width.
- **Opening titles**: under a second of the gun barrel turning and rushing forward on black; once per start, skipped if the phone's animations are off.
- **Empty screens** (no files, no search results, no sayings, no swims, no courses): a gold-ringed emblem, a title and what to do.

### Fun extras (added after swim goals)
- **Holts pub passport** (SOS tab): a gold round stamp, three to a row, for every Holts pub he's been to, with "N of 126" and the full list nearest first to tick off. Within about 250 m of a pub, the SOS page offers "I'm here: stamp my passport". Tapping a stamped pub offers to take the stamp out. Kept in the database (`pub_visit`, database version 4, one stamp per pub with the date of the first visit) and in the backup file (format version 4) and the spreadsheet ("Pub passport" sheet).
- **The long swim** (Training tab): all his metres added up as a swim round the Irish Sea from Salford Quays: Liverpool, Douglas on the Isle of Man, Belfast, Dublin, Holyhead, Llandudno and back (795 km a lap, then round again). Shows where he's reached and how far to the next stop, the English Channel crossings it adds up to, and a route he can open with "You are here" on it. Worked out from the swims, nothing stored. `SwimJourney`, unit tested.
- **Commendations**: 26 spy-named medals for swimming (distance marks, 10 swims in a month, weekly goal runs, long-swim landmarks), reports (100, 365 and 1,000 filed, 30 days running, 25 sayings), golf (first round, birdie, eagle, hole in one, 9 pars in a round, 5 courses) and pubs (1, 10, 25, all). Each is worked out from what's in the app, with the day it was earned. A "Commendation awarded" box announces new ones once nothing else is on screen; Files ⋮ → Commendations shows them all, unearned ones with how to earn them; tapping an earned one shows what it was awarded for and when. Only which ones he's been told about is stored (app settings). `Medals`, unit tested.
  - **They count from 25 November 2026** (`Medals.START`): swims, reports, rounds and pub stamps dated before then don't count, and the page says so. Sayings count from the day they were added: a saying now keeps that day in backups (`added`, optional), and the spreadsheet's sayings have none, so they don't count as new.
- **Golf fanfare**: on the hole-by-hole scorecard, taking a hole below par pops up a gold burst for a second or two: BIRDIE!, EAGLE!, ALBATROSS! or HOLE IN ONE! It doesn't block the buttons underneath. `Celebration.of`, unit tested.
- **Daily codename**: each day's report has an operation name under the FILE date, such as "OPERATION VELVET KIPPER". It comes from the date (40 × 41 word pairs, no repeats for about 4½ years). `Codename`, unit tested.
- **Hidden extra**: tapping the gun-barrel emblem at the foot of Q Branch seven times starts a self-destruct countdown, which turns out to be a joke. Nothing is changed. Not in the guide or What's new, on purpose.
- The printed field guide is left as it was: both pages are full, and even one more line pushes it to a third page. What's new tells him about these instead.

### Photos and the pub map (added after the fun extras)
- **Photos on reports**: under the swim row on the Report page, "No photos. Tap to add one." (or a row of thumbnails with a + at the end). Add one with the camera, or up to 10 at a time from the phone's own photo picker (no permission needed). If a camera app says it was cancelled but did save the photo, the photo is still added. Tap a thumbnail to see it full screen: swipe between them, pinch or double-tap to zoom, and the bin button removes one (after asking).
  - Each picture is copied into the app's storage, shrunk to 2048 pixels on the longest side and turned the right way up, so it stays even if the original is deleted. Camera photos on Android 10+ are also kept full size in the phone's Pictures, in a "Mission Log" album, so they're backed up with his other photos.
  - Kept in a new `photo` table (database version 5). **Not in the backup file or the spreadsheet**: they'd make the file far too big to email. Phone-to-phone transfer brings them across; Google's own cloud backup doesn't (it stops at 25 MB), and a photo whose picture didn't come back is simply not shown. Restoring a backup leaves photos alone.
- **Holts pub map**: Pub passport → See them on a map. All the pubs on an OpenStreetMap map (dark map in the dark look), stamped ones solid gold, unstamped ringed, and a blue dot for him. Big + / − buttons, "Show where I am" and "Show all the pubs". Tapping a pub shows its name, distance and town, whether it's stamped, and buttons for directions and stamping. Uses osmdroid (no account or key); tiles come from tile.openstreetmap.org and are cached on the phone. The list on the passport page stays for TalkBack, since map pins can't be read out.

### More fun (added after photos and the map)
- **Agent ID card** (Files ⋮ → Agent ID card): a black-and-gold spy pass with his photo, name, agent number (007 unless he changes it), a codename picked once and kept ("VELVET KIPPER"), rank from reports filed (Cadet, Field Agent at 50, Senior Agent at 200, Double-O Agent at 500, Head of Section at 1,000), clearance from medals earned (Restricted, Confidential at 3, Secret at 8, Top Secret at 14, Eyes Only at 20), and reports, km swum, rounds, Holts pubs, medals and year he started. Worked out afresh each time it's opened. "Send it as a picture" shares a PNG (WhatsApp, email…). The photo (taken with the camera, or chosen from the phone) is copied to the app's storage as `agent.jpg`; name, number and codename are app settings. `AgentId`, unit tested.
- **Q's quiz** (Files ⋮ → Q's quiz): five questions a week made from his own files: when did you write this, which of these did you write on a day, how far did you swim on a day, what did you score at a course, which pub got stamped on a day. Reports from the last fortnight are left out once there are enough older ones. The same week always gets the same questions (seeded by the week's Monday). Each week's score is kept in app settings; 3 or more keeps the winning streak going. "Not enough in the files yet" until there's enough to ask. `QuizMaker`, unit tested.
- **Mission debrief** (Files ⋮ → Mission debrief: your year): the year as a top-secret dossier: reports, words written, longest run of days, swims, km, best month, longest swim, Channel crossings, golf rounds and best round, new pub stamps and pick of the year, medals awarded, photo count with six of them, ending with a "LICENCE RENEWED FOR <next year>" stamp. Opens on this year in December, last year otherwise, with a chip for each year in the files. Announced once, any day from New Year's Eve to the end of January. Can be sent as a picture. `Debrief`, unit tested.
- **Pub verdicts**: tapping a stamp in the passport opens his verdict: up to 5 pints and a short note (120 characters), plus taking the stamp out. "Your top pubs" lists the best five. The map card shows the pints and note. Kept in `pub_visit` (`rating`, `note`; database version 6), in the backup file (optional fields, so older versions of the app still read it) and on the spreadsheet's "Pub passport" sheet.
- **Christmas**: snow falls on the opening gun barrel all December; Christmas Eve, Christmas Day, Boxing Day and New Year's Eve have their own codenames (OPERATION SILENT NIGHT, MISTLETOE, COLD TURKEY, AULD LANG SYNE); and between Christmas Eve and Boxing Day a "Season's greetings, Agent" card from HQ shows once a year.
- **Sound effects** (Q Branch → Sound effects, off to begin with): a stamp thud for pub stamps, a fanfare for birdies and medals (a bigger one for an eagle or better), a ricochet the first time a day's report is secured, and beeps for the hidden countdown. Made by the app itself (no sound files), and never played while the phone is on silent or vibrate.
- The printed guide is still full, so these are in What's new (version 7) instead.

### Weather on reports (added after the fun batch)
- Each report shows the day's weather under the codename: an icon and "Light rain, 4–9°C" (the day's main weather and its low and high). From Open-Meteo (open-meteo.com, free, no account or key); only a position rounded to about 1 km and the dates are sent.
- Today always gets it; another day once it has a report, if it's within the last 90 days. Until the day is over it's the forecast, fetched again when over 3 hours old and once more after midnight for the real thing. Offline, it quietly tries again later (not more than every 15 minutes).
- Where: the phone's position if location is already allowed (for Golf or SOS); otherwise where it last was. It never asks for location by itself; Q Branch → Weather has an "Allow location" button when it's needed.
- Q Branch → Weather: on or off (on to begin with), and "Fill in the weather for older reports", which fetches the weather for every report without any from Open-Meteo's archive (back to 1940), a year per request, at where the phone is now.
- Search: rain, snow, sunny, fog, thunder, drizzle, cloudy, hot, cold (and similar words) find days with that weather as well as reports mentioning the word, and combine with other words ("golf rain"). Those days show the weather, highlighted, in the results.
- The debrief adds "Conditions in the field": wet days, the hottest and the coldest.
- Kept in a new `weather` table (database version 7), in the backup file (optional `weather` list, so older versions of the app still read it) and as a fourth "Weather" column on the spreadsheet's Diary sheet.

### Typing a report with the keyboard up (fix)
- The keyboard used to squeeze the typing box to nothing: the page made room for the keyboard *and* the tab bar beneath it, and the date, swim, photo and Report-in rows took the rest.
- Now the page makes room for the keyboard only once, and while the keyboard is up it shows just the report (the FILE line still names the date). Everything comes back when the keyboard goes away.
- A device test (`TypingTest`) types with the on-screen keyboard showing and checks the box is at least 120dp tall and sits fully above the keyboard.

### "Finished" button on the report
- While Dad is writing (keyboard up, or the typing box still selected) a big gold **Finished: file the report** button sits under the report.
- Tapping it saves straight away, stops the microphone, puts the keyboard away and brings the rest of the page back. The SECURED stamp thumps down again and the line under the report says **Report filed** for a few seconds (read out by TalkBack).
- Saving still happens by itself as before: the button is reassurance, not a requirement.
- Covered by `TypingTest` on the emulator (saved to the database, keyboard gone, button above the keyboard) and the screenshot walk (01a, 01a2).

## 6. Importing the starting data

**Chosen approach: convert on a computer, load the file in the app.**

The repository is public, so Dad's diary text can't be built into the app or
committed. Instead:

1. `tools/import_xlsx.py` (openpyxl) reads `Diary.xlsx`:
   - Diary: skips blank entries, keeps dates as ISO strings, and merges duplicate-date rows into one entry (joined with ` / `).
   - Exercise: works out `=N*25` formulas to metres, stores the lengths too, and skips zero distances and the SUM/total rows.
   - Sayings: imports each non-empty row of "Ste P Sayings" in order.
   - Prints totals per year so they can be checked against §2.
2. It writes `private/diary-import.json` (git-ignored). This is the same JSON format the app's backup export will use (§7).
3. The file is sent to the phone. On first launch the app offers **Load diary file**, which replaces the database contents in one transaction.

Result on the real spreadsheet: 2,605 diary entries (2017-08-19 to 2025-06-12), 408 swims totalling 610,120 m, and 35 sayings.

## 7. Backup and export

- **Android Auto Backup** (to Dad's Google account) turned on for the database. This is free and needs no setup on his side.
- **Send diary as Excel file** (Settings): an .xlsx laid out like the original spreadsheet (Diary, Exercise with correct yearly totals, Ste P Sayings), shared through the phone's Share menu: email, WhatsApp, Drive.
- **Save a backup file / Restore from a backup file**: the §6 JSON format, so the data is never locked in the app.
- Exporting now and then is how you'll see his diary and swims. There's no cloud sync, by choice.

---

## 8. Build phases

| Phase | Deliverable | Rough effort |
|---|---|---|
| 0 ✅ | Project skeleton, CI building an APK, import script and in-app file import | 0.5 day |
| 1 ✅ | Room DB, Today screen with typing and autosave, date navigation | 1 day |
| 2 ✅ | **Dictation** (continuous, live, append, voice punctuation) | 1 day |
| 3 ✅ | Diary search (FTS, highlights) and browse list, entry view | 1 day |
| 4 ✅ | Swim input (metres/lengths), swim list, totals, chart | 1 day |
| 5 ✅ | Sayings list, settings, export to CSV/XLSX, backups, large-text and accessibility pass | 0.5–1 day |
| 6 | Test on a real phone with Dad, then adjust button sizes and wording | ongoing |
| 7 ✅ | Golf: nearby courses, scorecards, rounds, handicap comparison, rating out of 10 | 1 day |
| 8 ✅ | SOS: nearest Joseph Holt pub, with Google Maps directions | 0.5 day |
| 9 ✅ | Daily reminder: an evening nudge if today's report isn't filed | 0.5 day |

**Install:** download the APK from GitHub Actions, then sideload it onto Dad's phone (allow "install unknown apps" once). The Play Store isn't needed for one user. Google Play internal testing is an option if you want automatic updates.

---

## 9. Decisions

| Question | Decision |
|---|---|
| "Ste P Sayings" sheet | Imported as a separate **Sayings** list that he can add to |
| Duplicate dates | **Merged** into one entry per day |
| Your access | **Occasional export** to Excel. No cloud sync. |
| Exercise types | **Swimming only** |
| Golf: where the 20 miles is measured from | The **phone's live location** |
| Golf: course data | **OpenStreetMap**, with Dad filling in the gaps from the scorecard |
| Golf: "rating" | The **official course rating and slope** (WHS), plus his own rating out of 10 |
| Golf: rounds | **Several rounds per course**, each with its date, score and handicap |

Still open: **Dad's phone model and Android version.** Offline dictation needs Android 13+ or a recent Google app/Gboard. The app works on Android 8+ either way and falls back to online recognition.
