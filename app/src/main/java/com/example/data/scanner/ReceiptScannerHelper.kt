package com.example.data.scanner

import android.app.Activity
import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.regex.Pattern
import kotlin.coroutines.resume

data class OcrReceiptSuggestion(
    val suggestedAmountGbp: Double? = null,
    val suggestedPricePerLitre: Double? = null
)

object ReceiptScannerHelper {

    fun buildScannerOptions(): GmsDocumentScannerOptions {
        return GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(5)
            .setResultFormats(
                GmsDocumentScannerOptions.RESULT_FORMAT_PDF,
                GmsDocumentScannerOptions.RESULT_FORMAT_JPEG
            )
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
    }

    fun getScannerClient(context: Context) =
        GmsDocumentScanning.getClient(buildScannerOptions())

    fun startScanIntent(
        activity: Activity,
        onIntentReady: (android.content.IntentSender) -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        runCatching {
            val client = getScannerClient(activity)
            client.getStartScanIntent(activity)
                .addOnSuccessListener { intentSender ->
                    onIntentReady(intentSender)
                }
                .addOnFailureListener { error ->
                    onUnavailable(error.message ?: "ML Kit Document Scanner unavailable on this device.")
                }
        }.onFailure { error ->
            onUnavailable(error.message ?: "ML Kit Document Scanner unavailable.")
        }
    }

    /**
     * Strictly optional, non-blocking on-device OCR pre-fill for JPEG receipts.
     * Never blocks saving if OCR fails or cannot read values cleanly.
     */
    suspend fun extractSuggestionsFromImage(context: Context, imageFile: File): OcrReceiptSuggestion? {
        if (!imageFile.exists()) return null
        return runCatching {
            val inputImage = InputImage.fromFilePath(context, Uri.fromFile(imageFile))
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val text = suspendCancellableCoroutine<String?> { cont ->
                recognizer.process(inputImage)
                    .addOnSuccessListener { result -> cont.resume(result.text) }
                    .addOnFailureListener { cont.resume(null) }
            } ?: return@runCatching null

            recognizer.close()
            parseReceiptText(text)
        }.getOrNull()
    }

    private fun parseReceiptText(text: String): OcrReceiptSuggestion {
        // Match £12.34 or TOTAL 48.62
        val totalPattern = Pattern.compile("(?:TOTAL|AMOUNT|DUE|PAID|GBP|£)\\s*[:=]?\\s*£?\\s*(\\d{1,4}\\.\\d{2})", Pattern.CASE_INSENSITIVE)
        val totalMatcher = totalPattern.matcher(text)
        val totalCandidates = mutableListOf<Double>()
        while (totalMatcher.find()) {
            totalMatcher.group(1)?.toDoubleOrNull()?.let { value ->
                if (value in 0.50..999.99) totalCandidates.add(value)
            }
        }
        val suggestedTotal = totalCandidates.maxOrNull() ?: run {
            val fallback = Pattern.compile("£\\s*(\\d{1,4}\\.\\d{2})").matcher(text)
            val fallbackVals = mutableListOf<Double>()
            while (fallback.find()) {
                fallback.group(1)?.toDoubleOrNull()?.let { if (it in 0.50..999.99) fallbackVals.add(it) }
            }
            fallbackVals.maxOrNull()
        }

        // Match UK fuel price e.g. 138.9 or 1.389
        val pplPattern = Pattern.compile("(?:1[0-9]{2}\\.\\d{1}|1\\.[0-9]{3})")
        val pplMatcher = pplPattern.matcher(text)
        var suggestedPpl: Double? = null
        if (pplMatcher.find()) {
            val parsed = pplMatcher.group(0)?.toDoubleOrNull()
            if (parsed != null) {
                suggestedPpl = if (parsed > 10.0) parsed / 100.0 else parsed
            }
        }

        return OcrReceiptSuggestion(
            suggestedAmountGbp = suggestedTotal,
            suggestedPricePerLitre = suggestedPpl
        )
    }
}
