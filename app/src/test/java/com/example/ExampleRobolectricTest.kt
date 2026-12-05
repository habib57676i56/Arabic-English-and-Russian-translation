package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.SubtitleCueEntity
import com.example.data.repository.VideoLibraryRepository
import com.example.domain.OfflineModelCatalog
import com.example.domain.SupportedLanguage
import com.example.domain.VoiceGender
import com.example.engine.AudioExtractorEngine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivity_opensAndNavigatesAcrossAllTabs() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pick_video_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_mkv_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_url_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_models").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_card_whisper_tiny").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lang_arabic_rtl_chip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lang_english_ltr_chip").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_studio").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_url_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_url_input").assertIsDisplayed()
    }

    @Test
    fun appName_isOsamaTranslate() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("OSAMA TRANSLATE", context.getString(R.string.app_name))
    }

    @Test
    fun supportedLanguages_restrictOnlyArabicEnglishRussian() {
        assertEquals(SupportedLanguage.ARABIC, SupportedLanguage.fromCode("ar"))
        assertEquals(SupportedLanguage.ENGLISH, SupportedLanguage.fromCode("EN-us"))
        assertEquals(SupportedLanguage.RUSSIAN, SupportedLanguage.fromCode("ru"))
        assertNull(SupportedLanguage.fromCode("fr"))
        assertNull(SupportedLanguage.fromCode("es"))
        assertTrue(SupportedLanguage.ARABIC.isRtl)
    }

    @Test
    fun roomRepository_insertsVideoCuesAndFormatsSrt() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = VideoLibraryRepository(db.videoDao(), db.subtitleDao())

        val videoId = repo.addOrOpenVideo("content://media/video/42", "sample.mkv", false, "ar")
        repo.insertCue(
            SubtitleCueEntity(
                videoId = videoId,
                startMs = 1500L,
                endMs = 4250L,
                detectedLang = "en",
                sourceText = "Hello world",
                translatedText = "مرحبا بالعالم",
                targetLang = "ar"
            )
        )

        val cues = repo.getCues(videoId)
        assertEquals(1, cues.size)
        val srt = repo.formatAsSrt(cues, includeOriginal = true)
        assertTrue(srt.contains("00:00:01,500 --> 00:00:04,250"))
        assertTrue(srt.contains("مرحبا بالعالم"))
        assertTrue(srt.contains("Hello world"))
        db.close()
    }

    @Test
    fun wavParser_handlesListChunkBeforeDataChunk() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val extractor = AudioExtractorEngine(context)
        val tmpWav = File(context.cacheDir, "test_list_chunk.wav")

        val pcmBytes = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
            .putShort(16384)
            .putShort(-16384)
            .array()

        val listPayload = "INFO".toByteArray(Charsets.US_ASCII)
        val out = ByteArrayOutputStream()
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        out.write(intLe(36 + 8 + listPayload.size + pcmBytes.size))
        out.write("WAVE".toByteArray(Charsets.US_ASCII))
        out.write("fmt ".toByteArray(Charsets.US_ASCII))
        out.write(intLe(16))
        out.write(shortLe(1))
        out.write(shortLe(1))
        out.write(intLe(16000))
        out.write(intLe(32000))
        out.write(shortLe(2))
        out.write(shortLe(16))
        out.write("LIST".toByteArray(Charsets.US_ASCII))
        out.write(intLe(listPayload.size))
        out.write(listPayload)
        out.write("data".toByteArray(Charsets.US_ASCII))
        out.write(intLe(pcmBytes.size))
        out.write(pcmBytes)
        tmpWav.writeBytes(out.toByteArray())

        val floats = extractor.readWavPcm16ToFloat(tmpWav)
        tmpWav.delete()

        assertEquals(2, floats.size)
        assertEquals(0.5f, floats[0], 0.001f)
        assertEquals(-0.5f, floats[1], 0.001f)
    }

    @Test
    fun modelCatalog_containsWhisperAndPiperVoices() {
        assertEquals(
            OfflineModelCatalog.ttsEnglishFemale,
            OfflineModelCatalog.findTtsSpec(SupportedLanguage.ENGLISH, VoiceGender.FEMALE)
        )
        assertEquals(
            OfflineModelCatalog.ttsRussianMale,
            OfflineModelCatalog.findTtsSpec(SupportedLanguage.RUSSIAN, VoiceGender.MALE)
        )
        assertEquals(
            OfflineModelCatalog.ttsArabicMale,
            OfflineModelCatalog.findTtsSpec(SupportedLanguage.ARABIC, VoiceGender.MALE)
        )
    }

    private fun intLe(v: Int): ByteArray =
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()

    private fun shortLe(v: Int): ByteArray =
        ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(v.toShort()).array()
}
