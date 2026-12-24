package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.drive.DriveAuthState
import com.example.data.drive.GoogleDriveHelper
import com.example.data.export.ExportAndBackupManager
import com.example.data.export.ExportOptions
import com.example.data.export.ExportPreviewStats
import com.example.data.repository.CabLedgerRepository
import com.example.domain.DatePeriodHelper
import com.example.domain.DateRange
import com.example.ui.components.UkDateField
import com.example.ui.theme.CockpitBorder
import com.example.ui.theme.CockpitElevated
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.EmeraldProfitDark
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.ExpenseCoralDark
import com.example.ui.theme.FuelCyan
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.YearMonth

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsExportScreen(
    repository: CabLedgerRepository,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { DatePeriodHelper.today() }

    var startDate by remember { mutableStateOf(DatePeriodHelper.weekStartMonday(today)) }
    var endDate by remember { mutableStateOf(DatePeriodHelper.weekEndSunday(today)) }
    var options by remember { mutableStateOf(ExportOptions()) }
    var stats by remember { mutableStateOf(ExportPreviewStats()) }
    var isWorking by remember { mutableStateOf(false) }
    var pendingZipForSaf by remember { mutableStateOf<File?>(null) }
    var pendingZipForDrive by remember { mutableStateOf<File?>(null) }

    val rangeValid = !startDate.isAfter(endDate)

    LaunchedEffect(startDate, endDate, options) {
        if (rangeValid) {
            stats = ExportAndBackupManager.computeExportStats(
                repo = repository,
                range = DateRange(startDate, endDate),
                options = options
            )
        }
    }

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val file = pendingZipForSaf
        pendingZipForSaf = null
        if (uri != null && file != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            file.inputStream().use { it.copyTo(out) }
                        }
                    }
                }.onSuccess {
                    Toast.makeText(context, "Report ZIP saved!", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "Save failed: ${it.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        val file = pendingZipForDrive
        pendingZipForDrive = null
        if (res.resultCode == android.app.Activity.RESULT_OK && file != null) {
            scope.launch {
                isWorking = true
                when (val auth = GoogleDriveHelper.requestAuthorization(context)) {
                    is DriveAuthState.Authorized -> {
                        val up = GoogleDriveHelper.uploadZipToFolder(
                            auth.accessToken,
                            GoogleDriveHelper.EXPORTS_FOLDER_NAME,
                            file
                        )
                        if (up.isSuccess) {
                            Toast.makeText(context, "Uploaded to PHV Tracker Exports/", Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(context, "Upload failed: ${up.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                    is DriveAuthState.Error -> Toast.makeText(context, auth.message, Toast.LENGTH_LONG).show()
                    is DriveAuthState.NeedsResolution -> Toast.makeText(context, "Permission still required for Drive upload.", Toast.LENGTH_SHORT).show()
                }
                isWorking = false
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Export / Download Range",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Generate HMRC-ready CSVs + scanned receipts bundle (.zip)",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Quick Presets
        item {
            Surface(
                color = CockpitSurface,
                border = BorderStroke(1.dp, CockpitBorder),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Quick Presets", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PresetChip("This Week (Mon–Sun)") {
                            startDate = DatePeriodHelper.weekStartMonday(today)
                            endDate = DatePeriodHelper.weekEndSunday(today)
                        }
                        PresetChip("Last Week (Mon–Sun)") {
                            val lastMon = DatePeriodHelper.weekStartMonday(today).minusWeeks(1)
                            startDate = lastMon
                            endDate = lastMon.plusDays(6)
                        }
                        PresetChip("This Month") {
                            val ym = YearMonth.from(today)
                            startDate = ym.atDay(1)
                            endDate = ym.atEndOfMonth()
                        }
                        PresetChip("UK Tax Year (6 Apr – 5 Apr)") {
                            val taxRange = DatePeriodHelper.currentUkTaxYearRange(today)
                            startDate = taxRange.start
                            endDate = taxRange.end
                        }
                    }
                }
            }
        }

        // Start & End Date Pickers
        item {
            Surface(
                color = CockpitSurface,
                border = BorderStroke(1.dp, CockpitBorder),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Date Range", style = MaterialTheme.typography.titleSmall)
                    UkDateField(
                        label = "From (Start Date)",
                        date = startDate,
                        onDateSelected = { startDate = it }
                    )
                    UkDateField(
                        label = "To (End Date)",
                        date = endDate,
                        onDateSelected = { endDate = it }
                    )
                    if (!rangeValid) {
                        Surface(
                            color = ExpenseCoralDark,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = ExpenseCoral, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Start Date must be on or before End Date.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ExpenseCoral
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live Preview Counts & Totals
        if (rangeValid) {
            item {
                Surface(
                    color = EmeraldProfitDark,
                    border = BorderStroke(1.dp, EmeraldProfit.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Matching Records Preview", style = MaterialTheme.typography.titleSmall, color = EmeraldProfit)
                            Text(
                                text = DatePeriodHelper.formatGbp(stats.pureProfitGbp),
                                style = MaterialTheme.typography.titleLarge,
                                color = EmeraldProfit
                            )
                        }
                        Text(
                            text = "${stats.earningsCount} earnings • ${stats.shiftsCount} shifts • ${stats.fuelCount} fuel • ${stats.expensesCount} expenses • ${stats.receiptsCount} receipts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Gross ${DatePeriodHelper.formatGbp(stats.grossEarnedGbp)} • Fuel ${DatePeriodHelper.formatGbp(stats.fuelCostGbp)} (${DatePeriodHelper.formatPencePerMile(stats.avgPencePerMile)}) • Fixed ${DatePeriodHelper.formatGbp(stats.fixedRentalGbp + stats.fixedInsuranceGbp)} • Variable ${DatePeriodHelper.formatGbp(stats.variableExpensesGbp)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Tax Filter Toggle
        item {
            Surface(
                color = CockpitSurface,
                border = BorderStroke(1.dp, CockpitBorder),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Tax Filter", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !options.hmrcAllowableOnly,
                            onClick = { options = options.copy(hmrcAllowableOnly = false) },
                            label = { Text("All Entries") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldProfitDark,
                                selectedLabelColor = EmeraldProfit,
                                containerColor = CockpitElevated
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = options.hmrcAllowableOnly,
                            onClick = { options = options.copy(hmrcAllowableOnly = true) },
                            label = { Text("HMRC-Allowable Only") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldProfitDark,
                                selectedLabelColor = EmeraldProfit,
                                containerColor = CockpitElevated
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Include Toggles
        item {
            Surface(
                color = CockpitSurface,
                border = BorderStroke(1.dp, CockpitBorder),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text("Include in Bundle (.zip)", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(6.dp))
                    IncludeToggleRow("Earnings (earnings.csv)", options.includeEarnings) {
                        options = options.copy(includeEarnings = it)
                    }
                    IncludeToggleRow("Shifts & Blocks (shifts.csv)", options.includeShifts) {
                        options = options.copy(includeShifts = it)
                    }
                    IncludeToggleRow("Fuel Fill-Ups (fuel_fillups.csv)", options.includeFuel) {
                        options = options.copy(includeFuel = it)
                    }
                    IncludeToggleRow("Expenses (expenses.csv)", options.includeExpenses) {
                        options = options.copy(includeExpenses = it)
                    }
                    IncludeToggleRow("Recurring Rental & Insurance (prorated)", options.includeRecurring) {
                        options = options.copy(includeRecurring = it)
                    }
                    IncludeToggleRow("Scanned Receipts (receipts/ folder)", options.includeReceipts) {
                        options = options.copy(includeReceipts = it)
                    }
                }
            }
        }

        // Export Action Buttons
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        scope.launch {
                            isWorking = true
                            runCatching {
                                ExportAndBackupManager.buildReportZip(
                                    context,
                                    repository,
                                    DateRange(startDate, endDate),
                                    options
                                )
                            }.onSuccess { zip ->
                                pendingZipForSaf = zip
                                createDocLauncher.launch(zip.name)
                            }.onFailure {
                                Toast.makeText(context, "Export failed: ${it.message}", Toast.LENGTH_LONG).show()
                            }
                            isWorking = false
                        }
                    },
                    enabled = rangeValid && !isWorking,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldProfit),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("export_save_zip_button")
                ) {
                    if (isWorking) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save ZIP Bundle (Device / SAF)")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                isWorking = true
                                runCatching {
                                    ExportAndBackupManager.buildReportZip(
                                        context,
                                        repository,
                                        DateRange(startDate, endDate),
                                        options
                                    )
                                }.onSuccess { zip ->
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        zip
                                    )
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/zip"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_SUBJECT, "CabLedger Report ${zip.name}")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(share, "Share report bundle"))
                                }.onFailure {
                                    Toast.makeText(context, "Share failed: ${it.message}", Toast.LENGTH_LONG).show()
                                }
                                isWorking = false
                            }
                        },
                        enabled = rangeValid && !isWorking,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                isWorking = true
                                runCatching {
                                    val zip = ExportAndBackupManager.buildReportZip(
                                        context,
                                        repository,
                                        DateRange(startDate, endDate),
                                        options
                                    )
                                    when (val auth = GoogleDriveHelper.requestAuthorization(context)) {
                                        is DriveAuthState.Authorized -> {
                                            val up = GoogleDriveHelper.uploadZipToFolder(
                                                auth.accessToken,
                                                GoogleDriveHelper.EXPORTS_FOLDER_NAME,
                                                zip
                                            )
                                            if (up.isSuccess) {
                                                Toast.makeText(context, "Uploaded to PHV Tracker Exports/", Toast.LENGTH_LONG).show()
                                            } else {
                                                Toast.makeText(context, "Upload failed: ${up.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                        is DriveAuthState.NeedsResolution -> {
                                            pendingZipForDrive = zip
                                            driveAuthLauncher.launch(IntentSenderRequest.Builder(auth.intentSender).build())
                                        }
                                        is DriveAuthState.Error -> {
                                            Toast.makeText(context, "Drive unavailable: ${auth.message}", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }.onFailure {
                                    Toast.makeText(context, "Drive error: ${it.message}", Toast.LENGTH_LONG).show()
                                }
                                isWorking = false
                            }
                        },
                        enabled = rangeValid && !isWorking,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null, tint = FuelCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Drive")
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetChip(label: String, onClick: () -> Unit) {
    FilterChip(
        selected = false,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = CockpitElevated,
            labelColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

@Composable
private fun IncludeToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
