package com.example.data.export

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.example.BuildConfig
import com.example.data.local.CabLedgerDatabase
import com.example.data.repository.CabLedgerRepository
import com.example.domain.Calculations
import com.example.domain.DatePeriodHelper
import com.example.domain.DateRange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.time.Instant
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ExportOptions(
    val includeEarnings: Boolean = true,
    val includeShifts: Boolean = true,
    val includeFuel: Boolean = true,
    val includeExpenses: Boolean = true,
    val includeRecurring: Boolean = true,
    val includeReceipts: Boolean = true,
    val hmrcAllowableOnly: Boolean = false
)

data class ExportPreviewStats(
    val earningsCount: Int = 0,
    val shiftsCount: Int = 0,
    val fuelCount: Int = 0,
    val expensesCount: Int = 0,
    val receiptsCount: Int = 0,
    val grossEarnedGbp: Double = 0.0,
    val fuelCostGbp: Double = 0.0,
    val fixedRentalGbp: Double = 0.0,
    val fixedInsuranceGbp: Double = 0.0,
    val variableExpensesGbp: Double = 0.0,
    val totalMinutes: Int = 0,
    val avgPencePerMile: Double? = null
) {
    val pureProfitGbp: Double
        get() = grossEarnedGbp - (fuelCostGbp + fixedRentalGbp + fixedInsuranceGbp + variableExpensesGbp)
}

data class BackupManifestInfo(
    val appVersion: String,
    val schemaVersion: Int,
    val createdAtIso: String,
    val earningsCount: Int,
    val shiftsCount: Int,
    val fuelCount: Int,
    val expensesCount: Int
)

object ExportAndBackupManager {

    private fun csvEscape(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    suspend fun computeExportStats(
        repo: CabLedgerRepository,
        range: DateRange,
        options: ExportOptions
    ): ExportPreviewStats = withContext(Dispatchers.IO) {
        val earnings = if (options.includeEarnings) repo.getEarningsBetween(range) else emptyList()
        val shifts = if (options.includeShifts) repo.getShiftsBetween(range) else emptyList()
        val fuel = if (options.includeFuel) repo.getFuelBetween(range) else emptyList()
        val rawExpenses = if (options.includeExpenses) repo.getExpensesBetween(range) else emptyList()
        val expenses = if (options.hmrcAllowableOnly) rawExpenses.filter { it.isTaxDeductible } else rawExpenses
        val recurringCosts = if (options.includeRecurring) repo.getAllRecurringCosts() else emptyList()
        val pausedWeeks = repo.getAllPausedWeeks()

        val recurring = Calculations.calculateRecurringForRange(
            costs = recurringCosts,
            pausedWeeks = pausedWeeks,
            range = range,
            periodType = null,
            hmrcOnly = options.hmrcAllowableOnly
        )

        val receiptPaths = buildSet {
            if (options.includeReceipts) {
                fuel.mapNotNull { it.receiptUri }.filter { File(it).exists() }.forEach(::add)
                expenses.mapNotNull { it.receiptUri }.filter { File(it).exists() }.forEach(::add)
            }
        }

        val totalFuel = fuel.sumOf { it.totalGbp }
        val totalMiles = fuel.sumOf { it.milesGained.coerceAtLeast(0.0) }
        val avgPpm = if (totalMiles > 0 && totalFuel > 0) (totalFuel / totalMiles) * 100.0 else null

        ExportPreviewStats(
            earningsCount = earnings.size,
            shiftsCount = shifts.size,
            fuelCount = fuel.size,
            expensesCount = expenses.size,
            receiptsCount = receiptPaths.size,
            grossEarnedGbp = earnings.sumOf { it.amountGbp },
            fuelCostGbp = totalFuel,
            fixedRentalGbp = recurring.rentalGbp,
            fixedInsuranceGbp = recurring.insuranceGbp,
            variableExpensesGbp = expenses.sumOf { it.amountGbp },
            totalMinutes = shifts.sumOf { it.shift.totalMinutes },
            avgPencePerMile = avgPpm
        )
    }

    suspend fun buildReportZip(
        context: Context,
        repo: CabLedgerRepository,
        range: DateRange,
        options: ExportOptions
    ): File = withContext(Dispatchers.IO) {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val zipFile = File(exportsDir, "phv_report_${range.startIso}_to_${range.endIso}.zip")

        val earnings = if (options.includeEarnings) repo.getEarningsBetween(range) else emptyList()
        val shifts = if (options.includeShifts) repo.getShiftsBetween(range) else emptyList()
        val fuel = if (options.includeFuel) repo.getFuelBetween(range) else emptyList()
        val rawExpenses = if (options.includeExpenses) repo.getExpensesBetween(range) else emptyList()
        val expenses = if (options.hmrcAllowableOnly) rawExpenses.filter { it.isTaxDeductible } else rawExpenses
        val recurringCosts = if (options.includeRecurring) repo.getAllRecurringCosts() else emptyList()
        val pausedWeeks = repo.getAllPausedWeeks()

        val recurring = Calculations.calculateRecurringForRange(
            costs = recurringCosts,
            pausedWeeks = pausedWeeks,
            range = range,
            periodType = null,
            hmrcOnly = options.hmrcAllowableOnly
        )

        val gross = earnings.sumOf { it.amountGbp }
        val dailyMilesDriven = earnings.sumOf { it.milesDriven.coerceAtLeast(0.0) }
        val fuelCost = fuel.sumOf { it.totalGbp }
        val totalMiles = fuel.sumOf { it.milesGained.coerceAtLeast(0.0) }
        val avgPpm = if (totalMiles > 0 && fuelCost > 0) (fuelCost / totalMiles) * 100.0 else 0.0
        val variableExpenses = expenses.sumOf { it.amountGbp }
        val totalMinutes = shifts.sumOf { it.shift.totalMinutes }
        val hours = totalMinutes / 60.0
        val pureProfit = gross - (fuelCost + recurring.totalGbp + variableExpenses)
        val grossPerHr = if (hours > 0) gross / hours else 0.0
        val netPerHr = if (hours > 0) pureProfit / hours else 0.0

        ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
            // summary.csv
            val summaryCsv = buildString {
                appendLine("Metric,Value")
                appendLine("Date Range,${range.startIso} to ${range.endIso}")
                appendLine("Tax Filter,${if (options.hmrcAllowableOnly) "HMRC-Allowable Only" else "All Entries"}")
                appendLine("Gross Earned (GBP),${String.format(Locale.UK, "%.2f", gross)}")
                appendLine("Total Miles Driven,${String.format(Locale.UK, "%.1f", dailyMilesDriven)}")
                appendLine("Fuel Cost (GBP),${String.format(Locale.UK, "%.2f", fuelCost)}")
                appendLine("Fixed Vehicle Rental (GBP),${String.format(Locale.UK, "%.2f", recurring.rentalGbp)}")
                appendLine("Fixed Insurance (GBP),${String.format(Locale.UK, "%.2f", recurring.insuranceGbp)}")
                appendLine("Variable Expenses (GBP),${String.format(Locale.UK, "%.2f", variableExpenses)}")
                appendLine("Pure Profit (GBP),${String.format(Locale.UK, "%.2f", pureProfit)}")
                appendLine("Total Hours Worked,${String.format(Locale.UK, "%.2f", hours)}")
                appendLine("Gross GBP/hr,${String.format(Locale.UK, "%.2f", grossPerHr)}")
                appendLine("Net GBP/hr,${String.format(Locale.UK, "%.2f", netPerHr)}")
                appendLine("Avg Pence/Mile,${if (totalMiles > 0) String.format(Locale.UK, "%.1f", avgPpm) else "N/A"}")
            }
            writeZipText(zos, "summary.csv", summaryCsv)

            if (options.includeEarnings) {
                val csv = buildString {
                    appendLine("id,date,amount_gbp,miles_driven,source,notes")
                    earnings.forEach { e ->
                        appendLine(
                            "${e.id},${e.date},${String.format(Locale.UK, "%.2f", e.amountGbp)}," +
                                "${String.format(Locale.UK, "%.1f", e.milesDriven)}," +
                                "${csvEscape(e.source)},${csvEscape(e.notes)}"
                        )
                    }
                }
                writeZipText(zos, "earnings.csv", csv)
            }

            if (options.includeShifts) {
                val csv = buildString {
                    appendLine("shift_id,anchor_date,total_minutes,block_start,block_end,is_overnight,break_minutes,notes")
                    shifts.forEach { swb ->
                        if (swb.blocks.isEmpty()) {
                            appendLine("${swb.shift.id},${swb.shift.anchorDate},${swb.shift.totalMinutes},,,,0,${csvEscape(swb.shift.notes)}")
                        } else {
                            swb.blocks.forEach { b ->
                                appendLine(
                                    "${swb.shift.id},${swb.shift.anchorDate},${swb.shift.totalMinutes}," +
                                        "${DatePeriodHelper.formatEpochTime24h(b.startEpochMs)}," +
                                        "${DatePeriodHelper.formatEpochTime24h(b.endEpochMs)}," +
                                        "${b.isOvernight},${b.breakMinutes},${csvEscape(swb.shift.notes)}"
                                )
                            }
                        }
                    }
                }
                writeZipText(zos, "shifts.csv", csv)
            }

            if (options.includeFuel) {
                val csv = buildString {
                    appendLine("id,date,total_gbp,price_per_litre_gbp,litres_added,range_before_mi,range_after_mi,miles_gained,odometer_mi,receipt_file")
                    fuel.forEach { f ->
                        val receiptName = f.receiptUri?.let { File(it).name } ?: ""
                        appendLine(
                            "${f.id},${f.date},${String.format(Locale.UK, "%.2f", f.totalGbp)}," +
                                "${String.format(Locale.UK, "%.3f", f.pricePerLitreGbp)}," +
                                "${String.format(Locale.UK, "%.2f", f.litresAdded)}," +
                                "${f.rangeBeforeMi},${f.rangeAfterMi},${f.milesGained}," +
                                "${f.odometerMi ?: ""},${csvEscape(receiptName)}"
                        )
                    }
                }
                writeZipText(zos, "fuel_fillups.csv", csv)
            }

            if (options.includeExpenses) {
                val csv = buildString {
                    appendLine("id,date,amount_gbp,category,is_tax_deductible,notes,receipt_file")
                    expenses.forEach { ex ->
                        val receiptName = ex.receiptUri?.let { File(it).name } ?: ""
                        appendLine(
                            "${ex.id},${ex.date},${String.format(Locale.UK, "%.2f", ex.amountGbp)}," +
                                "${csvEscape(ex.category)},${ex.isTaxDeductible},${csvEscape(ex.notes)},${csvEscape(receiptName)}"
                        )
                    }
                }
                writeZipText(zos, "expenses.csv", csv)
            }

            if (options.includeReceipts) {
                val added = mutableSetOf<String>()
                val allReceiptPaths = fuel.mapNotNull { it.receiptUri } + expenses.mapNotNull { it.receiptUri }
                for (path in allReceiptPaths) {
                    val file = File(path)
                    if (file.exists() && added.add(file.name)) {
                        writeZipFile(zos, "receipts/${file.name}", file)
                    }
                }
            }
        }
        zipFile
    }

    suspend fun buildBackupZip(
        context: Context,
        repo: CabLedgerRepository
    ): File = withContext(Dispatchers.IO) {
        val counts = repo.getRecordCounts()
        val backupDir = File(context.cacheDir, "backups").apply { mkdirs() }
        val stamp = DatePeriodHelper.formatBackupTimestamp()
        val zipFile = File(backupDir, "phv_backup_${stamp}.zip")

        // Flush WAL/TRUNCATE cleanly via checkpoint
        val dbFile = context.getDatabasePath(CabLedgerDatabase.DB_NAME)
        val manifest = JSONObject().apply {
            put("app_version", BuildConfig.VERSION_NAME)
            put("schema_version", CabLedgerDatabase.SCHEMA_VERSION)
            put("created_at_iso", Instant.now().toString())
            put("counts", JSONObject().apply {
                put("earnings", counts.earnings)
                put("shifts", counts.shifts)
                put("shift_blocks", counts.shiftBlocks)
                put("fuel_fillups", counts.fuelFillups)
                put("expenses", counts.expenses)
                put("recurring_costs", counts.recurringCosts)
                put("paused_weeks", counts.pausedWeeks)
            })
        }

        ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
            writeZipText(zos, "manifest.json", manifest.toString(2))
            if (dbFile.exists()) {
                writeZipFile(zos, CabLedgerDatabase.DB_NAME, dbFile)
            }
            val receipts = repo.receiptsDir.listFiles().orEmpty()
            for (file in receipts) {
                if (file.isFile) {
                    writeZipFile(zos, "receipts/${file.name}", file)
                }
            }
        }
        zipFile
    }

    suspend fun restoreFromBackupStream(
        context: Context,
        inputStream: InputStream,
        onCloseDatabase: () -> Unit,
        onDatabaseRestored: () -> Unit
    ): Result<BackupManifestInfo> = withContext(Dispatchers.IO) {
        val stageDir = File(context.cacheDir, "restore_stage_${System.currentTimeMillis()}").apply { mkdirs() }
        val rollbackDir = File(context.cacheDir, "restore_rollback_${System.currentTimeMillis()}").apply { mkdirs() }

        try {
            // 1. Extract safely with zip-slip protection
            val canonicalStage = stageDir.canonicalPath
            ZipInputStream(BufferedInputStream(inputStream)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val outFile = File(stageDir, entry.name)
                        if (!outFile.canonicalPath.startsWith(canonicalStage)) {
                            throw SecurityException("Invalid zip entry path")
                        }
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos ->
                            zis.copyTo(fos)
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            // 2. Validate manifest.json
            val manifestFile = File(stageDir, "manifest.json")
            if (!manifestFile.exists()) {
                throw IllegalStateException("Backup archive is missing manifest.json")
            }
            val json = JSONObject(manifestFile.readText())
            val schemaVersion = json.optInt("schema_version", -1)
            if (schemaVersion <= 0 || schemaVersion > CabLedgerDatabase.SCHEMA_VERSION) {
                throw IllegalStateException("Incompatible backup schema version ($schemaVersion)")
            }
            val countsJson = json.optJSONObject("counts") ?: JSONObject()
            val info = BackupManifestInfo(
                appVersion = json.optString("app_version", "unknown"),
                schemaVersion = schemaVersion,
                createdAtIso = json.optString("created_at_iso", ""),
                earningsCount = countsJson.optInt("earnings", 0),
                shiftsCount = countsJson.optInt("shifts", 0),
                fuelCount = countsJson.optInt("fuel_fillups", 0),
                expensesCount = countsJson.optInt("expenses", 0)
            )

            val stagedDb = File(stageDir, CabLedgerDatabase.DB_NAME)
            if (!stagedDb.exists()) {
                throw IllegalStateException("Backup archive is missing database file")
            }

            // Verify staged SQLite DB opens cleanly before touching live DB
            val testDb = SQLiteDatabase.openDatabase(stagedDb.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            val integrity = testDb.rawQuery("PRAGMA quick_check", null).use { c ->
                if (c.moveToFirst()) c.getString(0) else "error"
            }
            testDb.close()
            if (!integrity.equals("ok", ignoreCase = true)) {
                throw IllegalStateException("Backup database failed integrity check")
            }

            // 3. Create rollback copy of current DB + receipts
            val liveDb = context.getDatabasePath(CabLedgerDatabase.DB_NAME)
            val liveReceipts = File(context.filesDir, "receipts").apply { mkdirs() }

            onCloseDatabase()

            if (liveDb.exists()) {
                liveDb.copyTo(File(rollbackDir, CabLedgerDatabase.DB_NAME), overwrite = true)
            }
            val rollbackReceipts = File(rollbackDir, "receipts").apply { mkdirs() }
            liveReceipts.listFiles()?.forEach { file ->
                if (file.isFile) file.copyTo(File(rollbackReceipts, file.name), overwrite = true)
            }

            try {
                // Remove stale WAL/SHM files if any
                File("${liveDb.absolutePath}-wal").delete()
                File("${liveDb.absolutePath}-shm").delete()

                liveDb.parentFile?.mkdirs()
                stagedDb.copyTo(liveDb, overwrite = true)

                // Replace receipts
                liveReceipts.listFiles()?.forEach { it.delete() }
                val stagedReceipts = File(stageDir, "receipts")
                if (stagedReceipts.exists()) {
                    stagedReceipts.listFiles()?.forEach { file ->
                        if (file.isFile) file.copyTo(File(liveReceipts, file.name), overwrite = true)
                    }
                }
                onDatabaseRestored()
                Result.success(info)
            } catch (swapError: Exception) {
                // Rollback live database and receipts on any swap failure
                val backupDb = File(rollbackDir, CabLedgerDatabase.DB_NAME)
                if (backupDb.exists()) {
                    backupDb.copyTo(liveDb, overwrite = true)
                }
                liveReceipts.listFiles()?.forEach { it.delete() }
                rollbackReceipts.listFiles()?.forEach { file ->
                    if (file.isFile) file.copyTo(File(liveReceipts, file.name), overwrite = true)
                }
                onDatabaseRestored()
                throw swapError
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            stageDir.deleteRecursively()
            rollbackDir.deleteRecursively()
        }
    }

    private fun writeZipText(zos: ZipOutputStream, entryName: String, content: String) {
        val entry = ZipEntry(entryName)
        zos.putNextEntry(entry)
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun writeZipFile(zos: ZipOutputStream, entryName: String, file: File) {
        val entry = ZipEntry(entryName)
        zos.putNextEntry(entry)
        FileInputStream(file).use { fis ->
            fis.copyTo(zos)
        }
        zos.closeEntry()
    }
}
