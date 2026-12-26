package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.AppPreferences
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.util.PassportBackgroundChoice
import com.example.util.PassportPhotoSession
import com.example.util.StudentPhotoHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Fast, single-segmentation passport photo editor shown after Camera capture, Gallery pick,
 * or tapping "Change Background Color" on an existing student photo.
 * Runs ML Kit Selfie Segmentation once, switches instantly across 5 standard solid passport
 * background colors + Original, remembers the teacher's previous choice, and guarantees <= 100 KB.
 */
@Composable
fun CameraPhotoBackgroundDialog(
    capturedUri: Uri,
    targetWidth: Int = StudentPhotoHelper.HD_MASTER_WIDTH,
    targetHeight: Int = StudentPhotoHelper.HD_MASTER_HEIGHT,
    onSelectPhotoBase64: (String) -> Unit,
    onSelectMasterPhotoBytes: ((hdMasterBytes: ByteArray, compactFallbackBase64: String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isBn = LocalAppLanguage.current == AppLanguage.BN
    val savedChoice = remember(capturedUri) {
        PassportBackgroundChoice.fromKey(AppPreferences.loadPassportBgChoice(context))
    }
    val useHdMasterPipeline = onSelectMasterPhotoBytes != null
    val sessionTargetW = if (useHdMasterPipeline) targetWidth else StudentPhotoHelper.PASSPORT_OUTPUT_WIDTH
    val sessionTargetH = if (useHdMasterPipeline) targetHeight else StudentPhotoHelper.PASSPORT_OUTPUT_HEIGHT

    var isProcessing by remember(capturedUri) { mutableStateOf(true) }
    var isSavingPhoto by remember(capturedUri) { mutableStateOf(false) }
    var session by remember(capturedUri) { mutableStateOf<PassportPhotoSession?>(null) }
    var selectedChoice by remember(capturedUri) { mutableStateOf(savedChoice) }
    var previewBitmap by remember(capturedUri) { mutableStateOf<ImageBitmap?>(null) }

    DisposableEffect(session) {
        val activeSession = session
        onDispose {
            activeSession?.recycle()
        }
    }

    LaunchedEffect(capturedUri, sessionTargetW, sessionTargetH) {
        isProcessing = true
        val prepared = StudentPhotoHelper.preparePassportPhotoSession(
            context = context,
            uri = capturedUri,
            targetW = sessionTargetW,
            targetH = sessionTargetH
        )
        if (prepared == null) {
            Toast.makeText(
                context,
                if (isBn) "ছবি প্রসেস করা যায়নি।" else "Could not process photo.",
                Toast.LENGTH_SHORT
            ).show()
            isProcessing = false
            onDismiss()
        } else {
            val initialChoice = if (prepared.subjectDetected) savedChoice else PassportBackgroundChoice.ORIGINAL
            selectedChoice = initialChoice
            previewBitmap = withContext(Dispatchers.Default) {
                prepared.renderPreviewImage(initialChoice)
            }
            session = prepared
            isProcessing = false
        }
    }

    LaunchedEffect(session, selectedChoice) {
        val active = session ?: return@LaunchedEffect
        val effectiveChoice = if (active.subjectDetected) selectedChoice else PassportBackgroundChoice.ORIGINAL
        previewBitmap = withContext(Dispatchers.Default) {
            active.renderPreviewImage(effectiveChoice)
        }
    }

    val activeSession = session

    AlertDialog(
        onDismissRequest = { if (!isProcessing && !isSavingPhoto) onDismiss() },
        title = {
            Text(
                text = if (isBn) "পাসপোর্ট ছবির ব্যাকগ্রাউন্ড" else "Passport Photo Background",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            if (isProcessing || activeSession == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(36.dp))
                    Text(
                        text = if (isBn) {
                            "ছবির মান উন্নত ও ব্যাকগ্রাউন্ড প্রস্তুত হচ্ছে…"
                        } else {
                            "Enhancing photo & preparing background options…"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                val effectiveChoice = if (activeSession.subjectDetected) {
                    selectedChoice
                } else {
                    PassportBackgroundChoice.ORIGINAL
                }
                val choiceLabel = if (isBn) effectiveChoice.labelBn else effectiveChoice.labelEn

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(150.dp)
                            .aspectRatio(
                                (activeSession.width.toFloat() / activeSession.height.coerceAtLeast(1).toFloat())
                                    .coerceIn(0.6f, 1.2f)
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .background(
                                effectiveChoice.bgArgb?.let { Color(it) } ?: MaterialTheme.colorScheme.surface
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = previewBitmap ?: activeSession.originalPreview
                        Image(
                            bitmap = bmp,
                            contentDescription = choiceLabel,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (useHdMasterPipeline) {
                                if (isBn) {
                                    "$choiceLabel • HD ${activeSession.width}×${activeSession.height} (২০০–৩০০ KB)"
                                } else {
                                    "$choiceLabel • HD ${activeSession.width}×${activeSession.height} (200–300 KB)"
                                }
                            } else {
                                if (isBn) "$choiceLabel • ≤১০০ KB" else "$choiceLabel • ≤100 KB"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    if (activeSession.subjectDetected) {
                        Text(
                            text = if (isBn) {
                                "ব্যাকগ্রাউন্ড রঙ নির্বাচন করুন (পরবর্তী ছবির জন্য মনে রাখা হবে):"
                            } else {
                                "Pick a solid passport background (remembered next time):"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PassportBackgroundChoice.SOLID_CHOICES.forEach { choice ->
                                val bgColor = Color(choice.bgArgb!!)
                                val isSelected = selectedChoice == choice
                                val label = if (isBn) choice.labelBn else choice.labelEn
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !isSavingPhoto) {
                                            selectedChoice = choice
                                        }
                                        .semantics { contentDescription = label }
                                        .testTag("passport_bg_${choice.prefKey}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(bgColor)
                                            .border(
                                                width = if (isSelected) 3.dp else 1.5.dp,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.outline
                                                },
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = if (bgColor.luminance() > 0.55f) Color(0xFF0F172A) else Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        FilterChip(
                            selected = selectedChoice == PassportBackgroundChoice.ORIGINAL,
                            onClick = { if (!isSavingPhoto) selectedChoice = PassportBackgroundChoice.ORIGINAL },
                            leadingIcon = {
                                Icon(Icons.Rounded.Photo, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = {
                                Text(
                                    text = if (isBn) "মূল ছবি রাখুন (ব্যাকগ্রাউন্ড পরিবর্তন ছাড়া)" else "Keep Original Background",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            modifier = Modifier.testTag("camera_option_original")
                        )
                    } else {
                        Text(
                            text = if (isBn) {
                                "ছবিতে স্পষ্ট ব্যক্তি শনাক্ত না হওয়ায় উন্নত মানের মূল ছবিটি সংরক্ষণের জন্য প্রস্তুত রয়েছে।"
                            } else {
                                "No clear person silhouette detected — your enhanced original photo (≤100 KB) is ready."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    Button(
                        onClick = {
                            if (isSavingPhoto) return@Button
                            isSavingPhoto = true
                            scope.launch {
                                val masterCallback = onSelectMasterPhotoBytes
                                if (masterCallback != null) {
                                    val pair = withContext(Dispatchers.Default) {
                                        val hdBytes = activeSession.encodeHdMasterBytesForSave(effectiveChoice)
                                        val fallbackB64 = activeSession.encodeForSave(effectiveChoice).orEmpty()
                                        hdBytes to fallbackB64
                                    }
                                    isSavingPhoto = false
                                    val hdBytes = pair.first
                                    if (hdBytes == null || hdBytes.isEmpty()) {
                                        Toast.makeText(
                                            context,
                                            if (isBn) "HD ছবি প্রস্তুত করা যায়নি।" else "Could not encode HD master photo.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        if (activeSession.subjectDetected) {
                                            AppPreferences.savePassportBgChoice(context, effectiveChoice.prefKey)
                                        }
                                        masterCallback(hdBytes, pair.second)
                                    }
                                } else {
                                    val encoded = withContext(Dispatchers.Default) {
                                        activeSession.encodeForSave(effectiveChoice)
                                    }
                                    isSavingPhoto = false
                                    if (encoded.isNullOrBlank()) {
                                        Toast.makeText(
                                            context,
                                            if (isBn) "ছবির সাইজ ১০০ KB-এর মধ্যে করা যায়নি।" else "Could not fit photo within 100 KB.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        if (activeSession.subjectDetected) {
                                            AppPreferences.savePassportBgChoice(context, effectiveChoice.prefKey)
                                        }
                                        onSelectPhotoBase64(encoded)
                                    }
                                }
                            }
                        },
                        enabled = !isSavingPhoto,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("camera_save_sky_blue_button")
                    ) {
                        if (isSavingPhoto) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isBn) "এই ছবিটি সেভ করুন" else "Save Selected Photo",
                            maxLines = 1
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isProcessing && !isSavingPhoto,
                modifier = Modifier.testTag("camera_photo_dialog_cancel")
            ) {
                Text(if (isBn) "বাতিল" else "Cancel")
            }
        }
    )
}
