# Logbook

A personal Android app for three things: **what you lifted, what you ate, and how far you walked.**
It exists for progressive overload: every time you open an exercise, last session's sets sit right
above a pre-filled input, so you always know the number to beat.

Everything stays on your phone. The app has no internet permission at all.

---

## Quick start

1. **Double-click `build.bat`.** It builds the app and puts it at `dist\Logbook.apk`.
2. **Install it on your phone**, either way:
   - With USB debugging on and the phone plugged in, `build.bat` installs it for you.
   - Otherwise, copy `dist\Logbook.apk` to the phone (USB, or upload to your own Drive) and tap it.
     Android asks once to allow installs from that app; say yes.
3. **Open Logbook → Steps → Allow step access.** That's the only permission it asks for.

To update later, run `build.bat` again and install over the top. Your data stays.

> **Keep `%USERPROFILE%\.logbook\` safe** (copy it to a USB stick or your Drive).
> It holds the key the app is signed with. Android only installs an update over an app signed with
> the same key; without it you would have to uninstall (and lose the on-phone data) to update.

---

## Detailed setup

**Needs:** Windows, the Android SDK (installed with Android Studio) at `%LOCALAPPDATA%\Android\Sdk`
with platform 36, and a JDK 17 or newer. Gradle downloads itself.

```bat
gradlew.bat assembleRelease          :: app\build\outputs\apk\release\app-release.apk
gradlew.bat assembleDebug            :: debug build, signed with the machine's debug key
```

**Signing.** Release builds read `%USERPROFILE%\.logbook\keystore.properties`
(or the path in the `LOGBOOK_KEYSTORE_PROPS` environment variable):

```properties
storeFile=C:/Users/you/.logbook/release.jks
storePassword=...
keyAlias=logbook
keyPassword=...
```

Create one with `keytool -genkeypair -keystore release.jks -alias logbook -keyalg RSA -keysize 4096 -validity 36500`.
Without it, release builds fall back to the debug key.

**Your starting data.** The `data/` folder (ignored by git) is bundled into the APK and imported once,
on first launch. Every file is optional; without `data/` the app simply starts empty.

| File | Columns |
| --- | --- |
| `foods.csv` | name, kind, per, unit, kcal, protein_g, carbs_g, fat_g, fiber_g, default_amount, notes |
| `exercises.csv` | name, group |
| `workout_sets.csv` | date, exercise, weight_kg, reps |
| `food_log.csv` | date, time, food, amount, unit, kcal, protein_g, carbs_g, fat_g |
| `steps.csv` | date, steps |
| `targets.csv` | key, value (`kcal_min`, `kcal_max`, `protein_min`, `protein_max`, `steps_target`) |

`per` is 100 for foods measured in g or ml and 1 for `piece` or `serving`.
The export (Settings → Export) writes the same formats, so an export can seed a fresh install.

---

## How it works

**Today** shows one card per tracker. **Train**, **Food** and **Steps** are the trackers.

- **Train.** Pick an exercise (most recent first, or type to create one). The screen shows last
  session's sets and your best set, then a weight/reps input pre-filled from your last set today,
  or from last session's first set. Each logged set is compared with the same set last time:
  `= last`, **Beat last**, or **Best ever** (new highest estimated 1-rep max). Tap a set to edit or delete it.
  0 kg is valid: empty bar, bodyweight or the lightest stack.
- **Food.** Pick from your foods (most eaten first; search matches every word, so `chi co` finds
  *Chicken Breast (cooked)*). The usual amount is pre-filled and calories/protein update as you type.
  Each entry stores its own nutrition, so editing a food later never rewrites past days.
- **Steps.** Read from Health Connect, which on Android 14+ counts steps itself with the phone's
  low-power step sensor. The app reads when you open it and keeps each day's total, so history
  outlives Health Connect's 30-day read window. Nothing runs in the background.

### Architecture

```
app/src/main/java/app/logbook/
  core/        Db.kt (Room tables + queries), Seed.kt, Csv.kt, Targets.kt, Format.kt, Module.kt
  design/      Tokens.kt (colour, type, spacing), Components.kt
  feature/
    workout/   WorkoutModule.kt
    food/      FoodModule.kt
    steps/     StepsModule.kt, StepsRepo.kt (Health Connect)
    settings/  SettingsScreen.kt (targets, export)
  Modules.kt   the list of trackers
  MainActivity.kt  bottom bar, navigation, Today screen
```

Kotlin, Jetpack Compose, Room, Health Connect client 1.1. Min Android 14 (Health Connect is built in).

### Adding a tracker (the extension seam)

Each tracker is one `TrackerModule` (`core/Module.kt`): a tab, its sub-screens, a Today card,
and its share of the CSV export. To add, say, body weight:

```kotlin
object WeightModule : TrackerModule {
    override val route = "weight"
    override val label = "Weight"
    override val icon = Icons.Filled.MonitorWeight
    @Composable override fun Screen(nav: NavController) { /* list + add */ }
    @Composable override fun TodayCard(onOpen: () -> Unit) { /* latest weight */ }
    override suspend fun export() = listOf(CsvTable("weight.csv", listOf("date", "kg"), rows))
}
```

then add `WeightModule` to `modules` in `Modules.kt`, and its table to `LogbookDb`
(bump the version and add a Room migration, so existing data is kept).

---

## Design choices, and why

- **Dark only.** Used in gym lighting, on an OLED screen.
- **Colour is meaning.** Orange is only for things you can do and "you improved".
  Green means inside your target range, amber means above it. Below range stays neutral:
  "not yet" isn't an alarm. Everything else is greyscale.
- **Numbers never jiggle.** All figures use tabular digits, and the "Last time" panel keeps
  its height when you log a new best, so the Log button never jumps under your thumb.
- **Ranges, not single targets,** for calories and protein, matching how the targets were set.
- **Honest gaps.** Days with no step data are blank, not zero, and averages skip them.
- **Best set** compares sets by estimated one-rep max, Epley's formula `weight × (1 + reps / 30)`
  (Epley, 1985). It's an estimate, good for comparing your own sets, not a true max.
- **Steps via Health Connect.** On Android 14+ Health Connect counts steps on-device with the
  `TYPE_STEP_COUNTER` sensor once any app may read steps
  ([Android developers: Track steps](https://developer.android.com/health-and-fitness/health-connect/features/steps)).
  So the app needs no background service, wakelock or battery of its own.

## Data and privacy

- Stored in an on-phone database. No internet permission, so the app cannot send anything anywhere.
- Android's backup includes the database (encrypted, in your Google account's phone backup) and
  restores it when you reinstall on a new or reset phone.
- Settings → **Export** saves a `.zip` of CSV files.
- The only permission is reading your daily step count from Health Connect.
- The repository never contains your data: `data/`, APKs and signing keys are git-ignored.

## Measured (Android 15 emulator, 1080×2400, release build)

| | |
| --- | --- |
| APK size | 2.9 MB |
| Cold start | 0.39–0.42 s (3 runs) |
| Memory | about 31 MB PSS |
| CPU when idle | 0% (no background work) |

## Later (not built, on purpose)

- Body weight tracking (your sheet already has a Weight tab, a good first new module)
- Charts of an exercise's best set over time
- Barcode or food-database lookup
- Workout templates or routines
- A date picker for jumping far back (today: step back day by day)
- A step counter of its own, only if Health Connect ever stops counting on this phone
