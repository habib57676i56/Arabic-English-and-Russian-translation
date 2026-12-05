package com.example.engine

import com.example.domain.SupportedLanguage
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class OfflineTranslationEngine {

    private val modelManager: RemoteModelManager by lazy { RemoteModelManager.getInstance() }
    private val languageIdentifier by lazy {
        LanguageIdentification.getClient(
            LanguageIdentificationOptions.Builder()
                .setConfidenceThreshold(0.35f)
                .build()
        )
    }

    private val translatorCache = ConcurrentHashMap<String, Translator>()

    private val _downloadedPacks = MutableStateFlow(
        mapOf(
            SupportedLanguage.ARABIC to false,
            SupportedLanguage.ENGLISH to true, // ML Kit English is lightweight/base
            SupportedLanguage.RUSSIAN to false
        )
    )
    val downloadedPacks: StateFlow<Map<SupportedLanguage, Boolean>> = _downloadedPacks.asStateFlow()

    private val _downloadingPack = MutableStateFlow<SupportedLanguage?>(null)
    val downloadingPack: StateFlow<SupportedLanguage?> = _downloadingPack.asStateFlow()

    suspend fun refreshDownloadedPacks() = withContext(Dispatchers.IO) {
        runCatching {
            val models = modelManager.getDownloadedModels(TranslateRemoteModel::class.java).awaitResult()
            val codes = models.map { it.language }.toSet()
            _downloadedPacks.value = mapOf(
                SupportedLanguage.ARABIC to codes.contains(TranslateLanguage.ARABIC),
                SupportedLanguage.ENGLISH to (codes.contains(TranslateLanguage.ENGLISH) || codes.isNotEmpty()),
                SupportedLanguage.RUSSIAN to codes.contains(TranslateLanguage.RUSSIAN)
            )
        }
    }

    suspend fun downloadLanguagePack(language: SupportedLanguage): Result<Unit> =
        withContext(Dispatchers.IO) {
            _downloadingPack.value = language
            try {
                val model = TranslateRemoteModel.Builder(toMlKitCode(language)).build()
                val conditions = DownloadConditions.Builder().build()
                modelManager.download(model, conditions).awaitResult()
                refreshDownloadedPacks()
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                _downloadingPack.value = null
            }
        }

    suspend fun deleteLanguagePack(language: SupportedLanguage): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val model = TranslateRemoteModel.Builder(toMlKitCode(language)).build()
                modelManager.deleteDownloadedModel(model).awaitResult()
                refreshDownloadedPacks()
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun detectLanguageAmongSupported(
        text: String,
        whisperHintCode: String? = null
    ): SupportedLanguage = withContext(Dispatchers.Default) {
        // 1. Strong Unicode script check for Arabic & Cyrillic
        detectByScript(text)?.let { return@withContext it }

        // 2. Whisper acoustic language hint
        SupportedLanguage.fromCode(whisperHintCode)?.let { return@withContext it }

        // 3. On-device ML Kit Language Identification fallback
        val identified = runCatching { languageIdentifier.identifyLanguage(text).awaitResult() }.getOrNull()
        SupportedLanguage.fromCode(identified) ?: SupportedLanguage.ENGLISH
    }

    suspend fun translate(
        text: String,
        sourceLang: SupportedLanguage,
        targetLang: SupportedLanguage
    ): Result<String> = withContext(Dispatchers.IO) {
        if (text.isBlank() || sourceLang == targetLang) {
            return@withContext Result.success(text)
        }
        try {
            val key = "${sourceLang.code}->${targetLang.code}"
            val translator = translatorCache.getOrPut(key) {
                val options = TranslatorOptions.Builder()
                    .setSourceLanguage(toMlKitCode(sourceLang))
                    .setTargetLanguage(toMlKitCode(targetLang))
                    .build()
                Translation.getClient(options)
            }
            val conditions = DownloadConditions.Builder().build()
            translator.downloadModelIfNeeded(conditions).awaitResult()
            refreshDownloadedPacks()
            val translated = translator.translate(text).awaitResult()
            Result.success(translated.trim())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun detectByScript(text: String): SupportedLanguage? {
        var arabicCount = 0
        var cyrillicCount = 0
        var latinCount = 0
        for (ch in text) {
            when (ch.code) {
                in 0x0600..0x06FF, in 0x0750..0x077F, in 0x08A0..0x08FF -> arabicCount++
                in 0x0400..0x04FF, in 0x0500..0x052F -> cyrillicCount++
                in 'A'.code..'Z'.code, in 'a'.code..'z'.code -> latinCount++
            }
        }
        return when {
            arabicCount >= 2 && arabicCount >= cyrillicCount && arabicCount >= latinCount -> SupportedLanguage.ARABIC
            cyrillicCount >= 2 && cyrillicCount >= arabicCount && cyrillicCount >= latinCount -> SupportedLanguage.RUSSIAN
            latinCount >= 3 && arabicCount == 0 && cyrillicCount == 0 -> SupportedLanguage.ENGLISH
            else -> null
        }
    }

    private fun toMlKitCode(language: SupportedLanguage): String = when (language) {
        SupportedLanguage.ARABIC -> TranslateLanguage.ARABIC
        SupportedLanguage.ENGLISH -> TranslateLanguage.ENGLISH
        SupportedLanguage.RUSSIAN -> TranslateLanguage.RUSSIAN
    }

    fun release() {
        translatorCache.values.forEach { runCatching { it.close() } }
        translatorCache.clear()
        runCatching { languageIdentifier.close() }
    }
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result ->
        if (cont.isActive) cont.resume(result)
    }
    addOnFailureListener { exception ->
        if (cont.isActive) cont.resumeWithException(exception)
    }
    addOnCanceledListener {
        if (cont.isActive) cont.cancel()
    }
}
