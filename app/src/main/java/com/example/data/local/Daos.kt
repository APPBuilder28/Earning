package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EarningsDao {
    @Query("SELECT * FROM earnings ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<EarningsEntity>>

    @Query("SELECT * FROM earnings WHERE date BETWEEN :startDate AND :endDate ORDER BY date DESC, id DESC")
    fun observeBetween(startDate: String, endDate: String): Flow<List<EarningsEntity>>

    @Query("SELECT * FROM earnings WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC, id ASC")
    suspend fun getBetween(startDate: String, endDate: String): List<EarningsEntity>

    @Query("SELECT COUNT(*) FROM earnings")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: EarningsEntity): Long

    @Update
    suspend fun update(entity: EarningsEntity)

    @Delete
    suspend fun delete(entity: EarningsEntity)

    @Query("DELETE FROM earnings")
    suspend fun clearAll()
}

@Dao
interface ShiftDao {
    @Transaction
    @Query("SELECT * FROM shifts ORDER BY anchor_date DESC, id DESC")
    fun observeAllWithBlocks(): Flow<List<ShiftWithBlocks>>

    @Transaction
    @Query("SELECT * FROM shifts WHERE anchor_date BETWEEN :startDate AND :endDate ORDER BY anchor_date DESC, id DESC")
    fun observeBetweenWithBlocks(startDate: String, endDate: String): Flow<List<ShiftWithBlocks>>

    @Transaction
    @Query("SELECT * FROM shifts WHERE anchor_date BETWEEN :startDate AND :endDate ORDER BY anchor_date ASC, id ASC")
    suspend fun getBetweenWithBlocks(startDate: String, endDate: String): List<ShiftWithBlocks>

    @Query("SELECT COUNT(*) FROM shifts")
    suspend fun countShifts(): Int

    @Query("SELECT COUNT(*) FROM shift_blocks")
    suspend fun countBlocks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShift(shift: ShiftEntity): Long

    @Update
    suspend fun updateShift(shift: ShiftEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlocks(blocks: List<ShiftBlockEntity>)

    @Query("DELETE FROM shift_blocks WHERE shift_id = :shiftId")
    suspend fun deleteBlocksForShift(shiftId: Long)

    @Delete
    suspend fun deleteShift(shift: ShiftEntity)

    @Transaction
    suspend fun upsertShiftWithBlocks(shift: ShiftEntity, blocks: List<ShiftBlockEntity>): Long {
        val shiftId = if (shift.id == 0L) {
            insertShift(shift)
        } else {
            updateShift(shift)
            deleteBlocksForShift(shift.id)
            shift.id
        }
        val linkedBlocks = blocks.map { it.copy(id = 0L, shiftId = shiftId) }
        insertBlocks(linkedBlocks)
        return shiftId
    }

    @Query("DELETE FROM shifts")
    suspend fun clearAll()
}

@Dao
interface FuelFillupDao {
    @Query("SELECT * FROM fuel_fillups ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<FuelFillupEntity>>

    @Query("SELECT * FROM fuel_fillups WHERE date BETWEEN :startDate AND :endDate ORDER BY date DESC, id DESC")
    fun observeBetween(startDate: String, endDate: String): Flow<List<FuelFillupEntity>>

    @Query("SELECT * FROM fuel_fillups WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC, id ASC")
    suspend fun getBetween(startDate: String, endDate: String): List<FuelFillupEntity>

    @Query("SELECT COUNT(*) FROM fuel_fillups")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FuelFillupEntity): Long

    @Update
    suspend fun update(entity: FuelFillupEntity)

    @Delete
    suspend fun delete(entity: FuelFillupEntity)

    @Query("DELETE FROM fuel_fillups")
    suspend fun clearAll()
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE date BETWEEN :startDate AND :endDate ORDER BY date DESC, id DESC")
    fun observeBetween(startDate: String, endDate: String): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC, id ASC")
    suspend fun getBetween(startDate: String, endDate: String): List<ExpenseEntity>

    @Query("SELECT COUNT(*) FROM expenses")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ExpenseEntity): Long

    @Update
    suspend fun update(entity: ExpenseEntity)

    @Delete
    suspend fun delete(entity: ExpenseEntity)

    @Query("DELETE FROM expenses")
    suspend fun clearAll()
}

@Dao
interface RecurringCostDao {
    @Query("SELECT * FROM recurring_costs ORDER BY id ASC")
    fun observeAll(): Flow<List<RecurringCostEntity>>

    @Query("SELECT * FROM recurring_costs ORDER BY id ASC")
    suspend fun getAll(): List<RecurringCostEntity>

    @Query("SELECT COUNT(*) FROM recurring_costs")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RecurringCostEntity): Long

    @Update
    suspend fun update(entity: RecurringCostEntity)

    @Query("DELETE FROM recurring_costs")
    suspend fun clearAll()
}

@Dao
interface PausedWeekDao {
    @Query("SELECT * FROM paused_weeks ORDER BY week_start_monday DESC")
    fun observeAll(): Flow<List<PausedWeekEntity>>

    @Query("SELECT * FROM paused_weeks ORDER BY week_start_monday DESC")
    suspend fun getAll(): List<PausedWeekEntity>

    @Query("SELECT COUNT(*) FROM paused_weeks")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun pauseWeek(week: PausedWeekEntity)

    @Query("DELETE FROM paused_weeks WHERE week_start_monday = :weekStartMonday")
    suspend fun resumeWeek(weekStartMonday: String)

    @Query("DELETE FROM paused_weeks")
    suspend fun clearAll()
}
