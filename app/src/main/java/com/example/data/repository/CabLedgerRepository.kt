package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.CabLedgerDatabase
import com.example.data.local.EarningsEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelFillupEntity
import com.example.data.local.PausedWeekEntity
import com.example.data.local.RecurringCostEntity
import com.example.data.local.ShiftBlockEntity
import com.example.data.local.ShiftEntity
import com.example.data.local.ShiftWithBlocks
import com.example.domain.DatePeriodHelper
import com.example.domain.DateRange
import com.example.domain.RecurringTypes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class RecordCounts(
    val earnings: Int,
    val shifts: Int,
    val shiftBlocks: Int,
    val fuelFillups: Int,
    val expenses: Int,
    val recurringCosts: Int,
    val pausedWeeks: Int
)

class CabLedgerRepository(
    private val context: Context,
    private val databaseProvider: () -> CabLedgerDatabase
) {
    private val db: CabLedgerDatabase get() = databaseProvider()

    val receiptsDir: File
        get() = File(context.filesDir, "receipts").apply { mkdirs() }

    fun observeAllEarnings(): Flow<List<EarningsEntity>> = db.earningsDao().observeAll()
    fun observeAllShifts(): Flow<List<ShiftWithBlocks>> = db.shiftDao().observeAllWithBlocks()
    fun observeAllFuel(): Flow<List<FuelFillupEntity>> = db.fuelFillupDao().observeAll()
    fun observeAllExpenses(): Flow<List<ExpenseEntity>> = db.expenseDao().observeAll()
    fun observeRecurringCosts(): Flow<List<RecurringCostEntity>> = db.recurringCostDao().observeAll()
    fun observePausedWeeks(): Flow<List<PausedWeekEntity>> = db.pausedWeekDao().observeAll()

    suspend fun getEarningsBetween(range: DateRange): List<EarningsEntity> =
        db.earningsDao().getBetween(range.startIso, range.endIso)

    suspend fun getShiftsBetween(range: DateRange): List<ShiftWithBlocks> =
        db.shiftDao().getBetweenWithBlocks(range.startIso, range.endIso)

    suspend fun getFuelBetween(range: DateRange): List<FuelFillupEntity> =
        db.fuelFillupDao().getBetween(range.startIso, range.endIso)

    suspend fun getExpensesBetween(range: DateRange): List<ExpenseEntity> =
        db.expenseDao().getBetween(range.startIso, range.endIso)

    suspend fun getAllRecurringCosts(): List<RecurringCostEntity> =
        db.recurringCostDao().getAll()

    suspend fun getAllPausedWeeks(): List<PausedWeekEntity> =
        db.pausedWeekDao().getAll()

    suspend fun getRecordCounts(): RecordCounts = withContext(Dispatchers.IO) {
        RecordCounts(
            earnings = db.earningsDao().count(),
            shifts = db.shiftDao().countShifts(),
            shiftBlocks = db.shiftDao().countBlocks(),
            fuelFillups = db.fuelFillupDao().count(),
            expenses = db.expenseDao().count(),
            recurringCosts = db.recurringCostDao().count(),
            pausedWeeks = db.pausedWeekDao().count()
        )
    }

    suspend fun saveEarning(entity: EarningsEntity): Long = db.earningsDao().insert(entity)
    suspend fun updateEarning(entity: EarningsEntity) = db.earningsDao().update(entity)
    suspend fun deleteEarning(entity: EarningsEntity) = db.earningsDao().delete(entity)

    suspend fun saveShift(shift: ShiftEntity, blocks: List<ShiftBlockEntity>): Long =
        db.shiftDao().upsertShiftWithBlocks(shift, blocks)

    suspend fun deleteShift(shift: ShiftEntity) = db.shiftDao().deleteShift(shift)

    suspend fun saveFuel(entity: FuelFillupEntity): Long = db.fuelFillupDao().insert(entity)
    suspend fun updateFuel(entity: FuelFillupEntity) = db.fuelFillupDao().update(entity)
    suspend fun deleteFuel(entity: FuelFillupEntity) = db.fuelFillupDao().delete(entity)

    suspend fun saveExpense(entity: ExpenseEntity): Long = db.expenseDao().insert(entity)
    suspend fun updateExpense(entity: ExpenseEntity) = db.expenseDao().update(entity)
    suspend fun deleteExpense(entity: ExpenseEntity) = db.expenseDao().delete(entity)

    suspend fun saveRecurringCost(entity: RecurringCostEntity): Long = db.recurringCostDao().insert(entity)
    suspend fun updateRecurringCost(entity: RecurringCostEntity) = db.recurringCostDao().update(entity)

    suspend fun setWeekPaused(weekMondayIso: String, paused: Boolean) {
        if (paused) {
            db.pausedWeekDao().pauseWeek(PausedWeekEntity(weekMondayIso))
        } else {
            db.pausedWeekDao().resumeWeek(weekMondayIso)
        }
    }

    suspend fun ensureDefaultRecurringCosts() = withContext(Dispatchers.IO) {
        val existing = db.recurringCostDao().getAll()
        val hasRental = existing.any { it.type == RecurringTypes.VEHICLE_RENTAL }
        val hasInsurance = existing.any { it.type == RecurringTypes.INSURANCE }
        val startIso = DatePeriodHelper.toIsoDate(DatePeriodHelper.weekStartMonday(DatePeriodHelper.today()).minusWeeks(2))
        if (!hasRental) {
            db.recurringCostDao().insert(
                RecurringCostEntity(
                    type = RecurringTypes.VEHICLE_RENTAL,
                    weeklyAmountGbp = 0.0,
                    startDate = startIso,
                    isActive = true,
                    isTaxDeductible = true,
                    notes = "Weekly vehicle rental"
                )
            )
        }
        if (!hasInsurance) {
            db.recurringCostDao().insert(
                RecurringCostEntity(
                    type = RecurringTypes.INSURANCE,
                    weeklyAmountGbp = 0.0,
                    startDate = startIso,
                    isActive = true,
                    isTaxDeductible = true,
                    notes = "Private hire hire & reward insurance"
                )
            )
        }
    }

    /**
     * Copies a scanned PDF or image Uri into app-internal filesDir/receipts/
     * Returns Pair(absolutePath, "PDF" | "JPEG") or null on failure.
     */
    suspend fun persistReceiptUri(uri: Uri, preferredType: String): Pair<String, String>? =
        withContext(Dispatchers.IO) {
            runCatching {
                val ext = if (preferredType.equals("PDF", ignoreCase = true)) "pdf" else "jpg"
                val fileName = "rcpt_${DatePeriodHelper.toIsoDate(DatePeriodHelper.today())}_${UUID.randomUUID().toString().take(8)}.$ext"
                val targetFile = File(receiptsDir, fileName)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext null
                targetFile.absolutePath to preferredType.uppercase()
            }.getOrNull()
        }

    suspend fun clearAllData() = withContext(Dispatchers.IO) {
        db.earningsDao().clearAll()
        db.shiftDao().clearAll()
        db.fuelFillupDao().clearAll()
        db.expenseDao().clearAll()
        db.pausedWeekDao().clearAll()
        receiptsDir.listFiles()?.forEach { it.delete() }
        // Reset recurring amounts to 0 rather than deleting rows
        db.recurringCostDao().getAll().forEach {
            db.recurringCostDao().update(it.copy(weeklyAmountGbp = 0.0))
        }
    }
}
