package com.example.util

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * Zero-permission phone number picker using the system Contacts app (ACTION_PICK on Phone.CONTENT_URI).
 */
@Composable
fun rememberContactPhonePicker(
    onPhonePicked: (String) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val contactUri = result.data?.data ?: return@rememberLauncherForActivityResult
            try {
                context.contentResolver.query(
                    contactUri,
                    arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                        val rawNumber = if (idx >= 0) cursor.getString(idx).orEmpty() else ""
                        val cleaned = rawNumber.replace(Regex("[\\s\\-()]+"), "").trim()
                        if (cleaned.isNotBlank()) {
                            onPhonePicked(cleaned)
                        }
                    }
                }
            } catch (_: Exception) {
                Toast.makeText(context, "Could not read phone number from contact.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    return {
        val intent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
        try {
            launcher.launch(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "No Contacts app available on this device.", Toast.LENGTH_SHORT).show()
        }
    }
}

data class CameraOrGalleryActions(
    val launchCamera: () -> Unit,
    val launchGallery: () -> Unit
)

private object TakePictureWithUriPermissions : ActivityResultContracts.TakePicture() {
    override fun createIntent(context: Context, input: Uri): Intent {
        return super.createIntent(context, input).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            if (clipData == null) {
                clipData = ClipData.newRawUri("capture_output", input)
            }
        }
    }
}

/**
 * Provides both direct camera capture (with runtime CAMERA permission flow) and
 * zero-permission Photo Picker gallery selection, compressing either result to 3:4 passport Base64.
 */
@Composable
fun rememberCameraOrGalleryPhotoPicker(
    compressor: (Context, Uri) -> String? = StudentPhotoHelper::compressUriToPassportBase64,
    createCameraUri: (Context) -> Uri = StudentPhotoHelper::createTempCameraPhotoUri,
    onCameraPhotoUriCaptured: ((Uri) -> Unit)? = null,
    onGalleryPhotoUriPicked: ((Uri) -> Unit)? = null,
    onPhotoBase64: (String) -> Unit
): CameraOrGalleryActions {
    val context = LocalContext.current
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }

    val handleGalleryUri: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            if (onGalleryPhotoUriPicked != null) {
                onGalleryPhotoUriPicked(uri)
            } else {
                val encoded = compressor(context, uri)
                if (encoded != null) {
                    onPhotoBase64(encoded)
                } else {
                    Toast.makeText(context, "Could not process selected photo.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = handleGalleryUri
    )

    val fallbackGetContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = handleGalleryUri
    )

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = TakePictureWithUriPermissions
    ) { success ->
        val uri = pendingCameraUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (success && uri != null) {
            if (onCameraPhotoUriCaptured != null) {
                onCameraPhotoUriCaptured(uri)
            } else {
                val encoded = compressor(context, uri)
                if (encoded != null) {
                    onPhotoBase64(encoded)
                } else {
                    Toast.makeText(context, "Could not process captured photo.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val startCameraCapture: () -> Unit = {
        try {
            val uri = createCameraUri(context)
            pendingCameraUriString = uri.toString()
            cameraLauncher.launch(uri)
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to open camera on this device.", Toast.LENGTH_SHORT).show()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startCameraCapture()
        } else {
            Toast.makeText(
                context,
                "Camera permission is required to capture a student photograph.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    return CameraOrGalleryActions(
        launchCamera = {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                startCameraCapture()
            } else {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }
        },
        launchGallery = {
            try {
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            } catch (_: Exception) {
                try {
                    fallbackGetContentLauncher.launch("image/*")
                } catch (_: Exception) {
                    Toast.makeText(context, "Unable to open gallery on this device.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    )
}
