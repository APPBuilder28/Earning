package com.example.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.CabLedgerApp
import com.example.data.drive.DriveAuthState
import com.example.data.drive.GoogleDriveHelper
import com.example.data.export.ExportAndBackupManager
import java.io.File
import java.time.DayOfWeek
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class WeeklyBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? CabLedgerApp ?: return Result.failure()
        return runCatching {
            val zip = ExportAndBackupManager.buildBackupZip(applicationContext, app.repository)
            val authState = GoogleDriveHelper.requestAuthorization(applicationContext)
            if (authState is DriveAuthState.Authorized) {
                val upload = GoogleDriveHelper.uploadZipToFolder(
                    authState.accessToken,
                    GoogleDriveHelper.BACKUPS_FOLDER_NAME,
                    zip
                )
                if (upload.isSuccess) {
                    app.preferences.setLastBackup(
                        isoTimestamp = java.time.Instant.now().toString(),
                        location = "Google Drive (Auto)"
                    )
                    return Result.success()
                }
            }
            // Keep local snapshot in internal storage if Drive auth needs interactive renewal
            val localDir = File(applicationContext.filesDir, "auto_backups").apply { mkdirs() }
            val dest = File(localDir, zip.name)
            zip.copyTo(dest, overwrite = true)
            // Keep only latest 4 local auto-backups
            localDir.listFiles()
                ?.sortedByDescending { it.lastModified() }
                ?.drop(4)
                ?.forEach { it.delete() }
            app.preferences.setLastBackup(
                isoTimestamp = java.time.Instant.now().toString(),
                location = "Local Device (Auto)"
            )
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "cabledger_weekly_auto_backup"

        fun schedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }

            // Aim for Sunday 23:30 local time after the Mon–Sun week wraps up
            val now = ZonedDateTime.now()
            var nextSunday = now.withHour(23).withMinute(30).withSecond(0).withNano(0)
            while (nextSunday.dayOfWeek != DayOfWeek.SUNDAY || !nextSunday.isAfter(now)) {
                nextSunday = nextSunday.plusDays(1)
            }
            val initialDelayMinutes = Duration.between(now, nextSunday).toMinutes().coerceAtLeast(15)

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED) // Wi-Fi only
                .setRequiresCharging(true)
                .build()

            val request = PeriodicWorkRequestBuilder<WeeklyBackupWorker>(7, TimeUnit.DAYS)
                .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()

            wm.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
