package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.OfflineModelCatalog
import com.example.domain.SourceLanguageOption
import com.example.domain.SubtitleColorPreset
import com.example.domain.SubtitleStyleConfig
import com.example.domain.SupportedLanguage
import com.example.domain.VoiceGender
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "osama_translate_prefs")

data class UserPreferences(
    val uiArabicRtl: Boolean = true,
    val darkTheme: Boolean = true,
    val sourceLanguage: SourceLanguageOption = SourceLanguageOption.AUTO,
    val targetLanguage: SupportedLanguage = SupportedLanguage.ARABIC,
    val voiceGender: VoiceGender = VoiceGender.MALE,
    val dubbingEnabled: Boolean = true,
    val originalAudioVolume: Float = 0.20f,
    val dubbingSpeed: Float = 1.05f,
    val preferredWhisperModelId: String = OfflineModelCatalog.whisperTiny.id,
    val inferenceThreads: Int = 4,
    val subtitleStyle: SubtitleStyleConfig = SubtitleStyleConfig()
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val UI_ARABIC_RTL = booleanPreferencesKey("ui_arabic_rtl")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val SOURCE_LANG = stringPreferencesKey("source_lang")
        val TARGET_LANG = stringPreferencesKey("target_lang")
        val VOICE_GENDER = stringPreferencesKey("voice_gender")
        val DUBBING_ENABLED = booleanPreferencesKey("dubbing_enabled")
        val ORIGINAL_VOLUME = floatPreferencesKey("original_volume")
        val DUBBING_SPEED = floatPreferencesKey("dubbing_speed")
        val WHISPER_MODEL_ID = stringPreferencesKey("whisper_model_id")
        val INFERENCE_THREADS = intPreferencesKey("inference_threads")
        val SUBTITLE_FONT_SP = floatPreferencesKey("subtitle_font_sp")
        val SUBTITLE_BG_OPACITY = floatPreferencesKey("subtitle_bg_opacity")
        val SUBTITLE_COLOR = stringPreferencesKey("subtitle_color")
        val SUBTITLE_SHOW_ORIGINAL = booleanPreferencesKey("subtitle_show_original")
        val SUBTITLE_BOTTOM_DP = floatPreferencesKey("subtitle_bottom_dp")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            uiArabicRtl = prefs[Keys.UI_ARABIC_RTL] ?: true,
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            sourceLanguage = SourceLanguageOption.fromCode(prefs[Keys.SOURCE_LANG]),
            targetLanguage = SupportedLanguage.fromCode(prefs[Keys.TARGET_LANG]) ?: SupportedLanguage.ARABIC,
            voiceGender = VoiceGender.fromKey(prefs[Keys.VOICE_GENDER]),
            dubbingEnabled = prefs[Keys.DUBBING_ENABLED] ?: true,
            originalAudioVolume = prefs[Keys.ORIGINAL_VOLUME] ?: 0.20f,
            dubbingSpeed = prefs[Keys.DUBBING_SPEED] ?: 1.05f,
            preferredWhisperModelId = prefs[Keys.WHISPER_MODEL_ID] ?: OfflineModelCatalog.whisperTiny.id,
            inferenceThreads = prefs[Keys.INFERENCE_THREADS] ?: 4,
            subtitleStyle = SubtitleStyleConfig(
                fontSizeSp = prefs[Keys.SUBTITLE_FONT_SP] ?: 18f,
                backgroundOpacity = prefs[Keys.SUBTITLE_BG_OPACITY] ?: 0.72f,
                colorPreset = SubtitleColorPreset.fromKey(prefs[Keys.SUBTITLE_COLOR]),
                showOriginalText = prefs[Keys.SUBTITLE_SHOW_ORIGINAL] ?: true,
                bottomPaddingDp = prefs[Keys.SUBTITLE_BOTTOM_DP] ?: 24f
            )
        )
    }

    suspend fun setUiArabicRtl(enabled: Boolean) {
        context.dataStore.edit { it[Keys.UI_ARABIC_RTL] = enabled }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setSourceLanguage(option: SourceLanguageOption) {
        context.dataStore.edit { it[Keys.SOURCE_LANG] = option.code }
    }

    suspend fun setTargetLanguage(language: SupportedLanguage) {
        context.dataStore.edit { it[Keys.TARGET_LANG] = language.code }
    }

    suspend fun setVoiceGender(gender: VoiceGender) {
        context.dataStore.edit { it[Keys.VOICE_GENDER] = gender.key }
    }

    suspend fun setDubbingEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DUBBING_ENABLED] = enabled }
    }

    suspend fun setOriginalAudioVolume(volume: Float) {
        context.dataStore.edit { it[Keys.ORIGINAL_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setDubbingSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.DUBBING_SPEED] = speed.coerceIn(0.75f, 1.5f) }
    }

    suspend fun setPreferredWhisperModel(modelId: String) {
        context.dataStore.edit { it[Keys.WHISPER_MODEL_ID] = modelId }
    }

    suspend fun setInferenceThreads(threads: Int) {
        context.dataStore.edit { it[Keys.INFERENCE_THREADS] = threads.coerceIn(1, 8) }
    }

    suspend fun updateSubtitleStyle(style: SubtitleStyleConfig) {
        context.dataStore.edit {
            it[Keys.SUBTITLE_FONT_SP] = style.fontSizeSp
            it[Keys.SUBTITLE_BG_OPACITY] = style.backgroundOpacity
            it[Keys.SUBTITLE_COLOR] = style.colorPreset.key
            it[Keys.SUBTITLE_SHOW_ORIGINAL] = style.showOriginalText
            it[Keys.SUBTITLE_BOTTOM_DP] = style.bottomPaddingDp
        }
    }
}
