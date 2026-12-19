# AI Equalizer 31-Band Rebuild

Clean-room Android rebuild of `AI Equalizer_1.62.apk`, now using package `com.aiequalizer.hck` and simplified into one focused DSP/equalizer screen. Nothing is compiled or tested on the VPS; builds go through the GitHub Actions workflow in `.github/workflows/build.yml`.

## Package rename / installation note

- Application package/namespace is `com.aiequalizer.hck` (source folders under `com/aiequalizer/hck`, Gradle `namespace` and `applicationId`, manifest components, Kotlin package declarations, and docs).
- App name remains **AI Equalizer**.
- Because the package changed, an APK built from this source installs as a **separate app** from any earlier build using the previous package id. Old SharedPreferences data from the previous package is **not migrated/carried over**; the new package starts with its own fresh preferences.

## Main screen

- One vertically scrollable screen in this order:
  1. header + master EQ switch,
  2. DSP status line (`ACTIVE` / `INACTIVE` / `FAILED`, session id, active frame duration readback/fallback info, error detail),
  3. collapsible Profiles section (compact header showing active profile and `(modified)`; expanded controls use a profile dropdown with a compact Load/Update/Delete action row),
  4. feature visibility chips (`Profiles On/Off`, `Graph On/Off`, `Spectrum On/Off`, `Limiter On/Off`, `Noise Gate On/Off`),
  5. EQ graph card (about 190dp tall, `+48 dB / 0 dB / -48 dB` scale labels, 0 dB line, curve, point per band),
  6. Live Spectrum card,
  7. tall 31-band fader card,
  8. Limiter card,
  9. Noise Gate card.
- Display chips and Profiles/Graph/Spectrum/Limiter/Noise Gate visibility are persisted in SharedPreferences. They are display-only: hiding Spectrum does not stop spectrum capture, and hiding Limiter/Noise Gate/Profiles/Graph does not change DSP state.
- Tapping a dB label above a fader opens manual numeric input for that band: band frequency, signed decimal field accepting dot or comma (`+12.5`, `-3,5`, `0`), validation for `-48..+48 dB`, quick step buttons `-1 / -0.1 / +0.1 / +1`, Apply, Cancel, and decimal numeric keyboard. Apply uses the same `updateBandGain` path as dragging.
- Limiter values (Threshold, Attack, Release, Ratio, Post Gain) are shown as colored tap-friendly value chips (8dp vertical padding) above their sliders. Manual numeric formatting preserves up to 3 decimals (trimmed) so values like Attack 0.15 ms reopen as 0.15 rather than 0.2; Attack quick steps are `-1 / -0.1 / +0.1 / +1`. Tapping any chip opens a generic manual numeric dialog (`ManualNumberDialog`) with parameter title, signed decimal input accepting dot/comma, exact range validation against `AudioProcessingManager` constants, clear error text, Apply/Cancel, decimal keyboard, and per-parameter step buttons. Apply goes through `updateLimiterThreshold/updateLimiterAttackTime/updateLimiterReleaseTime/updateLimiterRatio/updateLimiterPostGain` so DSP, prefs, profile-modified flag, and spectrum update. Post Gain remains tappable while Auto-gain is ON; the dialog shows the current auto-computed value and explains that applying manual input disables Auto-gain and applies the entered manual value.
- EQ graph height is ~190dp; faders remain tall (330dp row, 56dp aligned columns), labels are aligned and non-overlapping.
- Only one band mode: 31 bands with exact frequencies in Hz:
  `20, 25, 31.5, 40, 50, 63, 80, 100, 125, 160, 200, 250, 315, 400, 500, 630, 800, 1000, 1250, 1600, 2000, 2500, 3150, 4000, 5000, 6300, 8000, 10000, 12500, 16000, 20000`.
- Frequency labels under faders: `31.5`, `125`, `1k`, `2.5k`, `12.5k`, `20k`, etc.
- Custom faders replace the old rotated Material Slider: consistent wide columns, dB value on top, straight tall vertical track with 0 dB center mark, fill from center to value, clear handle at value, aligned frequency label underneath. Drag is vertical with precision, directly updates Compose snapshot state, the Canvas curve, and DynamicsProcessing pre-EQ for the same band index. The slider row remains horizontally scrollable and is taller/larger for easier one-hand use.
- Gain range per band is **-48 dB .. +48 dB** in fader, graph scale/labels, state, persistence (old values clamped to the new range), and pre-EQ application. The UI sends the chosen gain as-is to `EqBand`; be aware that the Android framework/DynamicsProcessing implementation may internally limit the effective gain below ±48 dB depending on device/version. The UI intentionally exposes up to +48 dB as requested.
- `MainViewModel` stores the 31 gains and spectrum bars in Compose snapshot state (`mutableStateListOf<Float>`).

## DSP path

- `AudioProcessingManager` uses `DynamicsProcessing.Config.Builder(DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2, preEq=true, 31, mbc=true, 1, postEq=false, 0, limiter=true)` and effect priority `1000`. The variant is explicitly the frequency-resolution variant (0); the time-resolution variant is not used. The single MBC band carries the Noise Gate.
- Preferred frame duration is `PREFERRED_FRAME_DURATION_MS = 50` ms via `setPreferredFrameDuration(50)` (the framework default is 10 ms). 50 ms is one full period of the 20 Hz band, giving the low bands more frequency resolution at the cost of higher latency and slower limiter/Noise Gate response. `FREQUENCIES`, per-band gains, and stage layout are unchanged; there is no low-band gain compensation and no duplicate PostEQ stage.
- Bounded retry order: (1) 50 ms with MBC, (2) default 10 ms with MBC, and (3) only when Noise Gate is off, 10 ms without MBC. This is a finite linear list (no recursive retry). If Noise Gate is on and MBC creation/apply fails on both frame durations, DSP reports `FAILED` with Noise Gate context instead of silently bypassing the gate (other stage failures also report `FAILED`); if Noise Gate is off and MBC fails, the no-MBC fallback keeps EQ/limiter working. The active status names the fallback used (frame fallback reason and/or `Noise Gate MBC unavailable`).
- After effect creation, `getConfig().getPreferredFrameDuration()` is read back for the status line. A readback exception falls back to the requested frame value for display and never marks DSP failed. If the 50 ms attempt is accepted but the readback differs from 50 ms, the device/HAL clamped the request (for example to 10 ms), which is shown as `Frame <actual> ms (requested 50 ms)`. If the 50 ms attempt fails and the 10 ms fallback is used, the status shows `Frame <actual> ms [fallback]` and the fallback reason. Later gain/limiter/Noise Gate updates keep the frame/fallback info while the effect stays active.
- Default effect session is `0` (global mix). Every pre-EQ band is configured with `EqBand(true, frequency, gain)` for the exact 31-band list.
- Master toggle creates/enables the effect for session 0, applies all 31 gains + Noise Gate MBC + limiter settings in Android stage order (pre-EQ -> MBC -> limiter), and starts `AudioProcessingService` as a foreground service. Turning it off disables/releases the effect and stops the service; Noise Gate settings remain saved and are reapplied when master/session changes.
- `AudioSessionReceiver` handles both `OPEN_AUDIO_EFFECT_CONTROL_SESSION` and `CLOSE_AUDIO_EFFECT_CONTROL_SESSION`; opening a player session attaches the effect to that session and closing releases it and restores session-0 global effect when enabled. The service registers the receiver with `RECEIVER_EXPORTED` on API 33+.
- After creating/enabling DynamicsProcessing, `hasControl()` is checked; if control is unavailable or EQ/Noise Gate/limiter setup throws, the UI reports DSP `FAILED` with a clear stage message instead of `ACTIVE`. A later successful EQ or limiter update does not mask a failed Noise Gate stage, and vice versa; the active frame/fallback status is retained.
- Honest tuning limit: this frame/variant change can improve low-frequency resolution on devices/HALs that accept the 50 ms request, but it cannot guarantee every band works. The first bands are extremely narrow (0-20 Hz, 20-25 Hz, 25-31.5 Hz), device speakers/HALs may clamp the frame duration or still not resolve very low frequencies, and only runtime testing on the boss's device can prove actual behavior.
- `MODIFY_AUDIO_SETTINGS` and `RECORD_AUDIO` are declared in the manifest.

## Limiter

- DynamicsProcessing limiter stage is enabled in the config and configured on all channels via `setLimiterAllChannelsTo(DynamicsProcessing.Limiter(true, enabled, linkGroup=0, attack, release, ratio, threshold, postGain))`.
- UI in the Limiter card has a separate enable switch (independent from the Limiter visibility chip) and sliders with readable value/unit labels for:
  - Threshold: `-30..0 dB` (default `-3 dB`)
  - Attack: `0.1..100 ms` (default `10 ms`)
  - Release: `10..1000 ms` (default `200 ms`)
  - Ratio: `1..20` (default `10`)
  - Post Gain: `-12..+12 dB` (default `0 dB`)
- **Auto-gain (extracted from target APK bytecode)**: in `AudioProcessingManager.applyAllEffectParams`, when auto-gain is enabled the post-gain is recomputed as `clamp((1 - 1/ratio) * abs(threshold), 0, 12)` dB, otherwise the stored manual post-gain is used. It is recalculated every time the effect parameters are applied (including when threshold or ratio changes). APK preference loading defaults `limiter_auto_gain` to `true` and the string table says "Default: on"; the q0 field initializer starts false before preferences load, so the effective default is **on**. UI shows the computed value and disables the manual Post Gain slider while Auto-gain is on, but the value chip remains tappable: applying manual Post Gain input turns Auto-gain off and applies the entered value.
- **Extracted from target APK** (`/root/reverse/AI Equalizer_1.62.apk`): default limiter values from q0 field initialization are threshold `-3`, attack `10`, release `200`, ratio `10`, post gain `0`, enabled `false`; APK strings label parameters as Threshold (dB), Attack (ms), Release (ms), Ratio, Post-gain (dB), Auto-gain default on, with typical hints `-3..-6 dB`, `1..10 ms`, `50..250 ms`, `8..20`, `0..6 dB`; auto-gain formula above; DynamicsProcessing apply path uses the same Limiter constructor parameter order; preference keys `limiter_enabled`, `limiter_threshold`, `limiter_ratio`, `limiter_attack_time`, `limiter_release_time`, `limiter_post_gain`, `limiter_auto_gain`.
- **Reconstructed/adapted**: exact slider min/max constants were not found in the targeted APK extraction, so the safe ranges above are used (matching boss requirement). Effective auto post-gain is bounded to `0..12 dB` matching the APK clamp constant.
- All limiter parameters including `limiterAutoGain` are saved in the existing `limiter_*` preferences, included in saved profiles, and exported/imported in profile JSON. Old JSON or old stored profiles lacking newer limiter fields (including missing auto-gain) load safely with defaults (`threshold -3`, `attack 10`, `release 200`, `ratio 10`, `postGain 0`, `autoGain true`).
- If limiter configuration/applying fails, DSP status becomes `FAILED` with a `Limiter: ...` message rather than falsely reporting active.

## Noise Gate

- Extracted from target APK `/root/reverse/AI Equalizer_1.62.apk`: the Noise Gate section follows Limiter. Default is disabled. UI order, ranges, defaults, and units are:
  - Threshold: `-90..0 dB` (default `-60 dB`)
  - Cutoff Frequency: `20..20000 Hz` (default `20 Hz`)
  - Attack: `0..1000 ms` (default `10 ms`)
  - Release: `0..5000 ms` (default `100 ms`)
  - Hold Time: `0..10000 ms` (default `200 ms`)
  - Ratio: `1..200:1` (default `20:1`)
  - Knee Width: `-96..0 dB` (default `-96 dB`)
  - Expander Threshold: `-120..-20 dB` (default `-90 dB`)
  - Expander Ratio: `0.1..1` (default `0.5`)
  - Pre Gain: `-12..+12 dB` (default `0 dB`)
  - Post Gain: `-12..+12 dB` (default `0 dB`)
- Target sliders are continuous. In this rebuild every Noise Gate value is also a tap-friendly chip opening the same manual numeric dialog pattern as Limiter/faders, with dot/comma decimal input, exact target-range validation, error text, Apply/Cancel, decimal keyboard, and per-parameter step buttons. Manual step sizes are a rebuild convenience, not target-extracted facts.
- Target DynamicsProcessing mapping is one MBC band: `MbcBand(true, cutoffFrequency, attackTime, releaseTime, ratio, threshold, kneeWidth, expanderThreshold, expanderRatio, preGain, postGain)` on all channels. The target `expanderThreshold` value is passed into Android's `MbcBand.noiseGateThreshold` parameter. When Noise Gate is off, the rebuild disables the MBC stage and writes the target disabled band `MbcBand(false, 20, 10, 100, 2, -60, 0, -90, 0.5, 0, 0)`.
- Cutoff Frequency is the upper limit of the single MBC band, exactly as in the target. The target default `20 Hz` therefore processes only the lowest band; set `20000 Hz` for full-range Noise Gate processing.
- Hold Time is extracted from the target UI/profile/preferences and is persisted/profiled here, but Android `DynamicsProcessing.MbcBand` has no hold parameter and the target also does not pass it to DSP. It is therefore stored, not applied to audio.
- Knee Width default/range are preserved from the target even though some Android HAL implementations may clamp or reject negative knee values; if the device rejects the MBC band while Noise Gate is on, DSP status becomes `FAILED` with a `Noise Gate: ...` message.
- Noise Gate settings use the target preference keys (`noise_gate_enabled`, `noise_gate_threshold`, `noise_gate_attack_time`, `noise_gate_release_time`, `noise_gate_hold_time`, `noise_gate_cutoff_frequency`, `noise_gate_ratio`, `noise_gate_knee_width`, `noise_gate_expander_threshold`, `noise_gate_expander_ratio`, `noise_gate_pre_gain`, `noise_gate_post_gain`), are included in saved profiles and profile JSON, and update live on slider/manual/profile changes for session 0 and player sessions. The Noise Gate visibility chip is display-only.
- Rebuild safety difference from target: target always configures MBC; this rebuild also tries MBC first, but if MBC is unavailable while Noise Gate is off it falls back to a no-MBC effect so EQ/limiter do not regress. Enabling Noise Gate from that fallback recreates the effect with MBC and reports `FAILED` if MBC still cannot be applied.

## Profiles

- Persistent named profiles stored via `PreferenceManager` (`eq_profiles_31`, simple JSON array with name, 31 gains, full limiter settings, and full Noise Gate settings). Old stored profiles without newer limiter/Noise Gate fields are read with safe defaults; missing Noise Gate fields mean Noise Gate off with target defaults.
- In the expanded Profiles section, profiles are chosen from one dropdown field instead of a vertical card list; the Material3 menu scrolls itself when there are many profiles and marks the active profile with `●` and Flat with `Built-in`. Choosing an item only selects it and closes the menu; it does not load the profile. A compact row under the dropdown has Load and, for non-Flat profiles, Update/Delete acting on the selected profile. Selection falls back to the active profile (case-insensitive), then the first profile, when there is no valid selection, after deletion/import changes, or when the list is empty. Save Profile, Update Active, Export JSON, Import JSON, profile messages, and the active-profile `(modified)` label are unchanged.
- The expanded Profiles section has **Export JSON** and **Import JSON** buttons using Storage Access Framework (`CreateDocument("application/json")` suggested name `ai-equalizer-profiles.json`, and `OpenDocument` accepting `application/json`, `text/plain`, `text/*`). File read/write runs through `ContentResolver` on `Dispatchers.IO`; active gains are not changed by import.
- Import fully validates JSON before applying anything: required app marker `AI Equalizer`, `formatVersion: 1`, non-empty `profiles` array, non-empty profile names, exactly 31 finite numeric gains per profile (clamped to `-48..48 dB`), and optional limiter fields with safe defaults (`limiterEnabled=false`, `limiterThreshold=-3`, `limiterAttackTime=10`, `limiterReleaseTime=200`, `limiterRatio=10`, `limiterPostGain=0`, `limiterAutoGain=true`). Noise Gate fields are likewise optional with target defaults (`noiseGateEnabled=false`, threshold `-60`, cutoff `20`, attack `10`, release `100`, hold `200`, ratio `20`, knee `-96`, expander threshold `-90`, expander ratio `0.5`, pre/post gain `0`); old JSON without them remains valid, wrong-typed or non-finite Noise Gate fields reject the whole import before anything is applied, and out-of-range numbers are clamped. Invalid files leave existing profiles untouched and show an error in `profileMessage`. Imported names that match existing user profiles overwrite them; built-in `Flat` entries in the file are skipped and reported, and `Flat` itself stays built-in.
- Built-in **Flat** profile (all 31 gains 0 dB, limiter off/defaults, Noise Gate off/target defaults) is always present and cannot be deleted or overwritten.
- Save current settings as a named profile; duplicate non-Flat names (case-insensitive) are clearly overwritten and reported. Update Active or per-profile Update overwrites that profile with current settings. Delete removes non-Flat profiles.
- Loading a profile immediately updates faders, EQ graph, limiter controls, Noise Gate controls, and DSP. Active profile name is shown; manual slider/limiter/Noise Gate changes after load mark it `(modified)` without altering the stored profile until explicitly saved/updated.
- Corrupt/unreadable profile JSON falls back cleanly to built-in Flat without crashing.

### Profile JSON format (manual editing)

```json
{
  "app": "AI Equalizer",
  "formatVersion": 1,
  "exportedAt": "2026-12-18T12:00:00Z",
  "profiles": [
    {
      "name": "Flat",
      "gains": [0, 0, "... 31 numbers total ..."],
      "limiterEnabled": false,
      "limiterThreshold": -3.0,
      "limiterAttackTime": 10.0,
      "limiterReleaseTime": 200.0,
      "limiterRatio": 10.0,
      "limiterPostGain": 0.0,
      "limiterAutoGain": true,
      "noiseGateEnabled": false,
      "noiseGateThreshold": -60.0,
      "noiseGateCutoffFrequency": 20.0,
      "noiseGateAttackTime": 10.0,
      "noiseGateReleaseTime": 100.0,
      "noiseGateHoldTime": 200.0,
      "noiseGateRatio": 20.0,
      "noiseGateKneeWidth": -96.0,
      "noiseGateExpanderThreshold": -90.0,
      "noiseGateExpanderRatio": 0.5,
      "noiseGatePreGain": 0.0,
      "noiseGatePostGain": 0.0
    }
  ]
}
```

- `app`: must be `AI Equalizer` (case-insensitive).
- `formatVersion`: must be `1`.
- `exportedAt`: ISO timestamp written on export; not required to be exact for import.
- `profiles`: array of profile objects. `name` must be a non-empty string. `gains` must contain exactly 31 finite numbers matching the 31 band order; values are clamped to `-48..48`. `limiterEnabled` optional boolean (default `false`); `limiterThreshold` (-30..0, default -3); `limiterAttackTime` (0.1..100 ms, default 10); `limiterReleaseTime` (10..1000 ms, default 200); `limiterRatio` (1..20, default 10); `limiterPostGain` (-12..+12 dB, default 0); `limiterAutoGain` optional boolean (default `true`). All limiter fields are optional for backward compatibility with older JSON files. Noise Gate fields are also optional in `formatVersion: 1`: `noiseGateEnabled` boolean default `false`; `noiseGateThreshold` (-90..0 dB, default -60); `noiseGateCutoffFrequency` (20..20000 Hz, default 20); `noiseGateAttackTime` (0..1000 ms, default 10); `noiseGateReleaseTime` (0..5000 ms, default 100); `noiseGateHoldTime` (0..10000 ms, default 200); `noiseGateRatio` (1..200, default 20); `noiseGateKneeWidth` (-96..0 dB, default -96); `noiseGateExpanderThreshold` (-120..-20 dB, default -90); `noiseGateExpanderRatio` (0.1..1, default 0.5); `noiseGatePreGain`/`noiseGatePostGain` (-12..+12 dB, default 0).
- Built-in `Flat` is exported like any other profile, but is skipped/not overwritten on import.

## Live spectrum

- Uses Android `Visualizer` API attached to the same session id as the active DynamicsProcessing effect (`currentSession`, default 0 global mix; updates when player session opens/closes).
- Toggle is off by default. `RECORD_AUDIO` is requested only when the user turns the spectrum toggle on; if denied or if `Visualizer` is unavailable, a clear status is shown (`Permission denied` / `Unavailable: ...`) and the equalizer keeps working without crashing.
- Exactly 31 bars, one per EQ frequency band. Spectrum and faders use the same column width (56dp), same gap (4dp), and the same Compose `ScrollState`, so each spectrum bar stays directly above its fader/label while horizontally scrolling. Each bar column has its frequency label.
- Bars are slimmer rounded bars (18dp wide inside the unchanged 56dp columns), with a proportional corner radius, subtle background grid lines, vertical level gradient (teal/green low, yellow mid, orange/red high), and thin peak markers. Canvas height is 128dp. Visual response uses aggressive rise (`RISE_FACTOR 0.88`) and faster proportional fall (`FALL_FACTOR 0.55`) plus faster proportional peak fall (`PEAK_FALL_FACTOR 0.35`, min step `0.02`) to stay responsive without excessive jitter.
- Visualizer `samplingRate` is treated as milliHertz: `binHz = (samplingRate / 1000f) / fft.size`. FFT bin 0 (DC) and the second byte (Nyquist) are not treated as an audio real/imag pair: audio bins start at bin 1 (`startBin`/`nearestBin` >= 1). Each band uses a geometric frequency range between neighboring band centers (sqrt of adjacent frequencies) with inclusive-center bin bounds `ceil(lowHz/binHz)` .. `floor(highHz/binHz)`, clamped to `1..bins-1`, and nearest-bin fallback when the range is empty. Ranges of <= 3 bins use the largest magnitude; wider ranges (including high bands) use the average of the top 3 magnitudes to avoid upward bias from reading hundreds of bins.
- Main-thread backlog is prevented by coalescing spectrum frames: the analyzer stores only the latest pending bands in an `AtomicReference`, schedules at most one main-thread dispatch with an `AtomicBoolean`, and uses a generation counter/release guard so stale callbacks cannot revive or deliver data after release.
- **Post-EQ compensation estimate**: the raw 31 Visualizer band values are stored separately as raw dB in the ViewModel (`rawSpectrumDb`). Each displayed band is computed in dB as `displayDb = rawDb + faderGainDb` only when master DSP is enabled (when master is off, raw flat level with no gain compensation is shown). If limiter is enabled while master is on, `displayDb` is capped at `limiterThreshold + effectivePostGain` where effective post-gain is the auto-gain result when Auto-gain is on, otherwise the manual post-gain (the output ceiling after threshold limiting plus post-gain). The result is mapped/clamped to `0..1` over a `-60 dB .. +48 dB` display range so large boosts do not automatically peg every bar and `-48 dB` strongly dampens that band. Changing a fader, master, limiter, or Noise Gate recomputes the display immediately from the last raw frame even before a new FFT frame arrives. Noise Gate attenuation itself is not modeled in the spectrum estimate; the estimate remains raw dB + fader gain with the limiter ceiling when limiter is on.
- Honest limitation: Android `Visualizer` on session 0 does not guarantee a post-EQ tap on every device/firmware. The dB gain compensation above makes the displayed spectrum an **estimate of the post-tuning output synchronized with the faders**, not a guaranteed hardware post-DSP measurement.
- `Visualizer` is released when the feature is turned off, when the activity stops, and when the ViewModel is cleared.

## Other files

`RecapActivity.kt`, `RecapNotificationListener.kt`, `ThemeMode.kt`, and larger legacy model/preference classes remain for compatibility with older files, but the main UI does not reference tabs, Effects, Profiles(old), Settings, Recap, theme selectors, presets(old), or backup paths. Ads, billing, analytics, and PairIP remain excluded.

## Build

- `app/build.gradle.kts` follows the DeemXray version scheme: `generatedVersionCode = (System.currentTimeMillis() / 1_000L).toInt()` is the epoch-seconds build ID with `require(generatedVersionCode in 1..2_100_000_000)` and message `versionCode epoch di luar rentang Android yang didukung`; `generatedVersionName = LocalDate.now(ZoneId.of("Asia/Jakarta")).format(DateTimeFormatter.ofPattern("dd.MM.yy"))`. Fixed `versionCode = 62` / `versionName = "1.62"` are removed.
- GitHub Actions workflow `.github/workflows/build.yml` builds the release APK with JDK 17 and the Gradle 9.3.1 wrapper, aligned with DeemXray. No keystore env is configured, so the APK is unsigned.
