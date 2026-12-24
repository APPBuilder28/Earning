package com.example.domain

import com.example.data.local.EarningsEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelFillupEntity
import com.example.data.local.PausedWeekEntity
import com.example.data.local.RecurringCostEntity
import com.example.data.local.ShiftWithBlocks
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

object EarningSources {
    val ALL = listOf("Uber", "Bolt", "Cash", "Other")
}

object ExpenseCategories {
    const val CAR_WASH = "Car Wash / Valet"
    const val FOOD_DRINK = "Food & Drink"
    const val PARKING_CAZ = "Parking / Tolls / CAZ"
    const val SERVICING = "Servicing / Tyres"
    const val INSURANCE_TAX = "Insurance / Tax"
    const val COUNCIL = "Council / Licensing"
    const val OTHER = "Other"

    val ALL = listOf(
        CAR_WASH,
        FOOD_DRINK,
        PARKING_CAZ,
        SERVICING,
        INSURANCE_TAX,
        COUNCIL,
        OTHER
    )

    fun defaultTaxDeductible(category: String): Boolean {
        return category != FOOD_DRINK
    }
}

object RecurringTypes {
    const val VEHICLE_RENTAL = "VEHICLE_RENTAL"
    const val INSURANCE = "INSURANCE"
}

data class ShiftBlockDraft(
    val startTime: LocalTime,
    val endTime: LocalTime,
    val breakMinutes: Int = 0
) {
    val isOvernight: Boolean get() = endTime.isBefore(startTime)

    fun rawMinutes(): Int {
        val start = LocalDateTime.of(LocalDate.of(2026, 1, 1), startTime)
        val endDate = if (isOvernight) LocalDate.of(2026, 1, 2) else LocalDate.of(2026, 1, 1)
        val end = LocalDateTime.of(endDate, endTime)
        return Duration.between(start, end).toMinutes().toInt().coerceAtLeast(0)
    }

    fun netMinutes(): Int = (rawMinutes() - breakMinutes.coerceAtLeast(0)).coerceAtLeast(0)
}

data class FuelCalculationPreview(
    val pricePerLitreGbp: Double,
    val litresAdded: Double,
    val milesGained: Double,
    val costPerMilePence: Double?,
    val milesPerLitre: Double?
)

data class DashboardMetrics(
    val totalEarnedGbp: Double = 0.0,
    val totalMilesDriven: Double = 0.0,
    val fuelCostGbp: Double = 0.0,
    val avgPencePerMile: Double? = null,
    val latestFillupPencePerMile: Double? = null,
    val latestFillupDate: String? = null,
    val latestFillupMilesGained: Double? = null,
    val latestFillupLitres: Double? = null,
    val latestFillupMpl: Double? = null,
    val fixedVehicleRentalGbp: Double = 0.0,
    val fixedInsuranceGbp: Double = 0.0,
    val variableExpensesGbp: Double = 0.0,
    val totalMinutes: Int = 0,
    val earningsCount: Int = 0,
    val shiftCount: Int = 0,
    val fuelCount: Int = 0,
    val expenseCount: Int = 0
) {
    val totalFixedCostsGbp: Double get() = fixedVehicleRentalGbp + fixedInsuranceGbp
    val totalOtherExpensesGbp: Double get() = totalFixedCostsGbp + variableExpensesGbp
    val totalAllCostsGbp: Double get() = fuelCostGbp + totalOtherExpensesGbp
    val pureProfitGbp: Double get() = totalEarnedGbp - totalAllCostsGbp

    val grossPerHourGbp: Double get() = if (totalMinutes > 0) totalEarnedGbp / (totalMinutes / 60.0) else 0.0
    val netPerHourGbp: Double get() = if (totalMinutes > 0) pureProfitGbp / (totalMinutes / 60.0) else 0.0

    val fuelPercentOfEarnings: Double?
        get() = if (totalEarnedGbp > 0.001) (fuelCostGbp / totalEarnedGbp) * 100.0 else null
}

data class RecurringBreakdown(
    val rentalGbp: Double,
    val insuranceGbp: Double,
    val activeDaysCount: Int
) {
    val totalGbp: Double get() = rentalGbp + insuranceGbp
}

object Calculations {

    /**
     * Parses fuel price entered in either £/L (e.g., 1.389) or p/L (e.g., 138.9).
     */
    fun normalizeFuelPriceToGbp(rawInput: String, isPenceMode: Boolean): Double? {
        val cleaned = rawInput.trim().replace("£", "").replace("p", "").replace(",", "")
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value <= 0.0 || value.isNaN() || value.isInfinite()) return null
        return if (isPenceMode) value / 100.0 else value
    }

    fun calculateFuelPreview(
        totalSpentGbp: Double?,
        pricePerLitreGbp: Double?,
        rangeBeforeMi: Double?,
        rangeAfterMi: Double?
    ): FuelCalculationPreview? {
        if (totalSpentGbp == null || totalSpentGbp <= 0.0) return null
        if (pricePerLitreGbp == null || pricePerLitreGbp <= 0.0) return null
        val litresAdded = totalSpentGbp / pricePerLitreGbp
        val milesGained = if (rangeBeforeMi != null && rangeAfterMi != null) {
            (rangeAfterMi - rangeBeforeMi).coerceAtLeast(0.0)
        } else {
            0.0
        }
        val costPerMilePence = if (milesGained > 0.0) (totalSpentGbp / milesGained) * 100.0 else null
        val milesPerLitre = if (milesGained > 0.0 && litresAdded > 0.0) milesGained / litresAdded else null
        return FuelCalculationPreview(
            pricePerLitreGbp = pricePerLitreGbp,
            litresAdded = litresAdded,
            milesGained = milesGained,
            costPerMilePence = costPerMilePence,
            milesPerLitre = milesPerLitre
        )
    }

    /**
     * Applies exact proration rules specified:
     * - Weekly View (Mon–Sun): Charge weekly_amount_gbp directly unless week is paused or ends before start_date.
     * - Daily View: Prorate daily as weekly_amount_gbp ÷ 7 per active non-paused day >= start_date.
     * - Monthly / Range View: Multiply daily rate (weekly_amount_gbp ÷ 7) by exact number of active (non-paused) days >= start_date.
     */
    fun calculateRecurringForRange(
        costs: List<RecurringCostEntity>,
        pausedWeeks: List<PausedWeekEntity>,
        range: DateRange,
        periodType: PeriodType? = null,
        hmrcOnly: Boolean = false
    ): RecurringBreakdown {
        val pausedSet = pausedWeeks.map { it.weekStartMonday }.toSet()
        var rentalTotal = 0.0
        var insuranceTotal = 0.0
        var maxActiveDays = 0

        for (cost in costs) {
            if (!cost.isActive || cost.weeklyAmountGbp <= 0.0) continue
            if (hmrcOnly && !cost.isTaxDeductible) continue

            val startDate = DatePeriodHelper.parseIsoDate(cost.startDate)
            val charge = if (periodType == PeriodType.WEEKLY) {
                val weekMondayIso = DatePeriodHelper.toIsoDate(DatePeriodHelper.weekStartMonday(range.start))
                val weekPaused = pausedSet.contains(weekMondayIso)
                val endsBeforeStart = range.end.isBefore(startDate)
                if (!weekPaused && !endsBeforeStart) {
                    maxActiveDays = maxOf(maxActiveDays, 7)
                    cost.weeklyAmountGbp
                } else {
                    0.0
                }
            } else {
                var activeDays = 0
                var cursor = range.start
                while (!cursor.isAfter(range.end)) {
                    val weekMondayIso = DatePeriodHelper.toIsoDate(DatePeriodHelper.weekStartMonday(cursor))
                    if (!cursor.isBefore(startDate) && !pausedSet.contains(weekMondayIso)) {
                        activeDays++
                    }
                    cursor = cursor.plusDays(1)
                }
                maxActiveDays = maxOf(maxActiveDays, activeDays)
                (cost.weeklyAmountGbp / 7.0) * activeDays
            }

            when (cost.type) {
                RecurringTypes.VEHICLE_RENTAL -> rentalTotal += charge
                RecurringTypes.INSURANCE -> insuranceTotal += charge
            }
        }

        return RecurringBreakdown(
            rentalGbp = rentalTotal,
            insuranceGbp = insuranceTotal,
            activeDaysCount = maxActiveDays
        )
    }

    fun calculateMetrics(
        earnings: List<EarningsEntity>,
        shifts: List<ShiftWithBlocks>,
        fuelFillups: List<FuelFillupEntity>,
        expenses: List<ExpenseEntity>,
        recurringCosts: List<RecurringCostEntity>,
        pausedWeeks: List<PausedWeekEntity>,
        range: DateRange,
        periodType: PeriodType,
        allFuelFillups: List<FuelFillupEntity> = fuelFillups
    ): DashboardMetrics {
        val totalEarned = earnings.sumOf { it.amountGbp }
        val totalMilesDriven = earnings.sumOf { it.milesDriven.coerceAtLeast(0.0) }
        val totalFuel = fuelFillups.sumOf { it.totalGbp }
        val totalMilesGained = fuelFillups.sumOf { it.milesGained.coerceAtLeast(0.0) }
        val avgPencePerMile = if (totalMilesGained > 0.0 && totalFuel > 0.0) {
            (totalFuel / totalMilesGained) * 100.0
        } else {
            null
        }
        val latestFillup = allFuelFillups
            .filter { it.milesGained > 0.0 && it.totalGbp > 0.0 }
            .maxWithOrNull(compareBy<FuelFillupEntity> { it.date }.thenBy { it.id })
        val latestPpm = latestFillup?.let { (it.totalGbp / it.milesGained) * 100.0 }
        val latestMpl = latestFillup?.let {
            if (it.litresAdded > 0.0) it.milesGained / it.litresAdded else null
        }

        val recurring = calculateRecurringForRange(
            costs = recurringCosts,
            pausedWeeks = pausedWeeks,
            range = range,
            periodType = periodType,
            hmrcOnly = false
        )
        // Pure Profit ALWAYS deducts ALL expenses regardless of tax-deductible toggle
        val variableExpenses = expenses.sumOf { it.amountGbp }
        val totalMinutes = shifts.sumOf { it.shift.totalMinutes }

        return DashboardMetrics(
            totalEarnedGbp = totalEarned,
            totalMilesDriven = totalMilesDriven,
            fuelCostGbp = totalFuel,
            avgPencePerMile = avgPencePerMile,
            latestFillupPencePerMile = latestPpm,
            latestFillupDate = latestFillup?.date,
            latestFillupMilesGained = latestFillup?.milesGained,
            latestFillupLitres = latestFillup?.litresAdded,
            latestFillupMpl = latestMpl,
            fixedVehicleRentalGbp = recurring.rentalGbp,
            fixedInsuranceGbp = recurring.insuranceGbp,
            variableExpensesGbp = variableExpenses,
            totalMinutes = totalMinutes,
            earningsCount = earnings.size,
            shiftCount = shifts.size,
            fuelCount = fuelFillups.size,
            expenseCount = expenses.size
        )
    }
}
