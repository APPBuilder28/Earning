package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.drive.DriveAuthState
import com.example.data.drive.DriveBackupFile
import com.example.data.drive.GoogleDriveHelper
import com.example.data.export.ExportAndBackupManager
import com.example.data.local.PausedWeekEntity
import com.example.data.local.RecurringCostEntity
import com.example.data.prefs.AppPreferences
import com.example.data.repository.CabLedgerRepository
import com.example.domain.DatePeriodHelper
import com.example.domain.RecurringTypes
import com.example.ui.components.UkDateField
import com.example.ui.theme.CockpitBorder
import com.example.ui.theme.CockpitElevated
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.FixedIndigo
import com.example.ui.theme.FuelCyan
import com.example.ui.theme.TextSecondary
import com.example.work.WeeklyBackupWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.util.Locale

@Composable
fun SettingsScreen(
    recurringCosts: List<RecurringCostEntity>,
    pausedWeeks: List<PausedWeekEntity>,
    lastBackupIso: String?,
    lastBackupLocation: String?,
    autoBackupEnabled: Boolean,
    repository: CabLedgerRepository,
    preferences: AppPreferences,
    onSaveRecurringCost: (RecurringCostEntity) -> Unit,
    onToggleWeekPaused: (weekMondayIso: String, paused: Boolean) -> Unit,
    onCloseDatabase: () -> Unit,
    onDatabaseRestored: () -> Unit,
    onOpenReports: () -> Unit,
    onClearAllData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val rental = recurringCosts.firstOrNull { it.type == RecurringTypes.VEHICLE_RENTAL }
    val insurance = recurringCosts.firstOrNull { it.type == RecurringTypes.INSURANCE }

    var rentalAmountText by remember(rental?.id) {
        mutableStateOf(rental?.let { if (it.weeklyAmountGbp > 0) String.format(Locale.UK, "%.2f", it.weeklyAmountGbp) else "" } ?: "")
    }
    var insuranceAmountText by remember(insurance?.id) {
        mutableStateOf(insurance?.let { if (it.weeklyAmountGbp > 0) String.format(Locale.UK, "%.2f", it.weeklyAmountGbp) else "" } ?: "")
    }
    var startDate by remember(rental?.id, insurance?.id) {
        mutableStateOf(
            rental?.startDate?.let { DatePeriodHelper.parseIsoDate(it) }
                ?: DatePeriodHelper.weekStartMonday(DatePeriodHelper.today())
        )
    }
    var rentalDeductible by remember(rental?.id) { mutableStateOf(rental?.isTaxDeductible ?: true) }
    var insuranceDeductible by remember(insurance?.id) { mutableStateOf(insurance?.isTaxDeductible ?: true) }

    LaunchedEffect(rental, insurance) {
        if (rentalAmountText.isBlank() && (rental?.weeklyAmountGbp ?: 0.0) > 0.0) {
            rentalAmountText = String.format(Locale.UK, "%.2f", rental!!.weeklyAmountGbp)
        }
        if (insuranceAmountText.isBlank() && (insurance?.weeklyAmountGbp ?: 0.0) > 0.0) {
            insuranceAmountText = String.format(Locale.UK, "%.2f", insurance!!.weeklyAmountGbp)
        }
    }

    val currentMonday = remember { DatePeriodHelper.weekStartMonday(DatePeriodHelper.today()) }
    val currentMondayIso = remember(currentMonday) { DatePeriodHelper.toIsoDate(currentMonday) }
    val isThisWeekPaused = pausedWeeks.any { it.weekStartMonday == currentMondayIso }

    var isBusy by remember { mutableStateOf(false) }
    var pendingLocalBackupZip by remember { mutableStateOf<File?>(null) }
    var pendingDriveAction by remember { mutableStateOf<String?>(null) } // "BACKUP" | "LIST"
    var driveBackupList by remember { mutableStateOf<List<DriveBackupFile>?>(null) }
    var driveTokenForRestore by remember { mutableStateOf<String?>(null) }
    var confirmDriveRestore by remember { mutableStateOf<DriveBackupFile?>(null) }
    var pendingRestoreLocalUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val saveBackupSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val zip = pendingLocalBackupZip
        pendingLocalBackupZip = null
        if (uri != null && zip != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            zip.inputStream().use { it.copyTo(out) }
                        }
                    }
                    preferences.setLastBackup(Instant.now().toString(), "Local / SAF")
                }.onSuccess {
                    Toast.makeText(context, "Backup saved!", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "Save failed: ${it.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val openBackupSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreLocalUri = uri
        }
    }

    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        val action = pendingDriveAction
        pendingDriveAction = null
        if (res.resultCode == Activity.RESULT_OK && action != null) {
            scope.launch {
                isBusy = true
                when (val auth = GoogleDriveHelper.requestAuthorization(context)) {
                    is DriveAuthState.Authorized -> {
                        if (action == "BACKUP") {
                            val zip = ExportAndBackupManager.buildBackupZip(context, repository)
                            val up = GoogleDriveHelper.uploadZipToFolder(
                                auth.accessToken,
                                GoogleDriveHelper.BACKUPS_FOLDER_NAME,
                                zip
                            )
                            if (up.isSuccess) {
                                preferences.setLastBackup(Instant.now().toString(), "Google Drive")
                                Toast.makeText(context, "Backed up to PHV Tracker Backups/", Toast.LENGTH_LONG).show()
                            } else {
                                Toast.makeText(context, "Drive upload failed: ${up.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                            }
                        } else if (action == "LIST") {
                            val list = GoogleDriveHelper.listBackupFiles(auth.accessToken)
                            if (list.isSuccess) {
                                driveTokenForRestore = auth.accessToken
                                driveBackupList = list.getOrDefault(emptyList())
                            } else {
                                Toast.makeText(context, "List failed: ${list.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                    is DriveAuthState.Error -> Toast.makeText(context, auth.message, Toast.LENGTH_LONG).show()
                    is DriveAuthState.NeedsResolution -> Toast.makeText(context, "Drive authorization still needed.", Toast.LENGTH_SHORT).show()
                }
                isBusy = false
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
                    text = "Settings & Backup",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Fixed vehicle costs, HMRC rules, and offline/Drive backups",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Recurring Weekly Vehicle Rental & Insurance
        item {
            Surface(
                color = CockpitSurface,
                border = BorderStroke(1.dp, CockpitBorder),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = FixedIndigo)
                        Text("Recurring Weekly Vehicle Costs", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Prorated daily (÷7) across active days in Daily & Monthly views; charged directly in Weekly (Mon–Sun) view unless paused.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    OutlinedTextField(
                        value = rentalAmountText,
                        onValueChange = { rentalAmountText = it.replace(",", "") },
                        label = { Text("Weekly Vehicle Rental (£/week)") },
                        prefix = { Text("£ ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_rental_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rental Tax-Deductible (HMRC)", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = rentalDeductible, onCheckedChange = { rentalDeductible = it })
                    }

                    OutlinedTextField(
                        value = insuranceAmountText,
                        onValueChange = { insuranceAmountText = it.replace(",", "") },
                        label = { Text("Weekly Insurance (£/week)") },
                        prefix = { Text("£ ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_insurance_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Insurance Tax-Deductible (HMRC)", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = insuranceDeductible, onCheckedChange = { insuranceDeductible = it })
                    }

                    UkDateField(
                        label = "Active Start Date",
                        date = startDate,
                        onDateSelected = { startDate = it }
                    )

                    Surface(
                        color = CockpitElevated,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Pause / Skip Current Week", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Week of ${DatePeriodHelper.formatUkDate(currentMonday)} (holiday / garage)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = isThisWeekPaused,
                                onCheckedChange = { onToggleWeekPaused(currentMondayIso, it) },
                                modifier = Modifier.testTag("pause_current_week_switch")
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val rAmt = rentalAmountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                            val iAmt = insuranceAmountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                            val startIso = DatePeriodHelper.toIsoDate(startDate)
                            onSaveRecurringCost(
                                (rental ?: RecurringCostEntity(type = RecurringTypes.VEHICLE_RENTAL, weeklyAmountGbp = rAmt, startDate = startIso)).copy(
                                    weeklyAmountGbp = rAmt,
                                    startDate = startIso,
                                    isActive = true,
                                    isTaxDeductible = rentalDeductible
                                )
                            )
                            onSaveRecurringCost(
                                (insurance ?: RecurringCostEntity(type = RecurringTypes.INSURANCE, weeklyAmountGbp = iAmt, startDate = startIso)).copy(
                                    weeklyAmountGbp = iAmt,
                                    startDate = startIso,
                                    isActive = true,
                                    isTaxDeductible = insuranceDeductible
                                )
                            )
                            Toast.makeText(context, "Recurring weekly costs saved", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldProfit),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_recurring_costs_button")
                    ) {
                        Text("Save Vehicle Costs")
                    }
                }
            }
        }

        // Google Drive Backup & Restore
        item {
            Surface(
                color = CockpitSurface,
                border = BorderStroke(1.dp, CockpitBorder),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.CloudDone, contentDescription = null, tint = FuelCyan)
                        Text("Google Drive Backup", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = if (lastBackupIso != null) {
                            "Last backed up: ${lastBackupIso.take(16).replace("T", " ")} (${lastBackupLocation ?: "Saved"})"
                        } else {
                            "No backups recorded yet. Uses non-restricted drive.file scope in \"PHV Tracker Backups\"."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    isBusy = true
                                    when (val auth = GoogleDriveHelper.requestAuthorization(context)) {
                                        is DriveAuthState.Authorized -> {
                                            val zip = ExportAndBackupManager.buildBackupZip(context, repository)
                                            val up = GoogleDriveHelper.uploadZipToFolder(
                                                auth.accessToken,
                                                GoogleDriveHelper.BACKUPS_FOLDER_NAME,
                                                zip
                                            )
                                            if (up.isSuccess) {
                                                preferences.setLastBackup(Instant.now().toString(), "Google Drive")
                                                Toast.makeText(context, "Backed up to Google Drive!", Toast.LENGTH_LONG).show()
                                            } else {
                                                Toast.makeText(context, "Backup failed: ${up.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                        is DriveAuthState.NeedsResolution -> {
                                            pendingDriveAction = "BACKUP"
                                            driveAuthLauncher.launch(IntentSenderRequest.Builder(auth.intentSender).build())
                                        }
                                        is DriveAuthState.Error -> {
                                            Toast.makeText(context, auth.message, Toast.LENGTH_LONG).show()
                                        }
                                    }
                                    isBusy = false
                                }
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = FuelCyan),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Back Up Now")
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isBusy = true
                                    when (val auth = GoogleDriveHelper.requestAuthorization(context)) {
                                        is DriveAuthState.Authorized -> {
                                            val list = GoogleDriveHelper.listBackupFiles(auth.accessToken)
                                            if (list.isSuccess) {
                                                driveTokenForRestore = auth.accessToken
                                                driveBackupList = list.getOrDefault(emptyList())
                                            } else {
                                                Toast.makeText(context, "List failed: ${list.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                        is DriveAuthState.NeedsResolution -> {
                                            pendingDriveAction = "LIST"
                                            driveAuthLauncher.launch(IntentSenderRequest.Builder(auth.intentSender).build())
                                        }
                                        is DriveAuthState.Error -> {
                                            Toast.makeText(context, auth.message, Toast.LENGTH_LONG).show()
                                        }
                                    }
                                    isBusy = false
                                }
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Weekly Auto-Backup", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Sunday night on Wi-Fi while charging",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = autoBackupEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    preferences.setAutoBackupEnabled(enabled)
                                    WeeklyBackupWorker.schedule(context, enabled)
                                }
                            }
                        )
                    }
                }
            }
        }

        // Local / Any-Cloud Backup & Restore (SAF / Share Sheet)
        item {
            Surface(
                color = CockpitSurface,
                border = BorderStroke(1.dp, CockpitBorder),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.FolderZip, contentDescription = null, tint = EmeraldProfit)
                        Text("Local / Any-Cloud Backup (.zip)", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Switching phones? Save or import a full backup (.zip) with all earnings, shifts, fuel, expenses, receipts, and manifest.json via device storage, OneDrive, Dropbox, USB, or email.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    isBusy = true
                                    runCatching { ExportAndBackupManager.buildBackupZip(context, repository) }
                                        .onSuccess { zip ->
                                            pendingLocalBackupZip = zip
                                            saveBackupSafLauncher.launch(zip.name)
                                        }
                                        .onFailure {
                                            Toast.makeText(context, "Backup failed: ${it.message}", Toast.LENGTH_LONG).show()
                                        }
                                    isBusy = false
                                }
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldProfit),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save Backup")
                        }
                        OutlinedButton(
                            onClick = {
                                openBackupSafLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Import ZIP")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isBusy = true
                                    runCatching { ExportAndBackupManager.buildBackupZip(context, repository) }
                                        .onSuccess { zip ->
                                            val uri = FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                zip
                                            )
                                            val share = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/zip"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(share, "Share backup ZIP"))
                                        }
                                    isBusy = false
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share Backup")
                        }
                        OutlinedButton(
                            onClick = onOpenReports,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Export Range")
                        }
                    }
                }
            }
        }

        // Danger zone: Clear all data
        item {
            Surface(
                color = CockpitSurface,
                border = BorderStroke(1.dp, ExpenseCoral.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Reset Local Data", style = MaterialTheme.typography.titleSmall, color = ExpenseCoral)
                        Text(
                            text = "Clears all earnings, shifts, fuel, expenses & receipts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    TextButton(onClick = { showClearConfirm = true }) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = ExpenseCoral, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear", color = ExpenseCoral)
                    }
                }
            }
        }
    }

    // Drive Backups List Dialog
    driveBackupList?.let { backups ->
        AlertDialog(
            onDismissRequest = { driveBackupList = null },
            title = { Text("Restore from Google Drive") },
            text = {
                if (backups.isEmpty()) {
                    Text("No backups found in \"PHV Tracker Backups\" yet.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        backups.forEach { b ->
                            Surface(
                                color = CockpitElevated,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        driveBackupList = null
                                        confirmDriveRestore = b
                                    }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(b.name, style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        text = "${b.modifiedTime.take(16).replace("T", " ")} • ${b.sizeBytes / 1024} KB",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { driveBackupList = null }) { Text("Close") }
            }
        )
    }

    // Confirm Drive Restore
    confirmDriveRestore?.let { file ->
        AlertDialog(
            onDismissRequest = { confirmDriveRestore = null },
            title = { Text("Overwrite local data?") },
            text = {
                Text("Restoring ${file.name} will replace your current local database and receipts. A rollback copy is kept automatically if anything fails.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDriveRestore = null
                        val token = driveTokenForRestore ?: return@Button
                        scope.launch {
                            isBusy = true
                            val temp = File(context.cacheDir, "drive_restore.zip")
                            val dl = GoogleDriveHelper.downloadFile(token, file.id, temp)
                            if (dl.isSuccess) {
                                val res = temp.inputStream().use { stream ->
                                    ExportAndBackupManager.restoreFromBackupStream(
                                        context,
                                        stream,
                                        onCloseDatabase,
                                        onDatabaseRestored
                                    )
                                }
                                temp.delete()
                                res.onSuccess { info ->
                                    Toast.makeText(
                                        context,
                                        "Restored ${info.earningsCount} earnings, ${info.shiftsCount} shifts!",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, "Restore failed safely: ${err.message}", Toast.LENGTH_LONG).show()
                                }
                            } else {
                                Toast.makeText(context, "Download failed: ${dl.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                            }
                            isBusy = false
                        }
                    }
                ) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDriveRestore = null }) { Text("Cancel") }
            }
        )
    }

    // Confirm Local ZIP Restore
    pendingRestoreLocalUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreLocalUri = null },
            title = { Text("Restore from backup ZIP?") },
            text = {
                Text("Your current database and receipts will be replaced after validating manifest.json and integrity checks.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRestoreLocalUri = null
                        scope.launch {
                            isBusy = true
                            val res = runCatching {
                                context.contentResolver.openInputStream(uri)?.use { stream ->
                                    ExportAndBackupManager.restoreFromBackupStream(
                                        context,
                                        stream,
                                        onCloseDatabase,
                                        onDatabaseRestored
                                    )
                                } ?: Result.failure(IllegalStateException("Could not open selected file"))
                            }.getOrElse { Result.failure(it) }
                            res.onSuccess { info ->
                                Toast.makeText(
                                    context,
                                    "Restored ${info.earningsCount} earnings, ${info.shiftsCount} shifts!",
                                    Toast.LENGTH_LONG
                                ).show()
                            }.onFailure { err ->
                                Toast.makeText(context, "Restore failed safely: ${err.message}", Toast.LENGTH_LONG).show()
                            }
                            isBusy = false
                        }
                    }
                ) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreLocalUri = null }) { Text("Cancel") }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear all local data?") },
            text = { Text("This deletes all earnings, shifts, fuel logs, expenses, and receipt scans on this device.") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseCoral)
                ) { Text("Delete All") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
