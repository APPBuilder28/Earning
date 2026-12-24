package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.export.ExportAndBackupManager
import kotlinx.coroutines.launch

/**
 * Reusable SAF backup import flow (ZIP archive containing manifest.json + DB + receipts/)
 * for drivers switching phones or restoring a saved backup.
 */
@Composable
fun ImportBackupButton(
    label: String = "Import Backup (.zip)",
    onCloseDatabase: () -> Unit,
    onDatabaseRestored: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "import_backup_button"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var isRestoring by remember { mutableStateOf(false) }

    val openZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingUri = uri
        }
    }

    OutlinedButton(
        onClick = {
            openZipLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
        },
        enabled = !isRestoring,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.testTag(testTag)
    ) {
        if (isRestoring) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
            Icon(
                imageVector = Icons.Filled.Restore,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(label)
        }
    }

    pendingUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingUri = null },
            title = { Text("Restore backup from file?") },
            text = {
                Text("This replaces your local data and receipts after validating manifest.json and checking database integrity. A rollback copy is kept automatically if anything fails.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingUri = null
                        scope.launch {
                            isRestoring = true
                            val result = runCatching {
                                context.contentResolver.openInputStream(uri)?.use { stream ->
                                    ExportAndBackupManager.restoreFromBackupStream(
                                        context = context,
                                        inputStream = stream,
                                        onCloseDatabase = onCloseDatabase,
                                        onDatabaseRestored = onDatabaseRestored
                                    )
                                } ?: Result.failure(IllegalStateException("Could not open selected file"))
                            }.getOrElse { Result.failure(it) }

                            result.onSuccess { info ->
                                Toast.makeText(
                                    context,
                                    "Imported ${info.earningsCount} earnings, ${info.shiftsCount} shifts, ${info.expensesCount} expenses!",
                                    Toast.LENGTH_LONG
                                ).show()
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    "Import failed safely: ${err.message}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                            isRestoring = false
                        }
                    }
                ) {
                    Text("Import")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUri = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
