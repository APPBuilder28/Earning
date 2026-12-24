package com.example.ui.sheets

import android.app.Activity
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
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

/**
 * Reusable receipt scanning & attachment section powered by ML Kit Document Scanner
 * (SCANNER_MODE_FULL with gallery import) with zero-permission Photo Picker & PDF file fallback.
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
                    text = "ML Kit PDF / JPEG",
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
                        val activity = context as? Activity
                        if (activity != null) {
                            ReceiptScannerHelper.startScanIntent(
                                activity = activity,
                                onIntentReady = { sender ->
                                    scannerLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                },
                                onUnavailable = { msg ->
                                    Toast.makeText(
                                        context,
                                        "Scanner unavailable — choose a photo instead",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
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
                    onClick = {
                        pdfPickerLauncher.launch(arrayOf("application/pdf"))
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("attach_pdf_button")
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
                text = "Uses ML Kit Document Scanner to auto-crop, straighten, and clean shadows. Falls back to Photo Picker or PDF if Play Services is unavailable.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}
