# AI Equalizer 31-Band Rebuild

Clean-room Android rebuild of `AI Equalizer_1.62.apk` (package `com.arshilgenius.aiequilizer`) simplified into one focused DSP/equalizer screen. Nothing is compiled or tested on the VPS; the APK is built by the GitHub Actions workflow in `.github/workflows/build.yml`.

## Current behavior

- Single main screen: master EQ toggle, DSP status line, Reset button, real-time EQ curve Canvas, and 31 vertical sliders.
- Only one band mode: 31 bands with fixed frequencies in Hz:
  `20, 25, 31.5, 40, 50, 63, 80, 100, 125, 160, 200, 250, 315, 400, 500, 630, 800, 1000, 1250, 1600, 2000, 2500, 3150, 4000, 5000, 6300, 8000, 10000, 12500, 16000, 20000`.
- Frequency labels under sliders: `31.5`, `125`, `1k`, `2.5k`, `12.5k`, `20k`, etc.
- Each band has a vertical `-15 dB .. +15 dB` slider. The slider row scrolls horizontally.
- The Canvas graph draws the 0 dB center line, the 31-point EQ curve, and a point per band. It updates immediately when sliders move.
- `MainViewModel` stores the 31 gains in Compose snapshot state (`mutableStateListOf<Float>`). Moving a slider updates that state, applies the same band index/frequency/gain to DynamicsProcessing pre-EQ, and persists the values.

## DSP path

- `AudioProcessingManager` uses `DynamicsProcessing.Config.Builder(0, 2, preEq=true, 31, mbc=false, 0, postEq=false, 0, limiter=false)`.
- Effect priority is `1000` and the default effect session is `0` (global mix).
- Every pre-EQ band is configured with `EqBand(true, frequency, gain)` for the exact 31-band frequency list.
- Master toggle creates the effect for session 0, applies all 31 gains, enables the effect, and starts `AudioProcessingService` as a foreground service. Turning it off disables/releases the effect and stops the service.
- `AudioSessionReceiver` handles both `OPEN_AUDIO_EFFECT_CONTROL_SESSION` and `CLOSE_AUDIO_EFFECT_CONTROL_SESSION`. Opening a session releases the global-session effect and attaches a new effect to the player session with the same 31 gains; closing that session releases it and restores the session-0 global effect when EQ is enabled.
- The service registers the session receiver with `RECEIVER_EXPORTED` on API 33+ so player session broadcasts are actually received.
- DSP errors are caught and reported in the UI status line (`ACTIVE` / `INACTIVE` / `FAILED`, plus session id and error detail).
- `MODIFY_AUDIO_SETTINGS` is present in the manifest.
- Gains and enabled state are persisted through `PreferenceManager` (`pref_bands = 31`, `pref_equalizer_enabled`, `pref_equalizer_values`). On app start, values are restored and immediately applied when enabled.

## Root cause of the previous non-working graph/DSP

- The old main screen had no Canvas graph at all; it only had sliders inside a multi-tab UI.
- `AudioProcessingManager.applyAllEffectParams()` returned early when `activeSessionId == 0`, so the global mix session 0 never received an effect. The effect was only created after a non-zero session arrived.
- `initializeEffectsLocked()` never enabled the created `DynamicsProcessing` effect, so even a created effect stayed off.
- The service registered the audio-session receiver with `RECEIVER_NOT_EXPORTED`/`runCatching` on API 33+, and the receiver ignored `CLOSE_AUDIO_EFFECT_CONTROL_SESSION`.
- The old band count defaulted to 12, and slider updates went through an async mutex/state path gated by master/session conditions instead of directly applying the same band index to pre-EQ.

## Files still present

`RecapActivity.kt`, `RecapNotificationListener.kt`, `ThemeMode.kt`, and the larger model/preference classes remain in the source tree for compatibility with older files, but the main UI no longer references tabs, Effects, Profiles, Settings, Recap, themes, presets, or backup paths. Ads, billing, analytics, and PairIP remain deliberately excluded.

## Build

Push the repo and let `.github/workflows/build.yml` run `gradle :app:assembleDebug` with JDK 17 and Gradle 8.11.1.

- After creating/enabling DynamicsProcessing, `hasControl()` is checked; if control is unavailable the UI reports DSP `FAILED` with a clear message instead of `ACTIVE`.
