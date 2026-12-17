# AI Equalizer 1.62 — Android rebuild (Gradle, Kotlin + Jetpack Compose)

This folder is a clean-room Android rebuild of `AI Equalizer_1.62.apk`
(package `com.arshilgenius.aiequilizer`), written from evidence gathered by static
analysis of the APK. Nothing in this project was compiled or run locally; the APK
is expected to be built by the GitHub Actions workflow in `.github/workflows/build.yml`.

## How the original APK maps to this project

| Original evidence | Rebuild |
|---|---|
| package `com.arshilgenius.aiequilizer`, versionName `1.62`, versionCode `62`, minSdk 29, targetSdk 36 | `app/build.gradle.kts` uses the same values |
| Label "AI Equalizer" (`app_name`) | `res/values/strings.xml` |
| `MainActivity` (exported, MAIN/LAUNCHER, ComponentActivity + Compose) | `MainActivity.kt` |
| `RecapActivity` (exported=false, Compose ComponentActivity) | `RecapActivity.kt` |
| `AudioProcessingService` (service, exported=false; ACTION_STOP, EXTRA_CONNECTED_APP_LABEL, createNotification, createNotificationChannel, report, onBind=null) | `AudioProcessingService.kt` |
| `RecapNotificationListener` (exported=true, BIND_NOTIFICATION_LISTENER_SERVICE) | `RecapNotificationListener.kt` |
| `AudioSessionReceiver` (BroadcastReceiver, onReceive) | `AudioSessionReceiver.kt` |
| `AIEqualizerApp` (Application; original extended `rolling.hunters.farryvht2` with 1 Activity field) | `AIEqualizerApp.kt` |
| `AudioProcessingManager` (DynamicsProcessing, EnvironmentalReverb, HapticGenerator, Virtualizer, AudioPlaybackCallback, eqBands, effectMutex) | `AudioProcessingManager.kt` |
| Data classes: EqualizerData, EqualizerPreset, EqualizerProfile (44 data fields), ParametricBand, BassBoostData, AudioBalanceData, CompressorData, HapticBassData, LimiterData, LoudnessData, NoiseGateData, ReverbData, VirtualizerData, AppSettingsData (22 fields), BackupData (14 fields), AppAggregate, SongAggregate, RecapEvent (8 fields), RecapPeriod, ServiceStateManager, HeadphoneEQSetting | `Models.kt` |
| `ThemeMode` enum (21 constants, each with `value:int`) | `ThemeMode.kt` |
| `PreferenceManager$EqualizerProfileNormalizingFactory`, `PreferenceManager$RecapEventNormalizingFactory` | `PreferenceManager.kt` |
| Obfuscated ViewModel `q0` (142 fields, Compose state holders) | `MainViewModel.kt` |
| Jetpack Compose Material3 UI | `MainActivity.kt`, `RecapActivity.kt` composables |
| Manifest component `androidx.core.content.FileProvider`, authority `com.arshilgenius.aiequilizer.fileprovider` | Manifest + `res/xml/file_paths.xml` |
| App permissions: POST_NOTIFICATIONS, FOREGROUND_SERVICE, FOREGROUND_SERVICE_SPECIAL_USE, MODIFY_AUDIO_SETTINGS, VIBRATE, REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, WAKE_LOCK | `AndroidManifest.xml` |
| String resource table (default locale, observed app strings) | `res/values/strings.xml` (curated subset; additional observed labels are used directly in screens) |

## Values recovered from the APK

- **`getFrequencyBands(int)`** (AudioProcessingManager bytecode, 891 code units):
  - <= 0 / 5: 60, 230, 910, 3000, 14000
  - 7: 63, 160, 400, 1000, 2000, 6000, 16000
  - 10: 31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000
  - 15: 25, 40, 63, 100, 160, 250, 400, 630, 1000, 1600, 2500, 4000, 6300, 10000, 16000
  - 18: 20, 25, 31.5, 40, 50, 63, 80, 100, 125, 160, 250, 400, 630, 1000, 2000, 4000, 8000, 16000
  - 21: 20, 25, 31.5, 40, 50, 63, 80, 100, 125, 160, 200, 250, 315, 400, 630, 1000, 1600, 2500, 4000, 8000, 16000
  - 24: 20, 25, 31.5, 40, 50, 63, 80, 100, 125, 160, 200, 250, 315, 400, 500, 630, 800, 1000, 1250, 1600, 2500, 4000, 8000, 16000
  - 27: 20, 25, 31.5, 40, 50, 63, 80, 100, 125, 160, 200, 250, 315, 400, 500, 630, 800, 1000, 1250, 1600, 2000, 2500, 3150, 4000, 8000, 12500, 16000
  - 30: 20, 25, 31.5, 40, 50, 63, 80, 100, 125, 160, 200, 250, 315, 400, 500, 630, 800, 1000, 1250, 1600, 2000, 2500, 3150, 4000, 5000, 6300, 8000, 10000, 16000, 20000
  - 31: 20, 25, 31.5, 40, 50, 63, 80, 100, 125, 160, 200, 250, 315, 400, 500, 630, 800, 1000, 1250, 1600, 2000, 2500, 3150, 4000, 5000, 6300, 8000, 10000, 12500, 16000, 20000
  - 12 (and any other count): logarithmic 30 Hz .. 16000 Hz, `30 * (16000/30)^(i/(n-1))`
- **`ThemeMode` enum values**: FOLLOW_SYSTEM=0, LIGHT=1, DARK=2, MATTE_BLACK=3, MIDNIGHT_BLUE=4, DEEP_PURPLE=5, OLED_BLACK=6, FOREST_GREEN=7, DEEP_RED=8, BURNT_ORANGE=9, ROYAL_PURPLE=10, DEEP_TEAL=11, BRUTAL_GRAY=12, CHERRY_RED=13, TROPICAL_BLUE=14, EMERALD_GREEN=15, DEEP_AMBER=16, NEON_PINK=17, CYBER_BLUE=18, CUSTOM=19, MINT_OLED=20.
- **Effect → DynamicsProcessing mapping** in `applyAllEffectParams` (629 instructions decoded):
  - Config: `Builder(0, 2, preEq=true, eqBands, mbc=true, mbcBands, postEq=false, 0, limiter=true)`; `mbcBands = 3` if compressor/Equal Loudness enabled else 1.
  - Pre-EQ: EQ gain range clamped 6..60 dB; parametric band frequencies (20..20000 Hz) padded from default frequency table; EQ disabled forces 0 dB; EqBand uses `(true, frequency, gain)`.
  - Bass Boost: finds first band >= bassBoostFrequency (or last band), adds half of bass boost gain (dB) to that band, then clamps to range. UI gain 0..100% is converted as 0..22 dB.
  - Balance: value -50..+50; positive attenuates left by `(value/50)*15 dB`, negative attenuates right by `(abs(value)/50)*15 dB`; per-channel EqBand via `setPreEqBandByChannelIndex`.
  - Loudness: `setInputGainbyChannel(0/1, loudnessValue)` when enabled, otherwise 0.
  - Limiter: `Limiter(true, enabled, 0, attack, release, ratio, threshold, postGain)`; auto post-gain = `clamp((1 - 1/ratio) * abs(threshold), 0, 12)`. Disabled fallback: `(true,false,0,10,100,10,-6,0)`.
  - Compressor / Equal Loudness: three fixed MbcBands: `(true,200,15,250,5,-20,5,-90,1,0,8)`, `(true,5000,10,200,3,-25,4,-90,1,0,4)`, `(true,20000,5,150,4,-30,3,-90,1,0,7)`.
  - Noise Gate: one MbcBand with `(enabled, cutoff, attack, release, ratio, threshold, knee, expanderThreshold/noiseGateThreshold, expanderRatio, preGain, postGain)` (AOSP constructor order). Disabled fallback band: `(false,20,10,100,2,-60,0,-90,0.5,0,0)`.
  - Virtualizer: strength is `clamp(percent * 10, 0, 1000)`; UI mode 1 → force 2, mode 2 → force 3, otherwise force 1; enabled follows toggle.
  - Reverb: EnvironmentalReverb with roomHFLevel=-2000, reverbDelay=20, reflectionsLevel=-1500, reflectionsDelay=10; preset tuples extracted from bytecode (roomLevel, decayTime, reverbLevel, density, diffusion, decayHFRatio):
    Small Room `(-2000,1000,-2000,800,700,800)`, Medium Room `(-300,1500,-300,1000,1000,1000)`, Large Room `(-400,2500,-400,600,800,500)`, Medium Hall `(-500,1800,-700,700,700,600)`, Large Hall `(-200,4500,-100,500,900,400)`, Plate `(-800,1200,-1000,800,600,700)`.
  - Haptic: `HapticGenerator.create(session)` and `setEnabled(enabled)` on SDK >= 31.
- **Data model fields**: names and types extracted from the dex for every data class (including 44 `EqualizerProfile` fields, 22 `AppSettingsData` fields, 14 `BackupData` fields, 12 `NoiseGateData` fields, 7 `LimiterData` fields, 8 `RecapEvent` fields, `ServiceStateManager.isAudioServiceRunning` singleton, `HeadphoneEQSetting(name, values)`).
- **Audio session/service constants**: `android.media.action.OPEN_AUDIO_EFFECT_CONTROL_SESSION`, `android.media.action.CLOSE_AUDIO_EFFECT_CONTROL_SESSION`, extras `android.media.extra.AUDIO_SESSION` (default -1) and `android.media.extra.PACKAGE_NAME`; service stop action `com.arshilgenius.aiequilizer.ACTION_STOP_FROM_NOTIFICATION`; connected label extra `extra_connected_app_label`; SharedPreferences name `app_preferences` (observed in q0) with keys `pref_theme`, `pref_bands`, `pref_equalizer_enabled`, `pref_equalizer_values`, `pref_single_band_adjustment`, `pref_current_preset_name`, `pref_current_profile_name`, `pref_custom_theme_bg`, `pref_custom_theme_seed`, `pref_enable_legacy_effects`, `pref_explanatory_text_enabled`, `pref_hide_band_selector`, `pref_hide_manual_eq`, `pref_hide_single_band_toggle`, `pref_keep_connected_to_global_mix`, `pref_keep_connected_to_music_player`, `pref_meters_visualization_enabled`, `pref_mbc_bands`, `pref_processing_time`, `pref_current_session_id`, `pref_music_player_session_id`, `eq_gain_range_db`, `language_preference`, and effect keys `bass_boost_*`, `audio_balance_*`, `compressor_enabled`, `haptic_generator_enabled`, `limiter_*`, `loudness_*`, `noise_gate_*`, `reverb_*`, `virtualizer_*`, `volume_value`, `volume_slider_enabled`, `show_*`, `saved_profiles`, `custom_preset`, `parametric_bands_json`.
- **Preset names** (from q0 constructor): Flat, Bass Boost, Deep Bass, Vocal Boost, Vocal Enhancer, Treble Boost, V-Shape, Loudness, Rock, Pop, Classical, Jazz, Hip Hop, Dance, EDM, Heavy Metal, Folk, Acoustic, R&B, Deep House, Dream, and Club (only for 7 and 10 bands).

## Reconstructed / not proven

- **Preset curves**: preset names and generator dispatch are evidenced; exact numeric curve functions were not fully decoded. `PresetLibrary` uses coherent normalized control-point curves for all evidenced names. These are functional reconstructions, not the original numbers.
- **Compose layouts**: exact original layout tree could not be recovered from obfuscated Compose bytecode. Equalizer/Effects/Profiles/Settings tabs, Recap tabs/periods, dialogs, and controls are reconstructed from evidenced strings, data classes, and features.
- **Theme colours**: enum values are exact; the ARGB palettes per theme in `ThemeMode.kt` are reconstructed and not extracted from the APK.
- **Reverb preset index mapping**: the seven tuple values are observed in bytecode; the exact preset-index assignment/None handling is approximated.
- **Default values for some effect parameters**: defaults are extracted where visible (e.g. limiter threshold -3, ratio 10, attack 10, release 200; noise gate threshold -60, cutoff 20; compressor static bands), but some (`holdTime`, knee/expander defaults, auto-gain default) could not be confirmed and are chosen functionally.
- **`RecapNotificationListener` / `RecapStore`**: original uses MediaSessionManager active-session callbacks and persisted recap data; this rebuild implements a working MediaSession-based listener and SharedPreferences-backed recap store, but exact original recording/dedup rules and storage format are not recovered.
- **`PreferenceManager`**: inner normalizer factory names are preserved; exact original serialization structure for profiles/parametric/custom presets is inferred from observed preference keys and Gson usage.
- **Backup/restore**: implemented as JSON via Android document picker with section filtering on backup; exact original filename/share mechanics are approximated.
- **Language list**: language setting is functional (System/English/Indonesian); full original locale list was not enumerated.

## Deliberately not rebuilt
- PairIP application wrapper (`com.pairip.application.Application` was the manifest's application class — a packing/protection wrapper, not app logic).
- Google Mobile Ads / AdMob components and permissions, Billing, Firebase Analytics/Crashlytics, WorkManager, Room, DataTransport, `libRollingHunters.so`.
- The `com.android.vending.BILLING`, `INTERNET`, AD_ID and ads-services permissions.
- Premium/paywall gating (premium strings exist in the original but billing logic was not reconstructed).

## Build
GitHub Actions: push the repo; `.github/workflows/build.yml` runs
`gradle :app:assembleDebug` with JDK 17 and Gradle 8.11.1 and uploads the APK.
No Gradle wrapper is committed (the workflow installs Gradle); add
`gradle wrapper` locally if you want `./gradlew` in the repo.
