package com.example.domain

enum class ModelCategory {
    ASR_WHISPER,
    TTS_PIPER
}

data class OfflineModelSpec(
    val id: String,
    val category: ModelCategory,
    val titleEn: String,
    val titleAr: String,
    val subtitleEn: String,
    val subtitleAr: String,
    val downloadUrl: String,
    val archiveName: String,
    val folderName: String,
    val approxSizeMb: Int,
    val language: SupportedLanguage? = null,
    val voiceGender: VoiceGender? = null,
    val isRecommendedForLowRam: Boolean = false
)

object OfflineModelCatalog {

    val whisperTiny = OfflineModelSpec(
        id = "whisper_tiny",
        category = ModelCategory.ASR_WHISPER,
        titleEn = "Whisper Tiny (Multilingual INT8)",
        titleAr = "ويسبير تيني (متعدد اللغات خفيف)",
        subtitleEn = "Fastest recognition & auto language detection for Arabic, English, and Russian. Ideal for 3–4 GB RAM phones.",
        subtitleAr = "أسرع نموذج للتعرف على الكلام وكشف اللغة تلقائياً (العربية والإنجليزية والروسية). مثالي للهواتف محدودة الذاكرة.",
        downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-whisper-tiny.tar.bz2",
        archiveName = "sherpa-onnx-whisper-tiny.tar.bz2",
        folderName = "whisper-tiny",
        approxSizeMb = 111,
        isRecommendedForLowRam = true
    )

    val whisperBase = OfflineModelSpec(
        id = "whisper_base",
        category = ModelCategory.ASR_WHISPER,
        titleEn = "Whisper Base (Multilingual INT8)",
        titleAr = "ويسبير بيس (دقة أعلى)",
        subtitleEn = "Higher accuracy for Arabic & Russian dialects with moderate RAM usage.",
        subtitleAr = "دقة أعلى للتعرف على العربية والروسية مع استهلاك متوسط للذاكرة.",
        downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-whisper-base.tar.bz2",
        archiveName = "sherpa-onnx-whisper-base.tar.bz2",
        folderName = "whisper-base",
        approxSizeMb = 198,
        isRecommendedForLowRam = false
    )

    val ttsEnglishFemale = OfflineModelSpec(
        id = "tts_en_female",
        category = ModelCategory.TTS_PIPER,
        titleEn = "Piper English Female (Amy)",
        titleAr = "بايبر إنجليزي أنثوي (Amy)",
        subtitleEn = "Natural offline neural English voice (Female).",
        subtitleAr = "صوت عصبي طبيعي للإنجليزية بدون إنترنت (أنثوي).",
        downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-en_US-amy-medium-int8.tar.bz2",
        archiveName = "vits-piper-en_US-amy-medium-int8.tar.bz2",
        folderName = "tts-en-female",
        approxSizeMb = 20,
        language = SupportedLanguage.ENGLISH,
        voiceGender = VoiceGender.FEMALE,
        isRecommendedForLowRam = true
    )

    val ttsEnglishMale = OfflineModelSpec(
        id = "tts_en_male",
        category = ModelCategory.TTS_PIPER,
        titleEn = "Piper English Male (Ryan)",
        titleAr = "بايبر إنجليزي ذكوري (Ryan)",
        subtitleEn = "Natural offline neural English voice (Male).",
        subtitleAr = "صوت عصبي طبيعي للإنجليزية بدون إنترنت (ذكوري).",
        downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-en_US-ryan-medium-int8.tar.bz2",
        archiveName = "vits-piper-en_US-ryan-medium-int8.tar.bz2",
        folderName = "tts-en-male",
        approxSizeMb = 20,
        language = SupportedLanguage.ENGLISH,
        voiceGender = VoiceGender.MALE,
        isRecommendedForLowRam = true
    )

    val ttsRussianFemale = OfflineModelSpec(
        id = "tts_ru_female",
        category = ModelCategory.TTS_PIPER,
        titleEn = "Piper Russian Female (Irina)",
        titleAr = "بايبر روسي أنثوي (Irina)",
        subtitleEn = "Natural offline neural Russian voice (Female).",
        subtitleAr = "صوت عصبي طبيعي للروسية بدون إنترنت (أنثوي).",
        downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-ru_RU-irina-medium-int8.tar.bz2",
        archiveName = "vits-piper-ru_RU-irina-medium-int8.tar.bz2",
        folderName = "tts-ru-female",
        approxSizeMb = 20,
        language = SupportedLanguage.RUSSIAN,
        voiceGender = VoiceGender.FEMALE,
        isRecommendedForLowRam = true
    )

    val ttsRussianMale = OfflineModelSpec(
        id = "tts_ru_male",
        category = ModelCategory.TTS_PIPER,
        titleEn = "Piper Russian Male (Dmitri)",
        titleAr = "بايبر روسي ذكوري (Dmitri)",
        subtitleEn = "Natural offline neural Russian voice (Male).",
        subtitleAr = "صوت عصبي طبيعي للروسية بدون إنترنت (ذكوري).",
        downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-ru_RU-dmitri-medium-int8.tar.bz2",
        archiveName = "vits-piper-ru_RU-dmitri-medium-int8.tar.bz2",
        folderName = "tts-ru-male",
        approxSizeMb = 20,
        language = SupportedLanguage.RUSSIAN,
        voiceGender = VoiceGender.MALE,
        isRecommendedForLowRam = true
    )

    val ttsArabicMale = OfflineModelSpec(
        id = "tts_ar_male",
        category = ModelCategory.TTS_PIPER,
        titleEn = "Piper Arabic Male (Kareem)",
        titleAr = "بايبر عربي ذكوري (كريم)",
        subtitleEn = "Natural offline neural Arabic voice (Male). Open-source Piper currently provides male Arabic VITS voices.",
        subtitleAr = "صوت عربي عصبي طبيعي بدون إنترنت (ذكوري). النماذج المفتوحة المتاحة حالياً من بايبر للعربية هي أصوات ذكورية.",
        downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-ar_JO-kareem-medium-int8.tar.bz2",
        archiveName = "vits-piper-ar_JO-kareem-medium-int8.tar.bz2",
        folderName = "tts-ar-male",
        approxSizeMb = 20,
        language = SupportedLanguage.ARABIC,
        voiceGender = VoiceGender.MALE,
        isRecommendedForLowRam = true
    )

    val ttsArabicMiro = OfflineModelSpec(
        id = "tts_ar_miro",
        category = ModelCategory.TTS_PIPER,
        titleEn = "Piper Arabic Clear Male (Miro V2 High)",
        titleAr = "بايبر عربي عالي الوضوح (Miro V2)",
        subtitleEn = "High-clarity Arabic neural voice (Male). Used as alternate Arabic neural voice.",
        subtitleAr = "صوت عربي عصبي عالي الوضوح (ذكوري).",
        downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-ar_JO-SA_miro_V2-high-int8.tar.bz2",
        archiveName = "vits-piper-ar_JO-SA_miro_V2-high-int8.tar.bz2",
        folderName = "tts-ar-miro",
        approxSizeMb = 21,
        language = SupportedLanguage.ARABIC,
        voiceGender = VoiceGender.MALE,
        isRecommendedForLowRam = false
    )

    val allModels: List<OfflineModelSpec> = listOf(
        whisperTiny,
        whisperBase,
        ttsArabicMale,
        ttsArabicMiro,
        ttsEnglishFemale,
        ttsEnglishMale,
        ttsRussianFemale,
        ttsRussianMale
    )

    fun findTtsSpec(language: SupportedLanguage, gender: VoiceGender): OfflineModelSpec {
        return when (language) {
            SupportedLanguage.ENGLISH -> if (gender == VoiceGender.FEMALE) ttsEnglishFemale else ttsEnglishMale
            SupportedLanguage.RUSSIAN -> if (gender == VoiceGender.FEMALE) ttsRussianFemale else ttsRussianMale
            SupportedLanguage.ARABIC -> ttsArabicMale
        }
    }
}
