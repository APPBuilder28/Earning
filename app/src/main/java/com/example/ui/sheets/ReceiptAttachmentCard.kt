package com.example.ui.sheets

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.scanner.OcrReceiptSuggestion
import com.example.data.scanner.ReceiptScannerHelper
import com.example.ui.theme.CockpitBorder
import com.example.ui.theme.CockpitElevated
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.EmeraldProfitDark
import com.example.ui.theme.TextSecondary
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Reusable receipt scanning & attachment section powered by ML Kit Document Scanner
 * (SCANNER_MODE_FULL with gallery import), direct system Camera capture (zero-permission
 * TakePicture intent), zero-permission Photo Picker, and PDF file attachment.
 */
@Composable
fun ReceiptAttachmentCard(
    receiptPath: String?,
    receiptType: String?,
    onPersistUri: suspend (Uri, String) -> Pair<String, String>?,
    onReceiptAttached: (path: String, type: String, ocr: OcrReceiptSuggestion?) -> Unit,
    onReceiptRemoved: () -> Unit,
    onPreviewReceipt: (path: String, type: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val scannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(activityResult.data)
            val pdfUri = scanResult?.pdf?.uri
            val jpegUri = scanResult?.pages?.firstOrNull()?.imageUri
            if (pdfUri != null) {
                scope.launch {
                    val saved = onPersistUri(pdfUri, "PDF")
                    // Run optional OCR on first JPEG page if available (non-blocking)
                    var suggestion: OcrReceiptSuggestion? = null
                    if (jpegUri != null) {
                        val tempJpeg = onPersistUri(jpegUri, "JPEG")
                        if (tempJpeg != null) {
                            suggestion = ReceiptScannerHelper.extractSuggestionsFromImage(context, File(tempJpeg.first))
                            File(tempJpeg.first).delete() // Keep primary PDF only
                        }
                    }
                    if (saved != null) {
                        onReceiptAttached(saved.first, saved.second, suggestion)
                    }
                }
            } else if (jpegUri != null) {
                scope.launch {
                    val saved = onPersistUri(jpegUri, "JPEG")
                    if (saved != null) {
                        val suggestion = ReceiptScannerHelper.extractSuggestionsFromImage(context, File(saved.first))
                        onReceiptAttached(saved.first, saved.second, suggestion)
                    }
                }
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        val uri = pendingCameraUri
        pendingCameraFile = null
        pendingCameraUri = null
        if (success && uri != null && file != null && file.exists()) {
            scope.launch {
                val saved = onPersistUri(uri, "JPEG")
                file.delete()
                if (saved != null) {
                    val suggestion = ReceiptScannerHelper.extractSuggestionsFromImage(context, File(saved.first))
                    onReceiptAttached(saved.first, saved.second, suggestion)
                } else {
                    Toast.makeText(context, "Could not save captured photo.", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            file?.delete()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = onPersistUri(uri, "JPEG")
                if (saved != null) {
                    val suggestion = ReceiptScannerHelper.extractSuggestionsFromImage(context, File(saved.first))
                    onReceiptAttached(saved.first, saved.second, suggestion)
                }
            }
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = onPersistUri(uri, "PDF")
                if (saved != null) {
                    onReceiptAttached(saved.first, saved.second, null)
                }
            }
        }
    }

    fun launchCameraFallback() {
        runCatching {
            val captureDir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val tempFile = File(captureDir, "receipt_${UUID.randomUUID().toString().take(8)}.jpg")
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempFile
            )
            pendingCameraFile = tempFile
            pendingCameraUri = contentUri
            takePictureLauncher.launch(contentUri)
        }.onFailure {
            pendingCameraFile?.delete()
            pendingCameraFile = null
            pendingCameraUri = null
            Toast.makeText(
                context,
                "Camera unavailable — opening gallery instead",
                Toast.LENGTH_SHORT
            ).show()
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    Surface(
        color = CockpitElevated,
        border = BorderStroke(1.dp, CockpitBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Receipt Scan (Optional)",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Scan / Photo / PDF",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldProfit
                )
            }

            if (!receiptPath.isNullOrBlank()) {
                Surface(
                    color = EmeraldProfitDark,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPreviewReceipt(receiptPath, receiptType ?: "PDF") }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Description,
                            contentDescription = null,
                            tint = EmeraldProfit,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Receipt attached (${receiptType ?: "PDF"})",
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldProfit
                            )
                            Text(
                                text = "Tap to preview full-screen",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        IconButton(onClick = onReceiptRemoved) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remove receipt",
                                tint = TextSecondary
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val activity = context.findActivity()
                        if (activity != null) {
                            ReceiptScannerHelper.startScanIntent(
                                activity = activity,
                                onIntentReady = { sender ->
                                    runCatching {
                                        scannerLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                    }.onFailure {
                                        Toast.makeText(
                                            context,
                                            "Scanner unavailable — opening camera",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        launchCameraFallback()
                                    }
                                },
                                onUnavailable = {
                                    Toast.makeText(
                                        context,
                                        "Scanner unavailable — opening camera",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    launchCameraFallback()
                                }
                            )
                        } else {
                            launchCameraFallback()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldProfit),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("scan_receipt_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DocumentScanner,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scan Receipt")
                }

                OutlinedButton(
                    onClick = { launchCameraFallback() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("camera_receipt_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Camera")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gallery_receipt_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Gallery")
                }

                OutlinedButton(
                    onClick = {
                        pdfPickerLauncher.launch(arrayOf("application/pdf"))
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("attach_pdf_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AttachFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("PDF")
                }
            }

            Text(
                text = "Uses ML Kit Document Scanner to auto-crop and clean receipts, or opens your camera directly if Play Services scanner isn't available.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}
