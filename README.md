# MediTrack

Native Android medicine tracker (Kotlin, Jetpack Compose, Room, DataStore) with an Apple-inspired design system.
Works on Android 5.0 and newer.

<p>
  <img src="app/screenshots/00_welcome_light.png" width="200" />
  <img src="app/screenshots/01_today_light.png" width="200" />
  <img src="app/screenshots/06_today_dark.png" width="200" />
  <img src="app/screenshots/05_settings_light.png" width="200" />
</p>

## Install

Download the latest `MediTrack-x.y.z.apk` from [Releases](https://github.com/advik-srivastava/MediTrack/releases) and open it on your phone.
From 1.2.0 on, the app checks this repo on launch and offers new versions itself (Settings → Check for updates).

## Publishing an update

```
.elease.ps1 1.3.0 -Notes "- What changed`n- Another change"
```

This bumps the version, runs the tests, builds a signed APK, commits, tags `v1.3.0`, pushes and creates the GitHub release.
Lines starting with `- ` show up in the app's "What's new" sheet.
Releases must be signed with the key in `keystore/` (not in git; keep a backup), or phones will refuse to update.

## Build

Open the folder in Android Studio (Ladybug or newer) and run, or:

```
./gradlew :app:assembleDebug        # APK → app/build/outputs/apk/debug/
./gradlew :app:assembleRelease      # signed APK (needs keystore.properties)
./gradlew :app:testDebugUnitTest    # schedule logic tests + screenshot renders → app/screenshots/
```

`local.properties` points at the SDK on the machine that generated it; Android Studio rewrites it for yours.

## Structure

| Area | Files |
| --- | --- |
| Design tokens | `ui/theme/` — `AppColors` (light, OLED dark, graphite dark, 7 accents + custom), `AppTypography` (Inter / Inter Display), `AppSpacing`, `AppShapes`, `Motion`, `Haptics`, `MediTrackTheme` |
| Components | `ui/components/` — `PremiumCard`, `GroupedSection`, `ListRow`, `ToggleRow`, `MedicineRow`, `ApplicationsRow`, `CompletionControl`, `ProgressRing`, `PrimaryButton`, `SecondaryButton`, `SegmentedControl`, `WheelTimePicker`, `PremiumBottomNavigation`, `PremiumBottomSheet`, `TreatmentCard` |
| Screens | `ui/screens/` — Today, Treatments, Treatment detail, Add/Edit medicine, History, Settings (with `AppearanceSelector`), SOS `AlarmScreen` |
| Data | `data/` — Room entities and DAOs, `MedRepository` (single source for every screen and the alarm), `SettingsRepository` (DataStore) |
| Alarms | `alarm/` — `AlarmScheduler` (`setAlarmClock`, re-planned on every change, boot, time and time-zone change), `AlarmReceiver`, `AlarmService` (foreground sound + vibration), `AlarmController` (snooze, dismiss sound, SOS repeats), `AlarmActivity` (shown over the lock screen with `showWhenLocked`; never dismisses the keyguard) |

## Design decisions worth knowing

- **Font**: SF Pro's licence does not allow shipping it in an Android app, so the app bundles Inter and Inter Display (SIL Open Font License, see `INTER-FONT-LICENSE.txt`). Counts and times use tabular figures.
- **Contrast over exact hex values**: a few colours in the brief miss 4.5:1 for small text, so they were adjusted. Light accent and success `#248A3D` → `#1E7B34` (5.3:1 on white); light info `#007AFF` → `#0062CC`; dark Ocean, Amethyst and Rose accents lightened so they hold 4.5:1 on dark cards. Bright dark-mode accents get black button text (green `#30D158` with white text is only 2.0:1).
- **Custom accent**: keeps the chosen hue and moves lightness until it reaches 4.5:1 in each appearance. Success, warning and SOS colours are never replaced.
- **Frosted tab bar**: real backdrop blur (Haze) on Android 12+, solid surface below that or when Reduce transparency is on.
- **Capitalisation**: sentence case throughout, matching Android.
- **Icons**: Material Symbols outlined (unselected) and filled (selected), Apache 2.0. No SF Symbols.
