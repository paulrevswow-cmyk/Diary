# Mission Log (Diary)

A simple, spy-themed Android app for Dad: dictate a diary entry, search old entries, log
the metres swum each day, keep track of golf (nearby courses, rounds against his handicap), and
find the nearest Joseph Holt pub in an emergency (SOS), with an optional evening reminder to
file the day's report. See [PLAN.md](PLAN.md) for the full plan.

> **This repository is public.** Diary text, the spreadsheet and the signing key
> must never be committed. `.gitignore` blocks `*.xlsx`, `private/`, `*.jks` and
> import/backup JSON files.

## Getting the app

Every push builds the app on GitHub Actions. Open the repository's **Actions** tab,
pick the latest **Build app** run, and download the **Diary-app-N** file at the
bottom (it's a zip with the `.apk` inside).

On the phone: open the `.apk`, allow "Install unknown apps" for the app you opened
it with (Files, Chrome, Gmail…), then tap **Install**.

### One-time: add the signing key

Builds are only properly signed once these four repository secrets exist
(**Settings → Secrets and variables → Actions → New repository secret**):

| Secret | Value |
|---|---|
| `DIARY_KEYSTORE_BASE64` | the keystore file, base64-encoded |
| `DIARY_KEYSTORE_PASSWORD` | keystore password |
| `DIARY_KEY_ALIAS` | `diary` |
| `DIARY_KEY_PASSWORD` | key password |

Every update has to be signed with the same key to install over the previous
version without losing data. Keep the keystore safe and offline.

Without the secrets, CI uploads a `…-TEST-ONLY.apk` debug build. It's fine for trying
the app out, but **don't install it on Dad's phone**: the signed app won't install
over it without uninstalling first, which deletes the app's data.

## Loading the old diary

The spreadsheet is turned into an import file on a computer, then loaded in the app:

```bash
pip install -r tools/requirements.txt
python3 tools/import_xlsx.py path/to/Diary.xlsx private/diary-import.json
```

Send `private/diary-import.json` to the phone (email, WhatsApp, Drive…). On first
launch the app shows **Load the mission file**: tap it and pick the file.

The converter:
- merges diary rows that share a date into one entry (joined with ` / `),
- works out distances written as formulas such as `=46*25`, and keeps the lengths,
- skips blank entries, zero distances and the spreadsheet's yearly total rows,
- brings in the "Ste P Sayings" sheet as a separate list.

## Getting a copy of Dad's diary

In the app: **Files** tab → ⋮ → **Q Branch: settings and backup** → **Send the files to
HQ (Excel)**, then pick email or WhatsApp. **Save a secret backup** writes a file that
**Restore from a secret backup** loads back (for example onto a new phone). The phone also backs the app up
to its Google account automatically when Google backup is on.

## Development

Kotlin, Jetpack Compose, Room (SQLite with full-text search), minSdk 26.

```bash
./gradlew testDebugUnitTest assembleDebug
```

```bash
python3 -m unittest tools/test_import_xlsx.py
```

`PrivateFileTest` also checks the real `private/diary-import.json` when it exists
locally. It is skipped in CI.

To render the main screens to PNGs without a phone (Robolectric; downloads large Android
images the first time):

```bash
./gradlew testDebugUnitTest -Pscreenshots --tests '*ScreenshotTest*'
```

Images are written to `app/build/screenshots/`.
