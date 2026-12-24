package com.example.ui.sheets

import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.EarningsEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ShiftBlockEntity
import com.example.data.local.ShiftEntity
import com.example.domain.DatePeriodHelper
import com.example.domain.EarningSources
import com.example.domain.ExpenseCategories
import com.example.domain.ShiftBlockDraft
import com.example.ui.components.StatusBadge
import com.example.ui.components.Time24Field
import com.example.ui.components.UkDateField
import com.example.ui.theme.AmberEarnings
import com.example.ui.theme.AmberEarningsDark
import com.example.ui.theme.CockpitBorder
import com.example.ui.theme.CockpitElevated
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.EmeraldProfitDark
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.ExpenseCoralDark
import com.example.ui.theme.FixedIndigo
import com.example.ui.theme.FixedIndigoDark
import com.example.ui.theme.TextSecondary
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EarningsFormSheet(
    existing: EarningsEntity?,
    defaultDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (EarningsEntity, ShiftEntity?, List<ShiftBlockEntity>) -> Unit,
    onDelete: ((EarningsEntity) -> Unit)?
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var date by remember(existing) {
        mutableStateOf(existing?.let { DatePeriodHelper.parseIsoDate(it.date) } ?: defaultDate)
    }
    var amountText by remember(existing) {
        mutableStateOf(existing?.let { String.format(Locale.UK, "%.2f", it.amountGbp) } ?: "")
    }
    var milesText by remember(existing) {
        mutableStateOf(
            existing?.milesDriven?.takeIf { it > 0.0 }?.let {
                if (it % 1.0 == 0.0) it.toInt().toString() else String.format(Locale.UK, "%.1f", it)
            } ?: ""
        )
    }
    var source by remember(existing) { mutableStateOf(existing?.source ?: "Uber") }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }

    // Integrated shift section (expanded by default when logging new earnings)
    var includeShift by remember(existing) { mutableStateOf(existing == null) }
    var shiftNotes by remember(existing) { mutableStateOf("") }
    val shiftBlocks = remember(existing) {
        mutableStateListOf(ShiftBlockDraft(LocalTime.of(16, 0), LocalTime.of(23, 30), 0))
    }
    val totalShiftMinutes = shiftBlocks.sumOf { it.netMinutes() }
    val amountValue = amountText.toDoubleOrNull()
    val milesValue = milesText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existing == null) "Add Earnings & Shift" else "Edit Earnings",
                    style = MaterialTheme.typography.titleLarge
                )
                if (existing != null && onDelete != null) {
                    IconButton(onClick = { onDelete(existing) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete earnings", tint = ExpenseCoral)
                    }
                }
            }

            UkDateField(
                label = "Date (anchor date for earnings & shift)",
                date = date,
                onDateSelected = { date = it }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.replace(",", "") },
                    label = { Text("Amount Earned (£)") },
                    prefix = { Text("£ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("earnings_amount_input")
                )
                OutlinedTextField(
                    value = milesText,
                    onValueChange = { milesText = it.replace(",", "") },
                    label = { Text("Daily Miles") },
                    suffix = { Text("mi") },
                    placeholder = { Text("0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("earnings_daily_miles_input")
                )
            }
            if ((amountValue ?: 0.0) > 0.0 && milesValue > 0.0) {
                val earnedPerMile = (amountValue ?: 0.0) / milesValue
                Text(
                    text = "Earnings rate: ${DatePeriodHelper.formatGbp(earnedPerMile)}/mi",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldProfit
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Source", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EarningSources.ALL.forEach { option ->
                        FilterChip(
                            selected = source == option,
                            onClick = { source = option },
                            label = { Text(option) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberEarningsDark,
                                selectedLabelColor = AmberEarnings,
                                containerColor = CockpitElevated
                            )
                        )
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Earnings Notes (optional)") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Joined Shift Hours Section
            Surface(
                color = CockpitElevated,
                border = BorderStroke(1.dp, if (includeShift) FixedIndigo.copy(alpha = 0.45f) else CockpitBorder),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = FixedIndigo,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = if (existing == null) "Shift & Hours" else "Add Shift to This Date",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Split shifts & overnight +1 day rollover",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = includeShift,
                            onCheckedChange = { includeShift = it },
                            modifier = Modifier.testTag("earnings_include_shift_switch")
                        )
                    }

                    AnimatedVisibility(visible = includeShift) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Overnight shifts (including Sun night → Mon morning) stay anchored to the date selected above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )

                            shiftBlocks.forEachIndexed { index, block ->
                                Surface(
                                    color = CockpitSurface,
                                    border = BorderStroke(1.dp, CockpitBorder),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "Shift Block ${index + 1}",
                                                    style = MaterialTheme.typography.titleSmall
                                                )
                                                if (block.isOvernight) {
                                                    StatusBadge(
                                                        text = "+1 day",
                                                        color = AmberEarnings,
                                                        containerColor = AmberEarningsDark,
                                                        icon = Icons.Filled.NightsStay
                                                    )
                                                }
                                            }
                                            if (index > 0) {
                                                IconButton(onClick = { shiftBlocks.removeAt(index) }) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Delete,
                                                        contentDescription = "Remove shift block ${index + 1}",
                                                        tint = ExpenseCoral
                                                    )
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Time24Field(
                                                label = "Start (HH:mm)",
                                                time = block.startTime,
                                                onTimeSelected = { shiftBlocks[index] = block.copy(startTime = it) },
                                                modifier = Modifier.weight(1f)
                                            )
                                            Time24Field(
                                                label = "End (HH:mm)",
                                                time = block.endTime,
                                                onTimeSelected = { shiftBlocks[index] = block.copy(endTime = it) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedTextField(
                                                value = if (block.breakMinutes == 0) "" else block.breakMinutes.toString(),
                                                onValueChange = { raw ->
                                                    val mins = raw.filter { it.isDigit() }.toIntOrNull() ?: 0
                                                    shiftBlocks[index] = block.copy(breakMinutes = mins.coerceIn(0, 600))
                                                },
                                                label = { Text("Break (mins)") },
                                                placeholder = { Text("0") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                singleLine = true,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = DatePeriodHelper.formatDuration(block.netMinutes()),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = FixedIndigo
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    val lastEnd = shiftBlocks.lastOrNull()?.endTime ?: LocalTime.of(12, 0)
                                    val nextStart = lastEnd.plusHours(1)
                                    shiftBlocks.add(ShiftBlockDraft(nextStart, nextStart.plusHours(4), 0))
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("earnings_add_split_shift_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("+ Add Split Shift")
                            }

                            Surface(
                                color = FixedIndigoDark,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (shiftBlocks.size > 1) "Total (${shiftBlocks.size} blocks)" else "Shift Total",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "${DatePeriodHelper.formatDuration(totalShiftMinutes)} total",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = FixedIndigo
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = shiftNotes,
                                onValueChange = { shiftNotes = it },
                                label = { Text("Shift Notes (optional)") },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = {
                    val amt = amountValue ?: 0.0
                    if (amt > 0.0) {
                        val dateIso = DatePeriodHelper.toIsoDate(date)
                        val earning = EarningsEntity(
                            id = existing?.id ?: 0L,
                            date = dateIso,
                            amountGbp = amt,
                            source = source,
                            notes = notes.trim(),
                            milesDriven = milesValue
                        )
                        if (includeShift && totalShiftMinutes > 0) {
                            val blocks = shiftBlocks.map { b ->
                                val startEpoch = DatePeriodHelper.toEpochMs(date, b.startTime)
                                val endDate = if (b.isOvernight) date.plusDays(1) else date
                                val endEpoch = DatePeriodHelper.toEpochMs(endDate, b.endTime)
                                ShiftBlockEntity(
                                    shiftId = 0L,
                                    startEpochMs = startEpoch,
                                    endEpochMs = endEpoch,
                                    isOvernight = b.isOvernight,
                                    breakMinutes = b.breakMinutes
                                )
                            }
                            val shift = ShiftEntity(
                                anchorDate = dateIso,
                                totalMinutes = totalShiftMinutes,
                                notes = shiftNotes.trim().ifBlank { "$source shift" }
                            )
                            onSave(earning, shift, blocks)
                        } else {
                            onSave(earning, null, emptyList())
                        }
                    }
                },
                enabled = amountValue != null && amountValue > 0.0,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldProfit),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_earnings_button")
            ) {
                Text(
                    when {
                        existing != null && includeShift && totalShiftMinutes > 0 -> "Update Earnings + Save Shift"
                        existing != null -> "Update Earnings"
                        includeShift && totalShiftMinutes > 0 -> "Save Earnings & Shift"
                        else -> "Save Earnings"
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExpenseFormSheet(
    existing: ExpenseEntity?,
    defaultDate: LocalDate,
    onDismiss: () -> Unit,
    onPersistUri: suspend (Uri, String) -> Pair<String, String>?,
    onPreviewReceipt: (path: String, type: String) -> Unit,
    onSave: (ExpenseEntity) -> Unit,
    onDelete: ((ExpenseEntity) -> Unit)?
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var date by remember(existing) {
        mutableStateOf(existing?.let { DatePeriodHelper.parseIsoDate(it.date) } ?: defaultDate)
    }
    var amountText by remember(existing) {
        mutableStateOf(existing?.let { String.format(Locale.UK, "%.2f", it.amountGbp) } ?: "")
    }
    var category by remember(existing) {
        mutableStateOf(existing?.category ?: ExpenseCategories.CAR_WASH)
    }
    var isTaxDeductible by remember(existing) {
        mutableStateOf(existing?.isTaxDeductible ?: ExpenseCategories.defaultTaxDeductible(ExpenseCategories.CAR_WASH))
    }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var receiptPath by remember(existing) { mutableStateOf(existing?.receiptUri) }
    var receiptType by remember(existing) { mutableStateOf(existing?.receiptType) }
    val amountValue = amountText.toDoubleOrNull()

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existing == null) "Add Expense" else "Edit Expense",
                    style = MaterialTheme.typography.titleLarge
                )
                if (existing != null && onDelete != null) {
                    IconButton(onClick = { onDelete(existing) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete expense", tint = ExpenseCoral)
                    }
                }
            }

            UkDateField(
                label = "Date",
                date = date,
                onDateSelected = { date = it }
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.replace(",", "") },
                label = { Text("Amount (£)") },
                prefix = { Text("£ ") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_amount_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Category", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ExpenseCategories.ALL.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                category = cat
                                isTaxDeductible = ExpenseCategories.defaultTaxDeductible(cat)
                            },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ExpenseCoralDark,
                                selectedLabelColor = ExpenseCoral,
                                containerColor = CockpitElevated
                            )
                        )
                    }
                }
            }

            Surface(
                color = if (isTaxDeductible) EmeraldProfitDark else CockpitElevated,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tax-Deductible (HMRC)?",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Dashboard Pure Profit always deducts ALL expenses. This toggle separates HMRC-allowable items in exports.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = isTaxDeductible,
                        onCheckedChange = { isTaxDeductible = it },
                        modifier = Modifier.testTag("expense_tax_deductible_switch")
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            ReceiptAttachmentCard(
                receiptPath = receiptPath,
                receiptType = receiptType,
                onPersistUri = onPersistUri,
                onReceiptAttached = { path, type, suggestion ->
                    receiptPath = path
                    receiptType = type
                    if (amountText.isBlank() && suggestion?.suggestedAmountGbp != null) {
                        amountText = String.format(Locale.UK, "%.2f", suggestion.suggestedAmountGbp)
                        Toast.makeText(context, "OCR suggested £${amountText}", Toast.LENGTH_SHORT).show()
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
                    val amt = amountValue ?: 0.0
                    if (amt > 0.0) {
                        onSave(
                            ExpenseEntity(
                                id = existing?.id ?: 0L,
                                date = DatePeriodHelper.toIsoDate(date),
                                amountGbp = amt,
                                category = category,
                                isTaxDeductible = isTaxDeductible,
                                notes = notes.trim(),
                                receiptUri = receiptPath,
                                receiptType = receiptType
                            )
                        )
                    }
                },
                enabled = amountValue != null && amountValue > 0.0,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldProfit),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_expense_button")
            ) {
                Text(if (existing == null) "Save Expense" else "Update Expense")
            }
        }
    }
}
