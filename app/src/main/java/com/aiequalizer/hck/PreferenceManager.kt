package com.aiequalizer.hck

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.lang.reflect.Type

data class StoredEqProfile(
    var name: String = "",
    var values: MutableList<Float> = mutableListOf(),
    var limiterEnabled: Boolean = false,
    var limiterThreshold: Float = AudioProcessingManager.LIMITER_DEFAULT_THRESHOLD,
    var limiterAttackTime: Float = AudioProcessingManager.LIMITER_DEFAULT_ATTACK,
    var limiterReleaseTime: Float = AudioProcessingManager.LIMITER_DEFAULT_RELEASE,
    var limiterRatio: Float = AudioProcessingManager.LIMITER_DEFAULT_RATIO,
    var limiterPostGain: Float = AudioProcessingManager.LIMITER_DEFAULT_POST_GAIN,
    var limiterAutoGain: Boolean = true,
    var noiseGateEnabled: Boolean = false,
    var noiseGateThreshold: Float = AudioProcessingManager.NOISE_GATE_DEFAULT_THRESHOLD,
    var noiseGateCutoffFrequency: Float = AudioProcessingManager.NOISE_GATE_DEFAULT_CUTOFF,
    var noiseGateAttackTime: Float = AudioProcessingManager.NOISE_GATE_DEFAULT_ATTACK,
    var noiseGateReleaseTime: Float = AudioProcessingManager.NOISE_GATE_DEFAULT_RELEASE,
    var noiseGateHoldTime: Float = AudioProcessingManager.NOISE_GATE_DEFAULT_HOLD,
    var noiseGateRatio: Float = AudioProcessingManager.NOISE_GATE_DEFAULT_RATIO,
    var noiseGateKneeWidth: Float = AudioProcessingManager.NOISE_GATE_DEFAULT_KNEE,
    var noiseGateExpanderThreshold: Float =
        AudioProcessingManager.NOISE_GATE_DEFAULT_EXPANDER_THRESHOLD,
    var noiseGateExpanderRatio: Float = AudioProcessingManager.NOISE_GATE_DEFAULT_EXPANDER_RATIO,
    var noiseGatePreGain: Float = AudioProcessingManager.NOISE_GATE_DEFAULT_PRE_GAIN,
    var noiseGatePostGain: Float = AudioProcessingManager.NOISE_GATE_DEFAULT_POST_GAIN
)

data class SectionVisibility(
    var showProfiles: Boolean = true,
    var showGraph: Boolean = true,
    var showSpectrum: Boolean = true,
    var showLimiter: Boolean = true,
    var showNoiseGate: Boolean = true
)

class PreferenceManager private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val gson: Gson = GsonBuilder()
        .registerTypeAdapter(EqualizerProfile::class.java, EqualizerProfileNormalizingFactory())
        .registerTypeAdapter(RecapEvent::class.java, RecapEventNormalizingFactory())
        .create()

    fun getAppSettings(): AppSettingsData {
        val defaults = AppSettingsData()
        return AppSettingsData(
            currentPresetName = prefs.getString(KEY_CURRENT_PRESET_NAME, defaults.currentPresetName) ?: defaults.currentPresetName,
            currentProfileName = prefs.getString(KEY_CURRENT_PROFILE_NAME, defaults.currentProfileName) ?: defaults.currentProfileName,
            customThemeBg = prefs.getIntOrNull(KEY_CUSTOM_THEME_BG),
            customThemeSeed = prefs.getIntOrNull(KEY_CUSTOM_THEME_SEED),
            eqGainRangeDb = if (prefs.contains(KEY_EQ_GAIN_RANGE_DB)) prefs.getFloat(KEY_EQ_GAIN_RANGE_DB, 15f) else defaults.eqGainRangeDb,
            explanatoryTextEnabled = prefs.getBoolean(KEY_EXPLANATORY_TEXT_ENABLED, defaults.explanatoryTextEnabled ?: true),
            hideBandSelector = prefs.getBoolean(KEY_HIDE_BAND_SELECTOR, defaults.hideBandSelector ?: false),
            hideManualEq = prefs.getBoolean(KEY_HIDE_MANUAL_EQ, defaults.hideManualEq ?: false),
            hideSingleBandToggle = prefs.getBoolean(KEY_HIDE_SINGLE_BAND_TOGGLE, defaults.hideSingleBandToggle ?: false),
            keepConnectedToGlobalMix = prefs.getBoolean(KEY_KEEP_CONNECTED_GLOBAL_MIX, defaults.keepConnectedToGlobalMix),
            keepConnectedToMusicPlayer = prefs.getBoolean(KEY_KEEP_CONNECTED_MUSIC_PLAYER, defaults.keepConnectedToMusicPlayer),
            language = prefs.getString(KEY_LANGUAGE, defaults.language) ?: defaults.language,
            legacyEffects = prefs.getBoolean(KEY_LEGACY_EFFECTS, defaults.legacyEffects),
            metersVisualizationEnabled = prefs.getBoolean(KEY_METERS_VISUALIZATION, defaults.metersVisualizationEnabled ?: false),
            numberOfMBCBands = prefs.getInt(KEY_NUMBER_OF_MBC_BANDS, defaults.numberOfMBCBands ?: 1),
            processingTime = prefs.getInt(KEY_PROCESSING_TIME, defaults.processingTime),
            showBackgroundPill = prefs.getBoolean(KEY_SHOW_BACKGROUND_PILL, defaults.showBackgroundPill ?: true),
            showEffectInfoLinks = prefs.getBoolean(KEY_SHOW_EFFECT_INFO_LINKS, defaults.showEffectInfoLinks ?: true),
            showPlayerPill = prefs.getBoolean(KEY_SHOW_PLAYER_PILL, defaults.showPlayerPill ?: true),
            theme = prefs.getInt(KEY_THEME, defaults.theme),
            volumeSliderEnabled = prefs.getBoolean(KEY_VOLUME_SLIDER_ENABLED, defaults.volumeSliderEnabled ?: false),
            volumeValue = prefs.getFloat(KEY_VOLUME_VALUE, defaults.volumeValue)
        )
    }

    fun saveAppSettings(settings: AppSettingsData) {
        prefs.edit {
            putString(KEY_CURRENT_PRESET_NAME, settings.currentPresetName)
            putString(KEY_CURRENT_PROFILE_NAME, settings.currentProfileName)
            settings.customThemeBg?.let { putInt(KEY_CUSTOM_THEME_BG, it) } ?: remove(KEY_CUSTOM_THEME_BG)
            settings.customThemeSeed?.let { putInt(KEY_CUSTOM_THEME_SEED, it) } ?: remove(KEY_CUSTOM_THEME_SEED)
            settings.eqGainRangeDb?.let { putFloat(KEY_EQ_GAIN_RANGE_DB, it) }
            putBoolean(KEY_EXPLANATORY_TEXT_ENABLED, settings.explanatoryTextEnabled ?: true)
            putBoolean(KEY_HIDE_BAND_SELECTOR, settings.hideBandSelector ?: false)
            putBoolean(KEY_HIDE_MANUAL_EQ, settings.hideManualEq ?: false)
            putBoolean(KEY_HIDE_SINGLE_BAND_TOGGLE, settings.hideSingleBandToggle ?: false)
            putBoolean(KEY_KEEP_CONNECTED_GLOBAL_MIX, settings.keepConnectedToGlobalMix)
            putBoolean(KEY_KEEP_CONNECTED_MUSIC_PLAYER, settings.keepConnectedToMusicPlayer)
            putString(KEY_LANGUAGE, settings.language)
            putBoolean(KEY_LEGACY_EFFECTS, settings.legacyEffects)
            putBoolean(KEY_METERS_VISUALIZATION, settings.metersVisualizationEnabled ?: false)
            putInt(KEY_NUMBER_OF_MBC_BANDS, settings.numberOfMBCBands ?: 1)
            putInt(KEY_PROCESSING_TIME, settings.processingTime)
            putBoolean(KEY_SHOW_BACKGROUND_PILL, settings.showBackgroundPill ?: true)
            putBoolean(KEY_SHOW_EFFECT_INFO_LINKS, settings.showEffectInfoLinks ?: true)
            putBoolean(KEY_SHOW_PLAYER_PILL, settings.showPlayerPill ?: true)
            putInt(KEY_THEME, settings.theme)
            putBoolean(KEY_VOLUME_SLIDER_ENABLED, settings.volumeSliderEnabled ?: false)
            putFloat(KEY_VOLUME_VALUE, settings.volumeValue)
        }
    }

    fun getEqualizer(): EqualizerData {
        val bands = prefs.getInt(KEY_BANDS, 31)
        val values: MutableList<Float> = prefs.getString(KEY_EQUALIZER_VALUES, null)?.let { raw ->
            runCatching {
                gson.fromJson(raw, Array<Float>::class.java)?.toMutableList() ?: mutableListOf()
            }.getOrDefault(mutableListOf())
        } ?: mutableListOf()
        return EqualizerData(
            bands = bands,
            enabled = prefs.getBoolean(KEY_EQUALIZER_ENABLED, false),
            singleBandAdjustment = prefs.getBoolean(KEY_SINGLE_BAND_ADJUSTMENT, false),
            values = values
        )
    }

    fun saveEqualizer(data: EqualizerData) {
        prefs.edit {
            putInt(KEY_BANDS, data.bands)
            putBoolean(KEY_EQUALIZER_ENABLED, data.enabled)
            putBoolean(KEY_SINGLE_BAND_ADJUSTMENT, data.singleBandAdjustment)
            putString(KEY_EQUALIZER_VALUES, gson.toJson(data.values))
        }
    }

    fun getBassBoost(): BassBoostData = BassBoostData(
        enabled = prefs.getBoolean(KEY_BASS_BOOST_ENABLED, false),
        frequency = prefs.getInt(KEY_BASS_BOOST_FREQUENCY, 60),
        gain = prefs.getFloat(KEY_BASS_BOOST_GAIN, 0f)
    )

    fun saveBassBoost(data: BassBoostData) {
        prefs.edit {
            putBoolean(KEY_BASS_BOOST_ENABLED, data.enabled)
            putInt(KEY_BASS_BOOST_FREQUENCY, data.frequency)
            putFloat(KEY_BASS_BOOST_GAIN, data.gain)
        }
    }

    fun getBalance(): AudioBalanceData = AudioBalanceData(
        enabled = prefs.getBoolean(KEY_AUDIO_BALANCE_ENABLED, false),
        value = prefs.getFloat(KEY_AUDIO_BALANCE_VALUE, 0f)
    )

    fun saveBalance(data: AudioBalanceData) {
        prefs.edit {
            putBoolean(KEY_AUDIO_BALANCE_ENABLED, data.enabled)
            putFloat(KEY_AUDIO_BALANCE_VALUE, data.value)
        }
    }

    fun getCompressor(): CompressorData = CompressorData(
        enabled = prefs.getBoolean(KEY_COMPRESSOR_ENABLED, false)
    )

    fun saveCompressor(data: CompressorData) {
        prefs.edit { putBoolean(KEY_COMPRESSOR_ENABLED, data.enabled) }
    }

    fun getHaptic(): HapticBassData = HapticBassData(
        enabled = prefs.getBoolean(KEY_HAPTIC_ENABLED, false)
    )

    fun saveHaptic(data: HapticBassData) {
        prefs.edit { putBoolean(KEY_HAPTIC_ENABLED, data.enabled) }
    }

    fun getLimiter(): LimiterData = LimiterData(
        enabled = prefs.getBoolean(KEY_LIMITER_ENABLED, false),
        threshold = prefs.getFloat(KEY_LIMITER_THRESHOLD, -3f),
        ratio = prefs.getFloat(KEY_LIMITER_RATIO, 10f),
        attackTime = prefs.getFloat(KEY_LIMITER_ATTACK, 10f),
        releaseTime = prefs.getFloat(KEY_LIMITER_RELEASE, 200f),
        postGain = prefs.getFloat(KEY_LIMITER_POST_GAIN, 0f),
        autoGainEnabled = prefs.getBoolean(KEY_LIMITER_AUTO_GAIN, true)
    )

    fun saveLimiter(data: LimiterData) {
        prefs.edit {
            putBoolean(KEY_LIMITER_ENABLED, data.enabled)
            putFloat(KEY_LIMITER_THRESHOLD, data.threshold)
            putFloat(KEY_LIMITER_RATIO, data.ratio)
            putFloat(KEY_LIMITER_ATTACK, data.attackTime)
            putFloat(KEY_LIMITER_RELEASE, data.releaseTime)
            putFloat(KEY_LIMITER_POST_GAIN, data.postGain)
            putBoolean(KEY_LIMITER_AUTO_GAIN, data.autoGainEnabled)
        }
    }

    fun getLoudness(): LoudnessData = LoudnessData(
        enabled = prefs.getBoolean(KEY_LOUDNESS_ENABLED, false),
        value = prefs.getFloat(KEY_LOUDNESS_VALUE, 0f)
    )

    fun saveLoudness(data: LoudnessData) {
        prefs.edit {
            putBoolean(KEY_LOUDNESS_ENABLED, data.enabled)
            putFloat(KEY_LOUDNESS_VALUE, data.value)
        }
    }

    fun getNoiseGate(): NoiseGateData = NoiseGateData(
        enabled = prefs.getBoolean(KEY_GATE_ENABLED, false),
        threshold = sanitizeFloat(
            prefs.getFloat(KEY_GATE_THRESHOLD, AudioProcessingManager.NOISE_GATE_DEFAULT_THRESHOLD),
            AudioProcessingManager.NOISE_GATE_MIN_THRESHOLD,
            AudioProcessingManager.NOISE_GATE_MAX_THRESHOLD,
            AudioProcessingManager.NOISE_GATE_DEFAULT_THRESHOLD
        ),
        ratio = sanitizeFloat(
            prefs.getFloat(KEY_GATE_RATIO, AudioProcessingManager.NOISE_GATE_DEFAULT_RATIO),
            AudioProcessingManager.NOISE_GATE_MIN_RATIO,
            AudioProcessingManager.NOISE_GATE_MAX_RATIO,
            AudioProcessingManager.NOISE_GATE_DEFAULT_RATIO
        ),
        attackTime = sanitizeFloat(
            prefs.getFloat(KEY_GATE_ATTACK, AudioProcessingManager.NOISE_GATE_DEFAULT_ATTACK),
            AudioProcessingManager.NOISE_GATE_MIN_ATTACK,
            AudioProcessingManager.NOISE_GATE_MAX_ATTACK,
            AudioProcessingManager.NOISE_GATE_DEFAULT_ATTACK
        ),
        releaseTime = sanitizeFloat(
            prefs.getFloat(KEY_GATE_RELEASE, AudioProcessingManager.NOISE_GATE_DEFAULT_RELEASE),
            AudioProcessingManager.NOISE_GATE_MIN_RELEASE,
            AudioProcessingManager.NOISE_GATE_MAX_RELEASE,
            AudioProcessingManager.NOISE_GATE_DEFAULT_RELEASE
        ),
        holdTime = sanitizeFloat(
            prefs.getFloat(KEY_GATE_HOLD, AudioProcessingManager.NOISE_GATE_DEFAULT_HOLD),
            AudioProcessingManager.NOISE_GATE_MIN_HOLD,
            AudioProcessingManager.NOISE_GATE_MAX_HOLD,
            AudioProcessingManager.NOISE_GATE_DEFAULT_HOLD
        ),
        kneeWidth = sanitizeFloat(
            prefs.getFloat(KEY_GATE_KNEE, AudioProcessingManager.NOISE_GATE_DEFAULT_KNEE),
            AudioProcessingManager.NOISE_GATE_MIN_KNEE,
            AudioProcessingManager.NOISE_GATE_MAX_KNEE,
            AudioProcessingManager.NOISE_GATE_DEFAULT_KNEE
        ),
        preGain = sanitizeFloat(
            prefs.getFloat(KEY_GATE_PRE_GAIN, AudioProcessingManager.NOISE_GATE_DEFAULT_PRE_GAIN),
            AudioProcessingManager.NOISE_GATE_MIN_PRE_GAIN,
            AudioProcessingManager.NOISE_GATE_MAX_PRE_GAIN,
            AudioProcessingManager.NOISE_GATE_DEFAULT_PRE_GAIN
        ),
        postGain = sanitizeFloat(
            prefs.getFloat(KEY_GATE_POST_GAIN, AudioProcessingManager.NOISE_GATE_DEFAULT_POST_GAIN),
            AudioProcessingManager.NOISE_GATE_MIN_POST_GAIN,
            AudioProcessingManager.NOISE_GATE_MAX_POST_GAIN,
            AudioProcessingManager.NOISE_GATE_DEFAULT_POST_GAIN
        ),
        expanderThreshold = sanitizeFloat(
            prefs.getFloat(
                KEY_GATE_EXPANDER_THRESHOLD,
                AudioProcessingManager.NOISE_GATE_DEFAULT_EXPANDER_THRESHOLD
            ),
            AudioProcessingManager.NOISE_GATE_MIN_EXPANDER_THRESHOLD,
            AudioProcessingManager.NOISE_GATE_MAX_EXPANDER_THRESHOLD,
            AudioProcessingManager.NOISE_GATE_DEFAULT_EXPANDER_THRESHOLD
        ),
        expanderRatio = sanitizeFloat(
            prefs.getFloat(
                KEY_GATE_EXPANDER_RATIO,
                AudioProcessingManager.NOISE_GATE_DEFAULT_EXPANDER_RATIO
            ),
            AudioProcessingManager.NOISE_GATE_MIN_EXPANDER_RATIO,
            AudioProcessingManager.NOISE_GATE_MAX_EXPANDER_RATIO,
            AudioProcessingManager.NOISE_GATE_DEFAULT_EXPANDER_RATIO
        ),
        cutoffFrequency = sanitizeFloat(
            prefs.getFloat(KEY_GATE_CUTOFF, AudioProcessingManager.NOISE_GATE_DEFAULT_CUTOFF),
            AudioProcessingManager.NOISE_GATE_MIN_CUTOFF,
            AudioProcessingManager.NOISE_GATE_MAX_CUTOFF,
            AudioProcessingManager.NOISE_GATE_DEFAULT_CUTOFF
        )
    )

    fun saveNoiseGate(data: NoiseGateData) {
        prefs.edit {
            putBoolean(KEY_GATE_ENABLED, data.enabled)
            putFloat(
                KEY_GATE_THRESHOLD,
                sanitizeFloat(
                    data.threshold,
                    AudioProcessingManager.NOISE_GATE_MIN_THRESHOLD,
                    AudioProcessingManager.NOISE_GATE_MAX_THRESHOLD,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_THRESHOLD
                )
            )
            putFloat(
                KEY_GATE_RATIO,
                sanitizeFloat(
                    data.ratio,
                    AudioProcessingManager.NOISE_GATE_MIN_RATIO,
                    AudioProcessingManager.NOISE_GATE_MAX_RATIO,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_RATIO
                )
            )
            putFloat(
                KEY_GATE_ATTACK,
                sanitizeFloat(
                    data.attackTime,
                    AudioProcessingManager.NOISE_GATE_MIN_ATTACK,
                    AudioProcessingManager.NOISE_GATE_MAX_ATTACK,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_ATTACK
                )
            )
            putFloat(
                KEY_GATE_RELEASE,
                sanitizeFloat(
                    data.releaseTime,
                    AudioProcessingManager.NOISE_GATE_MIN_RELEASE,
                    AudioProcessingManager.NOISE_GATE_MAX_RELEASE,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_RELEASE
                )
            )
            putFloat(
                KEY_GATE_HOLD,
                sanitizeFloat(
                    data.holdTime,
                    AudioProcessingManager.NOISE_GATE_MIN_HOLD,
                    AudioProcessingManager.NOISE_GATE_MAX_HOLD,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_HOLD
                )
            )
            putFloat(
                KEY_GATE_KNEE,
                sanitizeFloat(
                    data.kneeWidth,
                    AudioProcessingManager.NOISE_GATE_MIN_KNEE,
                    AudioProcessingManager.NOISE_GATE_MAX_KNEE,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_KNEE
                )
            )
            putFloat(
                KEY_GATE_PRE_GAIN,
                sanitizeFloat(
                    data.preGain,
                    AudioProcessingManager.NOISE_GATE_MIN_PRE_GAIN,
                    AudioProcessingManager.NOISE_GATE_MAX_PRE_GAIN,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_PRE_GAIN
                )
            )
            putFloat(
                KEY_GATE_POST_GAIN,
                sanitizeFloat(
                    data.postGain,
                    AudioProcessingManager.NOISE_GATE_MIN_POST_GAIN,
                    AudioProcessingManager.NOISE_GATE_MAX_POST_GAIN,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_POST_GAIN
                )
            )
            putFloat(
                KEY_GATE_EXPANDER_THRESHOLD,
                sanitizeFloat(
                    data.expanderThreshold,
                    AudioProcessingManager.NOISE_GATE_MIN_EXPANDER_THRESHOLD,
                    AudioProcessingManager.NOISE_GATE_MAX_EXPANDER_THRESHOLD,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_EXPANDER_THRESHOLD
                )
            )
            putFloat(
                KEY_GATE_EXPANDER_RATIO,
                sanitizeFloat(
                    data.expanderRatio,
                    AudioProcessingManager.NOISE_GATE_MIN_EXPANDER_RATIO,
                    AudioProcessingManager.NOISE_GATE_MAX_EXPANDER_RATIO,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_EXPANDER_RATIO
                )
            )
            putFloat(
                KEY_GATE_CUTOFF,
                sanitizeFloat(
                    data.cutoffFrequency,
                    AudioProcessingManager.NOISE_GATE_MIN_CUTOFF,
                    AudioProcessingManager.NOISE_GATE_MAX_CUTOFF,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_CUTOFF
                )
            )
        }
    }

    fun getReverb(): ReverbData = ReverbData(
        enabled = prefs.getBoolean(KEY_REVERB_ENABLED, false),
        preset = prefs.getInt(KEY_REVERB_PRESET, 0)
    )

    fun saveReverb(data: ReverbData) {
        prefs.edit {
            putBoolean(KEY_REVERB_ENABLED, data.enabled)
            putInt(KEY_REVERB_PRESET, data.preset)
        }
    }

    fun getVirtualizer(): VirtualizerData = VirtualizerData(
        enabled = prefs.getBoolean(KEY_VIRTUALIZER_ENABLED, false),
        mode = prefs.getInt(KEY_VIRTUALIZER_MODE, 0),
        strength = prefs.getFloat(KEY_VIRTUALIZER_STRENGTH, 0f)
    )

    fun saveVirtualizer(data: VirtualizerData) {
        prefs.edit {
            putBoolean(KEY_VIRTUALIZER_ENABLED, data.enabled)
            putInt(KEY_VIRTUALIZER_MODE, data.mode)
            putFloat(KEY_VIRTUALIZER_STRENGTH, data.strength)
        }
    }

    fun getParametricBands(): MutableList<ParametricBand> {
        val raw = prefs.getString(KEY_PARAMETRIC_BANDS, null) ?: return mutableListOf()
        return runCatching {
            val arr = gson.fromJson(raw, Array<ParametricBand>::class.java)
            arr?.toMutableList() ?: mutableListOf()
        }.getOrDefault(mutableListOf())
    }

    fun saveParametricBands(bands: List<ParametricBand>) {
        prefs.edit { putString(KEY_PARAMETRIC_BANDS, gson.toJson(bands)) }
    }

    fun getCustomPresets(): MutableList<EqualizerPreset> {
        val raw = prefs.getString(KEY_CUSTOM_PRESET, null) ?: return mutableListOf()
        return runCatching {
            val arr = gson.fromJson(raw, Array<EqualizerPreset>::class.java)
            arr?.toMutableList() ?: mutableListOf()
        }.getOrDefault(mutableListOf())
    }

    fun saveCustomPresets(presets: List<EqualizerPreset>) {
        prefs.edit { putString(KEY_CUSTOM_PRESET, gson.toJson(presets)) }
    }

    fun getProfiles(): MutableList<EqualizerProfile> {
        val raw = prefs.getString(KEY_SAVED_PROFILES, null) ?: return mutableListOf()
        return runCatching {
            val arr = gson.fromJson(raw, Array<EqualizerProfile>::class.java)
            arr?.toMutableList() ?: mutableListOf()
        }.getOrDefault(mutableListOf())
    }

    fun saveProfiles(profiles: List<EqualizerProfile>) {
        prefs.edit { putString(KEY_SAVED_PROFILES, gson.toJson(profiles)) }
    }

    fun saveProfile(profile: EqualizerProfile) {
        val profiles = getProfiles()
        val index = profiles.indexOfFirst { it.id == profile.id }
        if (index >= 0) profiles[index] = profile else profiles.add(profile)
        saveProfiles(profiles)
    }

    fun deleteProfile(id: String) {
        val profiles = getProfiles()
        profiles.removeAll { it.id == id }
        saveProfiles(profiles)
    }

    fun loadBackup(backup: BackupData) {
        backup.appSettings?.let { saveAppSettings(it) }
        backup.equalizer?.let { saveEqualizer(it) }
        backup.bassBoost?.let { saveBassBoost(it) }
        backup.audioBalance?.let { saveBalance(it) }
        backup.compressor?.let { saveCompressor(it) }
        backup.hapticBass?.let { saveHaptic(it) }
        backup.limiter?.let { saveLimiter(it) }
        backup.loudness?.let { saveLoudness(it) }
        backup.noiseGate?.let { saveNoiseGate(it) }
        backup.reverb?.let { saveReverb(it) }
        backup.virtualizer?.let { saveVirtualizer(it) }
        if (backup.savedProfiles.isNotEmpty()) saveProfiles(backup.savedProfiles)
        if (backup.parametricBands.isNotEmpty()) saveParametricBands(backup.parametricBands)
        if (backup.customPreset.isNotEmpty()) saveCustomPresets(backup.customPreset)
    }


    fun getEqProfiles(): MutableList<StoredEqProfile> {
        val raw = prefs.getString(KEY_EQ_PROFILES, null) ?: return mutableListOf()
        return runCatching {
            val root = JsonParser.parseString(raw)
            if (!root.isJsonArray) return@runCatching mutableListOf<StoredEqProfile>()
            val result = mutableListOf<StoredEqProfile>()
            root.asJsonArray.forEach { element ->
                if (element.isJsonObject) {
                    val obj = element.asJsonObject
                    val name = obj.get("name")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
                    if (name.isNotEmpty() && !name.equals("Flat", true)) {
                        val values = MutableList(AudioProcessingManager.BAND_COUNT) { 0f }
                        obj.get("values")?.takeIf { it.isJsonArray }?.asJsonArray?.forEachIndexed { index, value ->
                            if (index < AudioProcessingManager.BAND_COUNT && value.isJsonPrimitive) {
                                val gain = runCatching { value.asFloat }.getOrNull() ?: 0f
                                values[index] = if (gain.isFinite()) gain.coerceIn(AudioProcessingManager.MIN_GAIN, AudioProcessingManager.MAX_GAIN) else 0f
                            }
                        }
                        val limiterOn = obj.get("limiterEnabled")?.takeIf { it.isJsonPrimitive }?.let { el ->
                            runCatching { el.asBoolean }.getOrDefault(false)
                        } ?: false
                        val threshold = obj.get("limiterThreshold")?.takeIf { it.isJsonPrimitive }?.let { el ->
                            runCatching { el.asFloat }.getOrNull()
                        }?.takeIf { it.isFinite() }
                            ?.coerceIn(AudioProcessingManager.LIMITER_MIN_THRESHOLD, AudioProcessingManager.LIMITER_MAX_THRESHOLD)
                            ?: AudioProcessingManager.LIMITER_DEFAULT_THRESHOLD
                        val attack = obj.get("limiterAttackTime")?.takeIf { it.isJsonPrimitive }?.let { el ->
                            runCatching { el.asFloat }.getOrNull()
                        }?.takeIf { it.isFinite() }
                            ?.coerceIn(AudioProcessingManager.LIMITER_MIN_ATTACK, AudioProcessingManager.LIMITER_MAX_ATTACK)
                            ?: AudioProcessingManager.LIMITER_DEFAULT_ATTACK
                        val release = obj.get("limiterReleaseTime")?.takeIf { it.isJsonPrimitive }?.let { el ->
                            runCatching { el.asFloat }.getOrNull()
                        }?.takeIf { it.isFinite() }
                            ?.coerceIn(AudioProcessingManager.LIMITER_MIN_RELEASE, AudioProcessingManager.LIMITER_MAX_RELEASE)
                            ?: AudioProcessingManager.LIMITER_DEFAULT_RELEASE
                        val ratio = obj.get("limiterRatio")?.takeIf { it.isJsonPrimitive }?.let { el ->
                            runCatching { el.asFloat }.getOrNull()
                        }?.takeIf { it.isFinite() }
                            ?.coerceIn(AudioProcessingManager.LIMITER_MIN_RATIO, AudioProcessingManager.LIMITER_MAX_RATIO)
                            ?: AudioProcessingManager.LIMITER_DEFAULT_RATIO
                        val postGain = obj.get("limiterPostGain")?.takeIf { it.isJsonPrimitive }?.let { el ->
                            runCatching { el.asFloat }.getOrNull()
                        }?.takeIf { it.isFinite() }
                            ?.coerceIn(AudioProcessingManager.LIMITER_MIN_POST_GAIN, AudioProcessingManager.LIMITER_MAX_POST_GAIN)
                            ?: AudioProcessingManager.LIMITER_DEFAULT_POST_GAIN
                        val autoGain = obj.get("limiterAutoGain")?.takeIf { it.isJsonPrimitive }?.let { el ->
                            runCatching { el.asBoolean }.getOrNull()
                        } ?: true
                        val noiseGateEnabled = obj.optionalBoolean("noiseGateEnabled", false)
                        val noiseGateThreshold = obj.optionalFloat(
                            "noiseGateThreshold",
                            AudioProcessingManager.NOISE_GATE_DEFAULT_THRESHOLD,
                            AudioProcessingManager.NOISE_GATE_MIN_THRESHOLD,
                            AudioProcessingManager.NOISE_GATE_MAX_THRESHOLD
                        )
                        val noiseGateCutoff = obj.optionalFloat(
                            "noiseGateCutoffFrequency",
                            AudioProcessingManager.NOISE_GATE_DEFAULT_CUTOFF,
                            AudioProcessingManager.NOISE_GATE_MIN_CUTOFF,
                            AudioProcessingManager.NOISE_GATE_MAX_CUTOFF
                        )
                        val noiseGateAttack = obj.optionalFloat(
                            "noiseGateAttackTime",
                            AudioProcessingManager.NOISE_GATE_DEFAULT_ATTACK,
                            AudioProcessingManager.NOISE_GATE_MIN_ATTACK,
                            AudioProcessingManager.NOISE_GATE_MAX_ATTACK
                        )
                        val noiseGateRelease = obj.optionalFloat(
                            "noiseGateReleaseTime",
                            AudioProcessingManager.NOISE_GATE_DEFAULT_RELEASE,
                            AudioProcessingManager.NOISE_GATE_MIN_RELEASE,
                            AudioProcessingManager.NOISE_GATE_MAX_RELEASE
                        )
                        val noiseGateHold = obj.optionalFloat(
                            "noiseGateHoldTime",
                            AudioProcessingManager.NOISE_GATE_DEFAULT_HOLD,
                            AudioProcessingManager.NOISE_GATE_MIN_HOLD,
                            AudioProcessingManager.NOISE_GATE_MAX_HOLD
                        )
                        val noiseGateRatio = obj.optionalFloat(
                            "noiseGateRatio",
                            AudioProcessingManager.NOISE_GATE_DEFAULT_RATIO,
                            AudioProcessingManager.NOISE_GATE_MIN_RATIO,
                            AudioProcessingManager.NOISE_GATE_MAX_RATIO
                        )
                        val noiseGateKnee = obj.optionalFloat(
                            "noiseGateKneeWidth",
                            AudioProcessingManager.NOISE_GATE_DEFAULT_KNEE,
                            AudioProcessingManager.NOISE_GATE_MIN_KNEE,
                            AudioProcessingManager.NOISE_GATE_MAX_KNEE
                        )
                        val noiseGateExpanderThreshold = obj.optionalFloat(
                            "noiseGateExpanderThreshold",
                            AudioProcessingManager.NOISE_GATE_DEFAULT_EXPANDER_THRESHOLD,
                            AudioProcessingManager.NOISE_GATE_MIN_EXPANDER_THRESHOLD,
                            AudioProcessingManager.NOISE_GATE_MAX_EXPANDER_THRESHOLD
                        )
                        val noiseGateExpanderRatio = obj.optionalFloat(
                            "noiseGateExpanderRatio",
                            AudioProcessingManager.NOISE_GATE_DEFAULT_EXPANDER_RATIO,
                            AudioProcessingManager.NOISE_GATE_MIN_EXPANDER_RATIO,
                            AudioProcessingManager.NOISE_GATE_MAX_EXPANDER_RATIO
                        )
                        val noiseGatePreGain = obj.optionalFloat(
                            "noiseGatePreGain",
                            AudioProcessingManager.NOISE_GATE_DEFAULT_PRE_GAIN,
                            AudioProcessingManager.NOISE_GATE_MIN_PRE_GAIN,
                            AudioProcessingManager.NOISE_GATE_MAX_PRE_GAIN
                        )
                        val noiseGatePostGain = obj.optionalFloat(
                            "noiseGatePostGain",
                            AudioProcessingManager.NOISE_GATE_DEFAULT_POST_GAIN,
                            AudioProcessingManager.NOISE_GATE_MIN_POST_GAIN,
                            AudioProcessingManager.NOISE_GATE_MAX_POST_GAIN
                        )
                        result.add(
                            StoredEqProfile(
                                name = name,
                                values = values,
                                limiterEnabled = limiterOn,
                                limiterThreshold = threshold,
                                limiterAttackTime = attack,
                                limiterReleaseTime = release,
                                limiterRatio = ratio,
                                limiterPostGain = postGain,
                                limiterAutoGain = autoGain,
                                noiseGateEnabled = noiseGateEnabled,
                                noiseGateThreshold = noiseGateThreshold,
                                noiseGateCutoffFrequency = noiseGateCutoff,
                                noiseGateAttackTime = noiseGateAttack,
                                noiseGateReleaseTime = noiseGateRelease,
                                noiseGateHoldTime = noiseGateHold,
                                noiseGateRatio = noiseGateRatio,
                                noiseGateKneeWidth = noiseGateKnee,
                                noiseGateExpanderThreshold = noiseGateExpanderThreshold,
                                noiseGateExpanderRatio = noiseGateExpanderRatio,
                                noiseGatePreGain = noiseGatePreGain,
                                noiseGatePostGain = noiseGatePostGain
                            )
                        )
                    }
                }
            }
            result
        }.getOrDefault(mutableListOf())
    }

    fun saveEqProfiles(profiles: List<StoredEqProfile>) {
        val clean = profiles.filter { it.name.isNotBlank() && !it.name.equals("Flat", true) }.map { profile ->
            val values = MutableList(AudioProcessingManager.BAND_COUNT) { index ->
                profile.values.getOrElse(index) { 0f }.coerceIn(AudioProcessingManager.MIN_GAIN, AudioProcessingManager.MAX_GAIN)
            }
            StoredEqProfile(
                name = profile.name.trim(),
                values = values,
                limiterEnabled = profile.limiterEnabled,
                limiterThreshold = profile.limiterThreshold.coerceIn(
                    AudioProcessingManager.LIMITER_MIN_THRESHOLD,
                    AudioProcessingManager.LIMITER_MAX_THRESHOLD
                ),
                limiterAttackTime = profile.limiterAttackTime.coerceIn(
                    AudioProcessingManager.LIMITER_MIN_ATTACK,
                    AudioProcessingManager.LIMITER_MAX_ATTACK
                ),
                limiterReleaseTime = profile.limiterReleaseTime.coerceIn(
                    AudioProcessingManager.LIMITER_MIN_RELEASE,
                    AudioProcessingManager.LIMITER_MAX_RELEASE
                ),
                limiterRatio = profile.limiterRatio.coerceIn(
                    AudioProcessingManager.LIMITER_MIN_RATIO,
                    AudioProcessingManager.LIMITER_MAX_RATIO
                ),
                limiterPostGain = profile.limiterPostGain.coerceIn(
                    AudioProcessingManager.LIMITER_MIN_POST_GAIN,
                    AudioProcessingManager.LIMITER_MAX_POST_GAIN
                ),
                limiterAutoGain = profile.limiterAutoGain,
                noiseGateEnabled = profile.noiseGateEnabled,
                noiseGateThreshold = sanitizeFloat(
                    profile.noiseGateThreshold,
                    AudioProcessingManager.NOISE_GATE_MIN_THRESHOLD,
                    AudioProcessingManager.NOISE_GATE_MAX_THRESHOLD,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_THRESHOLD
                ),
                noiseGateCutoffFrequency = sanitizeFloat(
                    profile.noiseGateCutoffFrequency,
                    AudioProcessingManager.NOISE_GATE_MIN_CUTOFF,
                    AudioProcessingManager.NOISE_GATE_MAX_CUTOFF,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_CUTOFF
                ),
                noiseGateAttackTime = sanitizeFloat(
                    profile.noiseGateAttackTime,
                    AudioProcessingManager.NOISE_GATE_MIN_ATTACK,
                    AudioProcessingManager.NOISE_GATE_MAX_ATTACK,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_ATTACK
                ),
                noiseGateReleaseTime = sanitizeFloat(
                    profile.noiseGateReleaseTime,
                    AudioProcessingManager.NOISE_GATE_MIN_RELEASE,
                    AudioProcessingManager.NOISE_GATE_MAX_RELEASE,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_RELEASE
                ),
                noiseGateHoldTime = sanitizeFloat(
                    profile.noiseGateHoldTime,
                    AudioProcessingManager.NOISE_GATE_MIN_HOLD,
                    AudioProcessingManager.NOISE_GATE_MAX_HOLD,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_HOLD
                ),
                noiseGateRatio = sanitizeFloat(
                    profile.noiseGateRatio,
                    AudioProcessingManager.NOISE_GATE_MIN_RATIO,
                    AudioProcessingManager.NOISE_GATE_MAX_RATIO,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_RATIO
                ),
                noiseGateKneeWidth = sanitizeFloat(
                    profile.noiseGateKneeWidth,
                    AudioProcessingManager.NOISE_GATE_MIN_KNEE,
                    AudioProcessingManager.NOISE_GATE_MAX_KNEE,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_KNEE
                ),
                noiseGateExpanderThreshold = sanitizeFloat(
                    profile.noiseGateExpanderThreshold,
                    AudioProcessingManager.NOISE_GATE_MIN_EXPANDER_THRESHOLD,
                    AudioProcessingManager.NOISE_GATE_MAX_EXPANDER_THRESHOLD,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_EXPANDER_THRESHOLD
                ),
                noiseGateExpanderRatio = sanitizeFloat(
                    profile.noiseGateExpanderRatio,
                    AudioProcessingManager.NOISE_GATE_MIN_EXPANDER_RATIO,
                    AudioProcessingManager.NOISE_GATE_MAX_EXPANDER_RATIO,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_EXPANDER_RATIO
                ),
                noiseGatePreGain = sanitizeFloat(
                    profile.noiseGatePreGain,
                    AudioProcessingManager.NOISE_GATE_MIN_PRE_GAIN,
                    AudioProcessingManager.NOISE_GATE_MAX_PRE_GAIN,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_PRE_GAIN
                ),
                noiseGatePostGain = sanitizeFloat(
                    profile.noiseGatePostGain,
                    AudioProcessingManager.NOISE_GATE_MIN_POST_GAIN,
                    AudioProcessingManager.NOISE_GATE_MAX_POST_GAIN,
                    AudioProcessingManager.NOISE_GATE_DEFAULT_POST_GAIN
                )
            )
        }
        prefs.edit { putString(KEY_EQ_PROFILES, gson.toJson(clean)) }
    }

    fun getSectionVisibility(): SectionVisibility = SectionVisibility(
        showProfiles = prefs.getBoolean(KEY_SHOW_PROFILES_SECTION, true),
        showGraph = prefs.getBoolean(KEY_SHOW_GRAPH_SECTION, true),
        showSpectrum = prefs.getBoolean(KEY_SHOW_SPECTRUM_SECTION, true),
        showLimiter = prefs.getBoolean(KEY_SHOW_LIMITER_SECTION, true),
        showNoiseGate = prefs.getBoolean(KEY_SHOW_NOISE_GATE_SECTION, true)
    )

    fun saveSectionVisibility(visibility: SectionVisibility) {
        prefs.edit {
            putBoolean(KEY_SHOW_PROFILES_SECTION, visibility.showProfiles)
            putBoolean(KEY_SHOW_GRAPH_SECTION, visibility.showGraph)
            putBoolean(KEY_SHOW_SPECTRUM_SECTION, visibility.showSpectrum)
            putBoolean(KEY_SHOW_LIMITER_SECTION, visibility.showLimiter)
            putBoolean(KEY_SHOW_NOISE_GATE_SECTION, visibility.showNoiseGate)
        }
    }

    fun getRecapEvents(): MutableList<RecapEvent> {
        val raw = prefs.getString(KEY_RECAP_EVENTS, null) ?: return mutableListOf()
        return runCatching {
            val arr = gson.fromJson(raw, Array<RecapEvent>::class.java)
            arr?.toMutableList() ?: mutableListOf()
        }.getOrDefault(mutableListOf())
    }

    fun saveRecapEvents(events: List<RecapEvent>) {
        prefs.edit { putString(KEY_RECAP_EVENTS, gson.toJson(events)) }
    }

    private fun sanitizeFloat(
        value: Float,
        min: Float,
        max: Float,
        defaultValue: Float
    ): Float = if (value.isFinite()) value.coerceIn(min, max) else defaultValue

    private fun JsonObject.optionalBoolean(key: String, defaultValue: Boolean): Boolean {
        val element = get(key) ?: return defaultValue
        if (element.isJsonNull || !element.isJsonPrimitive ||
            !element.asJsonPrimitive.isBoolean
        ) {
            return defaultValue
        }
        return runCatching { element.asBoolean }.getOrDefault(defaultValue)
    }

    private fun JsonObject.optionalFloat(
        key: String,
        defaultValue: Float,
        min: Float,
        max: Float
    ): Float {
        val element = get(key) ?: return defaultValue
        if (element.isJsonNull || !element.isJsonPrimitive ||
            !element.asJsonPrimitive.isNumber
        ) {
            return defaultValue
        }
        val value = runCatching { element.asDouble }.getOrNull() ?: return defaultValue
        if (value.isNaN()) return defaultValue
        return value.coerceIn(min.toDouble(), max.toDouble()).toFloat()
    }

    private fun SharedPreferences.getIntOrNull(key: String): Int? =
        if (contains(key)) getInt(key, 0) else null

    private class EqualizerProfileNormalizingFactory : JsonDeserializer<EqualizerProfile> {
        override fun deserialize(json: JsonElement, typeOfT: Type, context: JsonDeserializationContext): EqualizerProfile {
            val profile = Gson().fromJson(json, EqualizerProfile::class.java) ?: EqualizerProfile()
            if (profile.eqGainRangeDb != null && profile.eqGainRangeDb!! <= 0f) profile.eqGainRangeDb = 15f
            if (profile.reverbPreset == null) profile.reverbPreset = 0
            if (profile.virtualizerMode == null) profile.virtualizerMode = 0
            if (profile.isHapticGeneratorEnabled == null) profile.isHapticGeneratorEnabled = false
            if (profile.isReverbEnabled == null) profile.isReverbEnabled = false
            return profile
        }
    }

    private class RecapEventNormalizingFactory : JsonDeserializer<RecapEvent> {
        override fun deserialize(json: JsonElement, typeOfT: Type, context: JsonDeserializationContext): RecapEvent =
            Gson().fromJson(json, RecapEvent::class.java) ?: RecapEvent()
    }

    companion object {
        private const val PREFS_NAME = "app_preferences"
        private const val KEY_THEME = "pref_theme"
        private const val KEY_CUSTOM_THEME_BG = "pref_custom_theme_bg"
        private const val KEY_CUSTOM_THEME_SEED = "pref_custom_theme_seed"
        private const val KEY_CURRENT_PRESET_NAME = "pref_current_preset_name"
        private const val KEY_CURRENT_PROFILE_NAME = "pref_current_profile_name"
        private const val KEY_BANDS = "pref_bands"
        private const val KEY_EQUALIZER_ENABLED = "pref_equalizer_enabled"
        private const val KEY_EQUALIZER_VALUES = "pref_equalizer_values"
        private const val KEY_SINGLE_BAND_ADJUSTMENT = "pref_single_band_adjustment"
        private const val KEY_LEGACY_EFFECTS = "pref_enable_legacy_effects"
        private const val KEY_EXPLANATORY_TEXT_ENABLED = "pref_explanatory_text_enabled"
        private const val KEY_HIDE_BAND_SELECTOR = "pref_hide_band_selector"
        private const val KEY_HIDE_MANUAL_EQ = "pref_hide_manual_eq"
        private const val KEY_HIDE_SINGLE_BAND_TOGGLE = "pref_hide_single_band_toggle"
        private const val KEY_KEEP_CONNECTED_GLOBAL_MIX = "pref_keep_connected_to_global_mix"
        private const val KEY_KEEP_CONNECTED_MUSIC_PLAYER = "pref_keep_connected_to_music_player"
        private const val KEY_METERS_VISUALIZATION = "pref_meters_visualization_enabled"
        private const val KEY_NUMBER_OF_MBC_BANDS = "pref_mbc_bands"
        private const val KEY_PROCESSING_TIME = "pref_processing_time"
        private const val KEY_CURRENT_SESSION_ID = "pref_current_session_id"
        private const val KEY_MUSIC_PLAYER_SESSION_ID = "pref_music_player_session_id"
        private const val KEY_EQ_GAIN_RANGE_DB = "eq_gain_range_db"
        private const val KEY_LANGUAGE = "language_preference"
        private const val KEY_SHOW_BACKGROUND_PILL = "show_background_pill"
        private const val KEY_SHOW_PLAYER_PILL = "show_player_pill"
        private const val KEY_SHOW_EFFECT_INFO_LINKS = "show_effect_info_links"
        private const val KEY_VOLUME_SLIDER_ENABLED = "volume_slider_enabled"
        private const val KEY_VOLUME_VALUE = "volume_value"
        private const val KEY_BASS_BOOST_ENABLED = "bass_boost_enabled"
        private const val KEY_BASS_BOOST_FREQUENCY = "bass_boost_frequency"
        private const val KEY_BASS_BOOST_GAIN = "bass_boost_gain"
        private const val KEY_AUDIO_BALANCE_ENABLED = "audio_balance_enabled"
        private const val KEY_AUDIO_BALANCE_VALUE = "audio_balance_value"
        private const val KEY_COMPRESSOR_ENABLED = "compressor_enabled"
        private const val KEY_HAPTIC_ENABLED = "haptic_generator_enabled"
        private const val KEY_LIMITER_ENABLED = "limiter_enabled"
        private const val KEY_LIMITER_THRESHOLD = "limiter_threshold"
        private const val KEY_LIMITER_RATIO = "limiter_ratio"
        private const val KEY_LIMITER_ATTACK = "limiter_attack_time"
        private const val KEY_LIMITER_RELEASE = "limiter_release_time"
        private const val KEY_LIMITER_POST_GAIN = "limiter_post_gain"
        private const val KEY_LIMITER_AUTO_GAIN = "limiter_auto_gain"
        private const val KEY_LOUDNESS_ENABLED = "loudness_enabled"
        private const val KEY_LOUDNESS_VALUE = "loudness_value"
        private const val KEY_GATE_ENABLED = "noise_gate_enabled"
        private const val KEY_GATE_THRESHOLD = "noise_gate_threshold"
        private const val KEY_GATE_RATIO = "noise_gate_ratio"
        private const val KEY_GATE_ATTACK = "noise_gate_attack_time"
        private const val KEY_GATE_RELEASE = "noise_gate_release_time"
        private const val KEY_GATE_HOLD = "noise_gate_hold_time"
        private const val KEY_GATE_KNEE = "noise_gate_knee_width"
        private const val KEY_GATE_PRE_GAIN = "noise_gate_pre_gain"
        private const val KEY_GATE_POST_GAIN = "noise_gate_post_gain"
        private const val KEY_GATE_EXPANDER_THRESHOLD = "noise_gate_expander_threshold"
        private const val KEY_GATE_EXPANDER_RATIO = "noise_gate_expander_ratio"
        private const val KEY_GATE_CUTOFF = "noise_gate_cutoff_frequency"
        private const val KEY_REVERB_ENABLED = "reverb_enabled"
        private const val KEY_REVERB_PRESET = "reverb_preset"
        private const val KEY_VIRTUALIZER_ENABLED = "virtualizer_enabled"
        private const val KEY_VIRTUALIZER_MODE = "virtualizer_mode"
        private const val KEY_VIRTUALIZER_STRENGTH = "virtualizer_strength"
        private const val KEY_PARAMETRIC_BANDS = "parametric_bands_json"
        private const val KEY_CUSTOM_PRESET = "custom_preset"
        private const val KEY_SAVED_PROFILES = "saved_profiles"
        private const val KEY_EQ_PROFILES = "eq_profiles_31"
        private const val KEY_SHOW_PROFILES_SECTION = "show_profiles_section"
        private const val KEY_SHOW_GRAPH_SECTION = "show_graph_section"
        private const val KEY_SHOW_SPECTRUM_SECTION = "show_spectrum_section"
        private const val KEY_SHOW_LIMITER_SECTION = "show_limiter_section"
        private const val KEY_SHOW_NOISE_GATE_SECTION = "show_noise_gate_section"
        private const val KEY_RECAP_EVENTS = "recap_events"

        @Volatile private var instanceRef: PreferenceManager? = null

        fun getInstance(context: Context): PreferenceManager =
            instanceRef ?: synchronized(this) {
                instanceRef ?: PreferenceManager(context).also { instanceRef = it }
            }
    }
}
