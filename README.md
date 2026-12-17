# AI Equalizer 31-Band Rebuild

Clean-room Android rebuild of `AI Equalizer_1.62.apk`, now using package `com.aiequalizer.hck` and simplified into one focused DSP/equalizer screen. Nothing is compiled or tested on the VPS; builds go through the GitHub Actions workflow in `.github/workflows/build.yml`.

## Package rename / installation note

- Application package/namespace is `com.aiequalizer.hck` (source folders under `com/aiequalizer/hck`, Gradle `namespace` and `applicationId`, manifest components, Kotlin package declarations, and docs).
- App name remains **AI Equalizer**.
- Because the package changed, an APK built from this source installs as a **separate app** from any earlier build using the previous package id. Old SharedPreferences data from the previous package is **not migrated/carried over**; the new package starts with its own fresh preferences.

## Main screen

- One vertically scrollable screen with:
  - master EQ switch and DSP status line (`ACTIVE` / `INACTIVE` / `FAILED`, session id, error detail),
  - Reset button,
  - tall real-time EQ curve Canvas with `+48 dB / 0 dB / -48 dB` scale labels, 0 dB line, curve, and point per band,
  - Live Spectrum panel with toggle and status,
  - horizontal-scroll row of 31 tall custom vertical faders,
  - Profiles section,
  - Limiter section below the equalizer/profile area.
- Only one band mode: 31 bands with exact frequencies in Hz:
  `20, 25, 31.5, 40, 50, 63, 80, 100, 125, 160, 200, 250, 315, 400, 500, 630, 800, 1000, 1250, 1600, 2000, 2500, 3150, 4000, 5000, 6300, 8000, 10000, 12500, 16000, 20000`.
- Frequency labels under faders: `31.5`, `125`, `1k`, `2.5k`, `12.5k`, `20k`, etc.
- Custom faders replace the old rotated Material Slider: consistent wide columns, dB value on top, straight tall vertical track with 0 dB center mark, fill from center to value, clear handle at value, aligned frequency label underneath. Drag is vertical with precision, directly updates Compose snapshot state, the Canvas curve, and DynamicsProcessing pre-EQ for the same band index. The slider row remains horizontally scrollable and is taller/larger for easier one-hand use.
- Gain range per band is **-48 dB .. +48 dB** in fader, graph scale/labels, state, persistence (old values clamped to the new range), and pre-EQ application. The UI sends the chosen gain as-is to `EqBand`; be aware that the Android framework/DynamicsProcessing implementation may internally limit the effective gain below ±48 dB depending on device/version. The UI intentionally exposes up to +48 dB as requested.
- `MainViewModel` stores the 31 gains and spectrum bars in Compose snapshot state (`mutableStateListOf<Float>`).

## DSP path

- `AudioProcessingManager` uses `DynamicsProcessing.Config.Builder(0, 2, preEq=true, 31, mbc=false, 0, postEq=false, 0, limiter=true)` and effect priority `1000`.
- Default effect session is `0` (global mix). Every pre-EQ band is configured with `EqBand(true, frequency, gain)` for the exact 31-band list.
- Master toggle creates/enables the effect for session 0, applies all 31 gains + limiter settings, and starts `AudioProcessingService` as a foreground service. Turning it off disables/releases the effect and stops the service.
- `AudioSessionReceiver` handles both `OPEN_AUDIO_EFFECT_CONTROL_SESSION` and `CLOSE_AUDIO_EFFECT_CONTROL_SESSION`; opening a player session attaches the effect to that session and closing releases it and restores session-0 global effect when enabled. The service registers the receiver with `RECEIVER_EXPORTED` on API 33+.
- After creating/enabling DynamicsProcessing, `hasControl()` is checked; if control is unavailable or limiter/EQ setup throws, the UI reports DSP `FAILED` with a clear message instead of `ACTIVE`.
- `MODIFY_AUDIO_SETTINGS` and `RECORD_AUDIO` are declared in the manifest.

## Limiter

- DynamicsProcessing limiter stage is enabled in the config.
- UI has an enable toggle and horizontal threshold slider from **-30 dB to 0 dB** (default -3 dB). Changes apply immediately to the active DSP via `DynamicsProcessing.Limiter` and are persisted through the existing limiter preference keys.
- Limiter enabled/threshold are saved in profiles and restored when loading a profile.
- If limiter configuration/applying fails, DSP status becomes `FAILED` with a `Limiter: ...` message rather than falsely reporting active.

## Profiles

- Persistent named profiles stored via `PreferenceManager` (`eq_profiles_31`, simple JSON array with name, 31 gains, limiter enabled, limiter threshold).
- Built-in **Flat** profile (all 31 gains 0 dB, limiter off/default threshold) is always present and cannot be deleted or overwritten.
- Save current settings as a named profile; duplicate non-Flat names (case-insensitive) are clearly overwritten and reported. Update Active or per-profile Update overwrites that profile with current settings. Delete removes non-Flat profiles.
- Loading a profile immediately updates faders, EQ graph, limiter controls, and DSP. Active profile name is shown; manual slider/limiter changes after load mark it `(modified)` without altering the stored profile until explicitly saved/updated.
- Corrupt/unreadable profile JSON falls back cleanly to built-in Flat without crashing.

## Live spectrum

- Uses Android `Visualizer` API attached to the same session id as the active DynamicsProcessing effect (`currentSession`, default 0 global mix; updates when player session opens/closes).
- Toggle is off by default. `RECORD_AUDIO` is requested only when the user turns the spectrum toggle on; if denied or if `Visualizer` is unavailable, a clear status is shown (`Permission denied` / `Unavailable: ...`) and the equalizer keeps working without crashing.
- 31 log-spaced spectrum bars are aligned with the 31 EQ bands and drawn in a tall panel above the sliders.
- `Visualizer` is released when the feature is turned off, when the activity stops, and when the ViewModel is cleared.

## Other files

`RecapActivity.kt`, `RecapNotificationListener.kt`, `ThemeMode.kt`, and larger legacy model/preference classes remain for compatibility with older files, but the main UI does not reference tabs, Effects, Profiles(old), Settings, Recap, theme selectors, presets(old), or backup paths. Ads, billing, analytics, and PairIP remain excluded.

## Build

GitHub Actions workflow `.github/workflows/build.yml` builds the release APK with JDK 17 and the Gradle 9.3.1 wrapper, aligned with DeemXray. No keystore env is configured, so the APK is unsigned.
