package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.ModelCategory
import com.example.domain.OfflineModelCatalog
import com.example.domain.OfflineModelSpec
import com.example.domain.SupportedLanguage
import com.example.engine.ModelInstallState
import com.example.ui.strings.AppCopy
import java.util.Locale

@Composable
fun ModelsScreen(
    modelStates: Map<String, ModelInstallState>,
    translationPacks: Map<SupportedLanguage, Boolean>,
    downloadingPack: SupportedLanguage?,
    diskUsageMb: Float,
    preferredWhisperId: String,
    copy: AppCopy,
    isArabicUi: Boolean,
    onDownloadModel: (OfflineModelSpec) -> Unit,
    onCancelDownload: (OfflineModelSpec) -> Unit,
    onDeleteModel: (OfflineModelSpec) -> Unit,
    onSelectWhisperModel: (String) -> Unit,
    onDownloadPack: (SupportedLanguage) -> Unit,
    onDeletePack: (SupportedLanguage) -> Unit,
    onClearCaches: () -> Unit,
    modifier: Modifier = Modifier
) {
    val asrModels = OfflineModelCatalog.allModels.filter { it.category == ModelCategory.ASR_WHISPER }
    val ttsModels = OfflineModelCatalog.allModels.filter { it.category == ModelCategory.TTS_PIPER }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = copy.modelsTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            item {
                StorageSummaryCard(
                    diskUsageMb = diskUsageMb,
                    copy = copy,
                    onClearCaches = onClearCaches
                )
            }

            item {
                Text(
                    text = copy.asrSectionTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            item {
                SileroVadBundledCard(copy = copy, isArabicUi = isArabicUi)
            }

            items(asrModels, key = { it.id }) { spec ->
                val state = modelStates[spec.id] ?: ModelInstallState(spec)
                ModelInstallCard(
                    state = state,
                    isSelectedAsr = (spec.id == preferredWhisperId),
                    copy = copy,
                    isArabicUi = isArabicUi,
                    onDownload = { onDownloadModel(spec) },
                    onCancel = { onCancelDownload(spec) },
                    onDelete = { onDeleteModel(spec) },
                    onSelectAsDefault = { onSelectWhisperModel(spec.id) }
                )
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = copy.translationPacksTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            items(SupportedLanguage.entries, key = { it.code }) { lang ->
                val isDownloaded = translationPacks[lang] == true
                val isDownloading = downloadingPack == lang
                TranslationPackCard(
                    language = lang,
                    isDownloaded = isDownloaded,
                    isDownloading = isDownloading,
                    copy = copy,
                    isArabicUi = isArabicUi,
                    onDownload = { onDownloadPack(lang) },
                    onDelete = { onDeletePack(lang) }
                )
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = copy.ttsSectionTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            items(ttsModels, key = { it.id }) { spec ->
                val state = modelStates[spec.id] ?: ModelInstallState(spec)
                ModelInstallCard(
                    state = state,
                    isSelectedAsr = false,
                    copy = copy,
                    isArabicUi = isArabicUi,
                    onDownload = { onDownloadModel(spec) },
                    onCancel = { onCancelDownload(spec) },
                    onDelete = { onDeleteModel(spec) },
                    onSelectAsDefault = null
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun StorageSummaryCard(
    diskUsageMb: Float,
    copy: AppCopy,
    onClearCaches: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.Memory,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = copy.storageUsedLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f MB", diskUsageMb),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            OutlinedButton(
                onClick = onClearCaches,
                modifier = Modifier.testTag("clear_cache_button")
            ) {
                Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(copy.clearCache)
            }
        }
    }
}

@Composable
private fun SileroVadBundledCard(copy: AppCopy, isArabicUi: Boolean) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.GraphicEq,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Silero VAD v4 (INT8)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isArabicUi) "كاشف النشاط الصوتي مدمج داخل التطبيق (0.2 MB)" else "Built-in speech segmentation model bundled inside APK (0.2 MB)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer
            ) {
                Text(
                    text = copy.bundledReady,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun ModelInstallCard(
    state: ModelInstallState,
    isSelectedAsr: Boolean,
    copy: AppCopy,
    isArabicUi: Boolean,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onSelectAsDefault: (() -> Unit)?
) {
    val spec = state.spec
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("model_card_${spec.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (spec.category == ModelCategory.ASR_WHISPER) Icons.Filled.GraphicEq else Icons.Filled.RecordVoiceOver,
                        contentDescription = null,
                        tint = if (state.isInstalled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = if (isArabicUi) spec.titleAr else spec.titleEn,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (state.isInstalled) {
                                String.format(Locale.US, "${copy.installed} • %.1f MB", state.installedSizeMb)
                            } else {
                                "~${spec.approxSizeMb} MB"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.isInstalled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (state.isDownloading || state.isExtracting) {
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier.testTag("cancel_model_${spec.id}")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = copy.cancel)
                    }
                } else if (state.isInstalled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (onSelectAsDefault != null && !isSelectedAsr) {
                            FilledTonalButton(onClick = onSelectAsDefault) {
                                Text(if (isArabicUi) "تفعيل" else "Use")
                            }
                        } else if (isSelectedAsr) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = if (isArabicUi) "نشط" else "Active",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_model_${spec.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = copy.delete,
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                } else {
                    Button(
                        onClick = onDownload,
                        modifier = Modifier.testTag("download_model_${spec.id}")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(copy.download)
                    }
                }
            }

            Text(
                text = if (isArabicUi) spec.subtitleAr else spec.subtitleEn,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (state.isDownloading || state.isExtracting) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { state.progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = if (state.isExtracting) {
                            copy.extracting
                        } else {
                            String.format(
                                Locale.US,
                                "%s %.1f / %.1f MB (%d%%)",
                                copy.downloading,
                                state.downloadedMb,
                                state.totalMb,
                                (state.progress * 100).toInt()
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (state.error != null) {
                Text(
                    text = state.error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun TranslationPackCard(
    language: SupportedLanguage,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    copy: AppCopy,
    isArabicUi: Boolean,
    onDownload: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mlkit_pack_${language.code}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (isDownloaded) Icons.Filled.CheckCircle else Icons.Filled.Translate,
                    contentDescription = null,
                    tint = if (isDownloaded) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "${language.nativeName} (${language.englishName})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isDownloaded) {
                            if (isArabicUi) "حزمة الترجمة متوفرة بدون إنترنت (~30 MB)" else "Offline NMT pack ready (~30 MB)"
                        } else {
                            if (isArabicUi) "غير محملة (~30 MB)" else "Not downloaded (~30 MB)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isDownloading) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
            } else if (isDownloaded) {
                if (language != SupportedLanguage.ENGLISH) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = copy.delete,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Text(
                            text = copy.installed,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            } else {
                Button(onClick = onDownload) {
                    Text(copy.download)
                }
            }
        }
    }
}
