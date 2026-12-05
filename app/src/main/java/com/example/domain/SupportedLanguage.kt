package com.example.domain

enum class SupportedLanguage(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val isRtl: Boolean
) {
    ARABIC("ar", "العربية", "Arabic", true),
    ENGLISH("en", "English", "English", false),
    RUSSIAN("ru", "Русский", "Russian", false);

    companion object {
        fun fromCode(code: String?): SupportedLanguage? {
            val normalized = code?.trim()?.lowercase()?.take(2) ?: return null
            return entries.firstOrNull { it.code == normalized }
        }
    }
}

enum class SourceLanguageOption(
    val code: String,
    val arabicLabel: String,
    val englishLabel: String
) {
    AUTO("auto", "كشف تلقائي", "Auto Detect"),
    ARABIC("ar", "العربية", "Arabic"),
    ENGLISH("en", "الإنجليزية", "English"),
    RUSSIAN("ru", "الروسية", "Russian");

    fun toSupportedLanguageOrNull(): SupportedLanguage? = SupportedLanguage.fromCode(code)

    companion object {
        fun fromCode(code: String?): SourceLanguageOption {
            return entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: AUTO
        }
    }
}

enum class VoiceGender(val key: String, val arabicLabel: String, val englishLabel: String) {
    FEMALE("female", "صوت أنثوي", "Female Voice"),
    MALE("male", "صوت ذكوري", "Male Voice");

    companion object {
        fun fromKey(key: String?): VoiceGender {
            return entries.firstOrNull { it.key == key } ?: FEMALE
        }
    }
}

enum class SubtitleColorPreset(
    val key: String,
    val colorArgb: Long,
    val arabicLabel: String,
    val englishLabel: String
) {
    WHITE("white", 0xFFFFFFFF, "أبيض نقي", "Pure White"),
    AMBER("amber", 0xFFFDE047, "أصفر سينمائي", "Cinema Gold"),
    CYAN("cyan", 0xFF67E8F9, "سماوي ساطع", "Electric Cyan"),
    MINT("mint", 0xFF6EE7B7, "أخضر نعناعي", "Mint Glow");

    companion object {
        fun fromKey(key: String?): SubtitleColorPreset {
            return entries.firstOrNull { it.key == key } ?: WHITE
        }
    }
}

data class SubtitleStyleConfig(
    val fontSizeSp: Float = 18f,
    val backgroundOpacity: Float = 0.72f,
    val colorPreset: SubtitleColorPreset = SubtitleColorPreset.WHITE,
    val showOriginalText: Boolean = true,
    val bottomPaddingDp: Float = 24f
)
