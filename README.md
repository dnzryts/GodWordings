# Bible Wordings — Android app (English & தமிழ்)

A daily Bible companion: a verse shown over a picture every day, memorization practice, prayer reminders with guided prayer, a personal profile, and a notebook for sermons from pastors and fathers.

## Features

| Tab | What it does |
|---|---|
| **Today / இன்று** | Personal greeting with your name, today's verse on an illustrated picture card, "thought for today", favourite and share buttons |
| **Verses / வசனங்கள்** | All verses, filtered by topic (Love, Faith, Hope, Peace, Strength, Guidance, Comfort, Praise) or by favourites |
| **Learn / கற்றல்** | Memorize mode: 4 levels that hide more and more words (Tamil-aware first-letter hints); tap a hidden word to peek |
| **Pray / ஜெபம்** | Several daily prayer reminder times, a 4-step guided prayer (A.C.T.S.), the Lord's Prayer, and prayer tips |
| **Notes / குறிப்புகள்** | Sermon notes (preacher, church, scripture, key points) and prayer requests you can mark as answered |
| **Profile** (top-right icon) | Name, church/parish, pastor/father, baptism date, life verse, stats, language, "show both languages", daily verse time |

- The **தமிழ் / EN** button in the top bar switches the language instantly.
- **Notifications:** the daily verse at your chosen time, plus a reminder at each prayer time. Tapping a notification opens Today or Pray.
- Everything is stored on the phone. There's no account and no internet needed.

## Build & run

1. Install **Android Studio** (Ladybug or newer).
2. Use **File → Open** to open this `BibleWordings` folder, then let Gradle sync.
3. Connect a phone with USB debugging on (or start an emulator), then press **Run ▶**.
4. To get an installable APK, use **Build → Build App Bundle(s)/APK(s) → Build APK(s)**.

Requirements: Android 8.0+ (minSdk 26), targetSdk 35, Kotlin 2.0, Jetpack Compose (Material 3), WorkManager, DataStore.

## Project layout

```
app/src/main/
  assets/verses.json          ← all verses, topics, daily thoughts (EN + TA)
  java/com/biblewordings/app/
    data/      Models, VerseRepository, Prefs (profile/settings), NotesRepository, PrayerGuide
    notify/    Notifications, ReminderWorker, Scheduler (daily verse + prayer times)
    ui/        AppRoot (tabs), Today, Verses, Learn, Pray, Notes, Profile, Scenes (pictures), Theme
```

## Adding more verses

Add entries to `assets/verses.json`:

```json
{ "id": 32, "topic": "hope", "ref_en": "Psalm 30:5", "ref_ta": "சங்கீதம் 30:5",
  "en": "…", "ta": "…" }
```

The daily verse cycles through the list by day of year, so adding up to 366 verses gives a different verse every day.

## Pictures

The backgrounds (sunrise, mountains, sea, night sky, meadow) are drawn in code, so they need no image files and raise no licensing questions. Each topic picks a scene in `verses.json`. To use real photos, add images to `res/drawable/` and replace `SceneBackground` in `ui/Scenes.kt` with an `Image(painterResource(...))`.

## ⚠️ Before publishing

- **Proofread the Tamil text.** The verses follow the Tamil Union Version wording, but they were typed in, not copied from an official file. Have a Tamil reader check them against a printed Bible.
- **Licensing:** the KJV (English) is public domain. The Tamil Union Version is published by the Bible Society of India. Check their terms, or use a public-domain Tamil text, before you put the app on the Play Store.
- Replace the placeholder launcher icon (`res/drawable/ic_launcher_foreground.xml`) with your own artwork.
- Battery-saver modes may delay reminders by a few minutes. That's normal for WorkManager.

## Download the APK

Every push to `main` builds the app with GitHub Actions (`.github/workflows/build-apk.yml`).
Get the APK from the **Releases** page of this repo (or from the workflow run's artifacts).
On your phone, allow "Install unknown apps" for your browser or file manager, then open the APK.

## Release signing

Release builds are signed with Dinesh Kumar's key. The key is **not** in this repo: GitHub Actions reads it from these repository secrets (Settings → Secrets and variables → Actions):

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | the `.jks` file, base64-encoded |
| `KEYSTORE_PASSWORD` | keystore password |
| `KEY_PASSWORD` | key password (same as keystore password) |
| `KEY_ALIAS` | `godwordings` |

If the secrets are missing, the build still runs but is signed with a debug key. Keep a backup of the `.jks` file and its password. Without them you can't publish updates to an app that's already installed.
