package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.ShiftBlockEntity
import com.example.data.local.ShiftEntity
import com.example.data.local.ShiftWithBlocks
import com.example.domain.DatePeriodHelper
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
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.FixedIndigo
import com.example.ui.theme.FixedIndigoDark
import com.example.ui.theme.TextSecondary
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShiftFormSheet(
    existing: ShiftWithBlocks?,
    defaultDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (ShiftEntity, List<ShiftBlockEntity>) -> Unit,
    onDelete: ((ShiftEntity) -> Unit)?
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var anchorDate by remember(existing) {
        mutableStateOf(existing?.shift?.anchorDate?.let { DatePeriodHelper.parseIsoDate(it) } ?: defaultDate)
    }
    var notes by remember(existing) { mutableStateOf(existing?.shift?.notes ?: "") }

    val blocks = remember(existing) {
        mutableStateListOf<ShiftBlockDraft>().apply {
            if (existing != null && existing.blocks.isNotEmpty()) {
                existing.blocks.sortedBy { it.startEpochMs }.forEach { b ->
                    add(
                        ShiftBlockDraft(
                            startTime = DatePeriodHelper.epochToLocalTime(b.startEpochMs),
                            endTime = DatePeriodHelper.epochToLocalTime(b.endEpochMs),
                            breakMinutes = b.breakMinutes
                        )
                    )
                }
            } else {
                add(ShiftBlockDraft(LocalTime.of(16, 0), LocalTime.of(23, 30), 0))
            }
        }
    }

    val totalMinutes = blocks.sumOf { it.netMinutes() }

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
                    text = if (existing == null) "Add Shift" else "Edit Shift",
                    style = MaterialTheme.typography.titleLarge
                )
                if (existing != null && onDelete != null) {
                    IconButton(onClick = { onDelete(existing.shift) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete shift", tint = ExpenseCoral)
                    }
                }
            }

            UkDateField(
                label = "Anchor Date (date shift started)",
                date = anchorDate,
                onDateSelected = { anchorDate = it }
            )

            Text(
                text = "Overnight shifts (including Sun night → Mon morning) stay anchored to the date they started to match that night's earnings.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            blocks.forEachIndexed { index, block ->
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
                                        text = "+1 day (overnight)",
                                        color = AmberEarnings,
                                        containerColor = AmberEarningsDark,
                                        icon = Icons.Filled.NightsStay
                                    )
                                }
                            }
                            if (index > 0) {
                                IconButton(
                                    onClick = { blocks.removeAt(index) }
                                ) {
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Time24Field(
                                label = "Start (HH:mm)",
                                time = block.startTime,
                                onTimeSelected = { blocks[index] = block.copy(startTime = it) },
                                modifier = Modifier.weight(1f)
                            )
                            Time24Field(
                                label = "End (HH:mm)",
                                time = block.endTime,
                                onTimeSelected = { blocks[index] = block.copy(endTime = it) },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = if (block.breakMinutes == 0) "" else block.breakMinutes.toString(),
                                onValueChange = { raw ->
                                    val mins = raw.filter { it.isDigit() }.toIntOrNull() ?: 0
                                    blocks[index] = block.copy(breakMinutes = mins.coerceIn(0, 600))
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
                    val lastEnd = blocks.lastOrNull()?.endTime ?: LocalTime.of(12, 0)
                    val nextStart = lastEnd.plusHours(1)
                    blocks.add(ShiftBlockDraft(nextStart, nextStart.plusHours(4), 0))
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_split_shift_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("+ Add Split Shift")
            }

            // Live Total Preview
            Surface(
                color = FixedIndigoDark,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (blocks.size > 1) "Total across ${blocks.size} blocks" else "Shift Total",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${DatePeriodHelper.formatDuration(totalMinutes)} total",
                        style = MaterialTheme.typography.titleLarge,
                        color = FixedIndigo,
                        modifier = Modifier.testTag("shift_live_total_preview")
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

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = {
                    val entities = blocks.map { b ->
                        val startEpoch = DatePeriodHelper.toEpochMs(anchorDate, b.startTime)
                        val endDate = if (b.isOvernight) anchorDate.plusDays(1) else anchorDate
                        val endEpoch = DatePeriodHelper.toEpochMs(endDate, b.endTime)
                        ShiftBlockEntity(
                            shiftId = existing?.shift?.id ?: 0L,
                            startEpochMs = startEpoch,
                            endEpochMs = endEpoch,
                            isOvernight = b.isOvernight,
                            breakMinutes = b.breakMinutes
                        )
                    }
                    onSave(
                        ShiftEntity(
                            id = existing?.shift?.id ?: 0L,
                            anchorDate = DatePeriodHelper.toIsoDate(anchorDate),
                            totalMinutes = totalMinutes,
                            notes = notes.trim()
                        ),
                        entities
                    )
                },
                enabled = totalMinutes > 0,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldProfit),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_shift_button")
            ) {
                Text(if (existing == null) "Save Shift" else "Update Shift")
            }
        }
    }
}
