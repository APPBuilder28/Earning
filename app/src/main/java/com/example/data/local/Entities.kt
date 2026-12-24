package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(
    tableName = "earnings",
    indices = [Index("date")]
)
data class EarningsEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val date: String, // YYYY-MM-DD
    @ColumnInfo(name = "amount_gbp") val amountGbp: Double,
    val source: String, // Uber | Bolt | Cash | Other
    val notes: String = "",
    @ColumnInfo(name = "miles_driven") val milesDriven: Double = 0.0
)

@Entity(
    tableName = "shifts",
    indices = [Index("anchor_date")]
)
data class ShiftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "anchor_date") val anchorDate: String, // YYYY-MM-DD (shift start date)
    @ColumnInfo(name = "total_minutes") val totalMinutes: Int,
    val notes: String = ""
)

@Entity(
    tableName = "shift_blocks",
    foreignKeys = [
        ForeignKey(
            entity = ShiftEntity::class,
            parentColumns = ["id"],
            childColumns = ["shift_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("shift_id")]
)
data class ShiftBlockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "shift_id") val shiftId: Long,
    @ColumnInfo(name = "start_epoch_ms") val startEpochMs: Long,
    @ColumnInfo(name = "end_epoch_ms") val endEpochMs: Long,
    @ColumnInfo(name = "is_overnight") val isOvernight: Boolean,
    @ColumnInfo(name = "break_minutes") val breakMinutes: Int = 0
)

data class ShiftWithBlocks(
    @Embedded val shift: ShiftEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "shift_id"
    )
    val blocks: List<ShiftBlockEntity>
)

@Entity(
    tableName = "fuel_fillups",
    indices = [Index("date")]
)
data class FuelFillupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val date: String, // YYYY-MM-DD
    @ColumnInfo(name = "total_gbp") val totalGbp: Double,
    @ColumnInfo(name = "price_per_litre_gbp") val pricePerLitreGbp: Double,
    @ColumnInfo(name = "litres_added") val litresAdded: Double,
    @ColumnInfo(name = "range_before_mi") val rangeBeforeMi: Double,
    @ColumnInfo(name = "range_after_mi") val rangeAfterMi: Double,
    @ColumnInfo(name = "miles_gained") val milesGained: Double,
    @ColumnInfo(name = "odometer_mi") val odometerMi: Double? = null,
    @ColumnInfo(name = "receipt_uri") val receiptUri: String? = null,
    @ColumnInfo(name = "receipt_type") val receiptType: String? = null // "PDF" | "JPEG"
)

@Entity(
    tableName = "expenses",
    indices = [Index("date")]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val date: String, // YYYY-MM-DD
    @ColumnInfo(name = "amount_gbp") val amountGbp: Double,
    val category: String,
    @ColumnInfo(name = "is_tax_deductible") val isTaxDeductible: Boolean,
    val notes: String = "",
    @ColumnInfo(name = "receipt_uri") val receiptUri: String? = null,
    @ColumnInfo(name = "receipt_type") val receiptType: String? = null // "PDF" | "JPEG"
)

@Entity(tableName = "recurring_costs")
data class RecurringCostEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: String, // "VEHICLE_RENTAL" | "INSURANCE"
    @ColumnInfo(name = "weekly_amount_gbp") val weeklyAmountGbp: Double,
    @ColumnInfo(name = "start_date") val startDate: String, // YYYY-MM-DD
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "is_tax_deductible") val isTaxDeductible: Boolean = true,
    val notes: String = ""
)

@Entity(tableName = "paused_weeks")
data class PausedWeekEntity(
    @PrimaryKey
    @ColumnInfo(name = "week_start_monday") val weekStartMonday: String // YYYY-MM-DD
)
