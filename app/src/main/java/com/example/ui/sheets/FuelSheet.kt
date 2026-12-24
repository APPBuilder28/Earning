package com.example.ui.sheets

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.FuelFillupEntity
import com.example.domain.Calculations
import com.example.domain.DatePeriodHelper
import com.example.ui.components.UkDateField
import com.example.ui.theme.CockpitElevated
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.FuelCyan
import com.example.ui.theme.FuelCyanDark
import com.example.ui.theme.TextSecondary
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FuelFormSheet(
    existing: FuelFillupEntity?,
    defaultDate: LocalDate,
    onDismiss: () -> Unit,
    onPersistUri: suspend (Uri, String) -> Pair<String, String>?,
    onPreviewReceipt: (path: String, type: String) -> Unit,
    onSave: (FuelFillupEntity) -> Unit,
    onDelete: ((FuelFillupEntity) -> Unit)?
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var date by remember(existing) {
        mutableStateOf(existing?.let { DatePeriodHelper.parseIsoDate(it.date) } ?: defaultDate)
    }
    var totalSpentText by remember(existing) {
        mutableStateOf(existing?.let { String.format(Locale.UK, "%.2f", it.totalGbp) } ?: "")
    }
    var isPencePerLitre by remember { mutableStateOf(false) }
    var priceText by remember(existing) {
        mutableStateOf(existing?.let { String.format(Locale.UK, "%.3f", it.pricePerLitreGbp) } ?: "")
    }
    var rangeBeforeText by remember(existing) {
        mutableStateOf(existing?.rangeBeforeMi?.toInt()?.toString() ?: "")
    }
    var rangeAfterText by remember(existing) {
        mutableStateOf(existing?.rangeAfterMi?.toInt()?.toString() ?: "")
    }
    var odometerText by remember(existing) {
        mutableStateOf(existing?.odometerMi?.toInt()?.toString() ?: "")
    }
    var receiptPath by remember(existing) { mutableStateOf(existing?.receiptUri) }
    var receiptType by remember(existing) { mutableStateOf(existing?.receiptType) }

    val totalSpent = totalSpentText.toDoubleOrNull()
    val priceGbp = Calculations.normalizeFuelPriceToGbp(priceText, isPencePerLitre)
    val rangeBefore = rangeBeforeText.toDoubleOrNull()
    val rangeAfter = rangeAfterText.toDoubleOrNull()
    val preview = Calculations.calculateFuelPreview(totalSpent, priceGbp, rangeBefore, rangeAfter)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CockpitSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existing == null) "Add Fuel Fill-Up" else "Edit Fuel Fill-Up",
                    style = MaterialTheme.typography.titleLarge
                )
                if (existing != null && onDelete != null) {
                    IconButton(onClick = { onDelete(existing) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete fuel fill-up", tint = ExpenseCoral)
                    }
                }
            }

            UkDateField(
                label = "Date",
                date = date,
                onDateSelected = { date = it }
            )

            OutlinedTextField(
                value = totalSpentText,
                onValueChange = { totalSpentText = it.replace(",", "") },
                label = { Text("Total Spent (£)") },
                prefix = { Text("£ ") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fuel_total_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.replace(",", "") },
                    label = { Text(if (isPencePerLitre) "Price per Litre (p/L)" else "Price per Litre (£/L)") },
                    placeholder = { Text(if (isPencePerLitre) "e.g. 138.9" else "e.g. 1.389") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("fuel_price_input")
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    FilterChip(
                        selected = !isPencePerLitre,
                        onClick = {
                            if (isPencePerLitre) {
                                priceText.toDoubleOrNull()?.let {
                                    priceText = String.format(Locale.UK, "%.3f", it / 100.0)
                                }
                                isPencePerLitre = false
                            }
                        },
                        label = { Text("£/L") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = FuelCyanDark,
                            selectedLabelColor = FuelCyan,
                            containerColor = CockpitElevated
                        )
                    )
                    FilterChip(
                        selected = isPencePerLitre,
                        onClick = {
                            if (!isPencePerLitre) {
                                priceText.toDoubleOrNull()?.let {
                                    priceText = String.format(Locale.UK, "%.1f", it * 100.0)
                                }
                                isPencePerLitre = true
                            }
                        },
                        label = { Text("p/L") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = FuelCyanDark,
                            selectedLabelColor = FuelCyan,
                            containerColor = CockpitElevated
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = rangeBeforeText,
                    onValueChange = { rangeBeforeText = it.replace(",", "") },
                    label = { Text("Range Before (mi)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("fuel_range_before_input")
                )
                OutlinedTextField(
                    value = rangeAfterText,
                    onValueChange = { rangeAfterText = it.replace(",", "") },
                    label = { Text("Range After (mi)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("fuel_range_after_input")
                )
            }

            OutlinedTextField(
                value = odometerText,
                onValueChange = { odometerText = it.replace(",", "") },
                label = { Text("Odometer Reading (miles, optional)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Live Auto-Calculated Preview Card
            Surface(
                color = FuelCyanDark.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, FuelCyan.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Live Tank Range Preview",
                        style = MaterialTheme.typography.titleSmall,
                        color = FuelCyan
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PreviewStat(
                            label = "Litres Added",
                            value = preview?.let { String.format(Locale.UK, "%.2f L", it.litresAdded) } ?: "—"
                        )
                        PreviewStat(
                            label = "Miles Gained",
                            value = preview?.takeIf { it.milesGained > 0 }?.let { String.format(Locale.UK, "%.0f mi", it.milesGained) } ?: "—"
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PreviewStat(
                            label = "Cost per Mile",
                            value = DatePeriodHelper.formatPencePerMile(preview?.costPerMilePence)
                        )
                        PreviewStat(
                            label = "Miles per Litre",
                            value = preview?.milesPerLitre?.let { String.format(Locale.UK, "%.2f mi/L", it) } ?: "—"
                        )
                    }
                }
            }

            ReceiptAttachmentCard(
                receiptPath = receiptPath,
                receiptType = receiptType,
                onPersistUri = onPersistUri,
                onReceiptAttached = { path, type, suggestion ->
                    receiptPath = path
                    receiptType = type
                    if (totalSpentText.isBlank() && suggestion?.suggestedAmountGbp != null) {
                        totalSpentText = String.format(Locale.UK, "%.2f", suggestion.suggestedAmountGbp)
                    }
                    if (priceText.isBlank() && suggestion?.suggestedPricePerLitre != null) {
                        priceText = if (isPencePerLitre) {
                            String.format(Locale.UK, "%.1f", suggestion.suggestedPricePerLitre * 100.0)
                        } else {
                            String.format(Locale.UK, "%.3f", suggestion.suggestedPricePerLitre)
                        }
                    }
                    if (suggestion?.suggestedAmountGbp != null || suggestion?.suggestedPricePerLitre != null) {
                        Toast.makeText(context, "OCR pre-filled receipt values", Toast.LENGTH_SHORT).show()
                    }
                },
                onReceiptRemoved = {
                    receiptPath = null
                    receiptType = null
                },
                onPreviewReceipt = onPreviewReceipt
            )

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = {
                    if (preview != null && totalSpent != null && priceGbp != null) {
                        onSave(
                            FuelFillupEntity(
                                id = existing?.id ?: 0L,
                                date = DatePeriodHelper.toIsoDate(date),
                                totalGbp = totalSpent,
                                pricePerLitreGbp = priceGbp,
                                litresAdded = preview.litresAdded,
                                rangeBeforeMi = rangeBefore ?: 0.0,
                                rangeAfterMi = rangeAfter ?: 0.0,
                                milesGained = preview.milesGained,
                                odometerMi = odometerText.toDoubleOrNull(),
                                receiptUri = receiptPath,
                                receiptType = receiptType
                            )
                        )
                    }
                },
                enabled = preview != null,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldProfit),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_fuel_button")
            ) {
                Text(if (existing == null) "Save Fuel Fill-Up" else "Update Fuel Fill-Up")
            }
        }
    }
}

@Composable
private fun PreviewStat(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
