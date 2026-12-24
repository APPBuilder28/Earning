package com.example.domain

import com.example.data.local.EarningsEntity
import com.example.data.local.FuelFillupEntity
import com.example.data.local.RecurringCostEntity
import com.example.data.local.ShiftWithBlocks
import java.time.LocalDate
import kotlin.math.roundToInt

enum class GoalDataScope(val label: String) {
    ALL_TIME("All Data"),
    LAST_30_DAYS("Last 30d"),
    THIS_WEEK("This Week")
}

enum class GoalTargetMode(val label: String) {
    GROSS("Gross Target"),
    AFTER_FUEL("After Fuel")
}

data class EarningsGoalRates(
    val scope: GoalDataScope,
    val earningsCount: Int,
    val shiftsCount: Int,
    val fuelCount: Int,
    val totalEarnedGbp: Double,
    val totalMinutes: Int,
    val totalMilesDriven: Double,
    val totalFuelGbp: Double,
    val totalFuelMilesGained: Double,
    val grossPerHourGbp: Double?,
    val earningsPerMileGbp: Double?,
    val milesPerHour: Double?,
    val fuelPencePerMile: Double?,
    val fuelRatioOfEarnings: Double?,
    val fuelUsesLatestFallback: Boolean,
    val fuelUsesDailyMilesMethod: Boolean,
    val avgPricePerLitreGbp: Double?,
    val dailyFixedCostGbp: Double
) {
    val hasHourlyRate: Boolean get() = grossPerHourGbp != null && grossPerHourGbp > 0.0
    val hasFuelEstimate: Boolean get() = fuelRatioOfEarnings != null
}

data class EarningsGoalEstimate(
    val targetAmountGbp: Double,
    val mode: GoalTargetMode,
    val includeDailyFixed: Boolean,
    val grossNeededGbp: Double,
    val hoursNeeded: Double?,
    val minutesNeeded: Int?,
    val estimatedMiles: Double?,
    val estimatedFuelCostGbp: Double?,
    val estimatedLitres: Double?,
    val dailyFixedIncludedGbp: Double,
    val estimatedAfterFuelGbp: Double?,
    val estimatedNetAfterFixedGbp: Double?,
    val fuelUnavailableReason: String? = null
)

object EarningsGoalCalculator {

    fun computeRates(
        allEarnings: List<EarningsEntity>,
        allShifts: List<ShiftWithBlocks>,
        allFuel: List<FuelFillupEntity>,
        recurringCosts: List<RecurringCostEntity>,
        scope: GoalDataScope,
        today: LocalDate = DatePeriodHelper.today()
    ): EarningsGoalRates {
        val range: DateRange? = when (scope) {
            GoalDataScope.ALL_TIME -> null
            GoalDataScope.LAST_30_DAYS -> DateRange(today.minusDays(29), today)
            GoalDataScope.THIS_WEEK -> DatePeriodHelper.rangeForPeriod(today, PeriodType.WEEKLY)
        }

        val scopedEarnings = if (range == null) allEarnings else allEarnings.filter { it.date in range.startIso..range.endIso }
        val scopedShifts = if (range == null) allShifts else allShifts.filter { it.shift.anchorDate in range.startIso..range.endIso }
        val scopedFuel = if (range == null) allFuel else allFuel.filter { it.date in range.startIso..range.endIso }

        val totalEarned = scopedEarnings.sumOf { it.amountGbp.coerceAtLeast(0.0) }
        val totalMinutes = scopedShifts.sumOf { it.shift.totalMinutes.coerceAtLeast(0) }
        val totalHours = totalMinutes / 60.0
        val totalMilesDriven = scopedEarnings.sumOf { it.milesDriven.coerceAtLeast(0.0) }

        val grossPerHour = if (totalHours > 0.0 && totalEarned > 0.0) totalEarned / totalHours else null
        val earningsPerMile = if (totalMilesDriven > 0.0 && totalEarned > 0.0) totalEarned / totalMilesDriven else null
        val milesPerHour = if (totalMilesDriven > 0.0 && totalHours > 0.0) totalMilesDriven / totalHours else null

        val validScopedFuel = scopedFuel.filter { it.totalGbp > 0.0 && it.milesGained > 0.0 }
        val totalScopedFuelGbp = scopedFuel.sumOf { it.totalGbp.coerceAtLeast(0.0) }
        val totalValidFuelGbp = validScopedFuel.sumOf { it.totalGbp }
        val totalValidFuelMiles = validScopedFuel.sumOf { it.milesGained }

        val latestValidFuel = allFuel
            .filter { it.totalGbp > 0.0 && it.milesGained > 0.0 }
            .maxWithOrNull(compareBy<FuelFillupEntity> { it.date }.thenBy { it.id })

        val fuelUsesLatestFallback: Boolean
        val fuelPencePerMile: Double? = when {
            totalValidFuelMiles > 0.0 && totalValidFuelGbp > 0.0 -> {
                fuelUsesLatestFallback = false
                (totalValidFuelGbp / totalValidFuelMiles) * 100.0
            }
            latestValidFuel != null -> {
                fuelUsesLatestFallback = true
                (latestValidFuel.totalGbp / latestValidFuel.milesGained) * 100.0
            }
            else -> {
                fuelUsesLatestFallback = false
                null
            }
        }

        val fuelWithLitres = scopedFuel.filter { it.totalGbp > 0.0 && it.litresAdded > 0.0 }
        val avgPricePerLitreGbp: Double? = when {
            fuelWithLitres.isNotEmpty() -> {
                fuelWithLitres.sumOf { it.totalGbp } / fuelWithLitres.sumOf { it.litresAdded }
            }
            latestValidFuel != null && latestValidFuel.litresAdded > 0.0 -> {
                latestValidFuel.totalGbp / latestValidFuel.litresAdded
            }
            latestValidFuel != null && latestValidFuel.pricePerLitreGbp > 0.0 -> {
                latestValidFuel.pricePerLitreGbp
            }
            else -> null
        }

        // Prefer Daily Miles + Fuel p/mi ratio when both are available; otherwise fall back to fuel % of earnings in scope.
        var usesDailyMiles = false
        val fuelRatioOfEarnings: Double? = when {
            earningsPerMile != null && earningsPerMile > 0.0 && fuelPencePerMile != null -> {
                usesDailyMiles = true
                (fuelPencePerMile / 100.0) / earningsPerMile
            }
            totalEarned > 0.0 && totalScopedFuelGbp > 0.0 -> {
                totalScopedFuelGbp / totalEarned
            }
            else -> null
        }

        val dailyFixedCost = recurringCosts
            .filter { it.isActive && it.weeklyAmountGbp > 0.0 }
            .sumOf { it.weeklyAmountGbp / 7.0 }

        return EarningsGoalRates(
            scope = scope,
            earningsCount = scopedEarnings.size,
            shiftsCount = scopedShifts.size,
            fuelCount = scopedFuel.size,
            totalEarnedGbp = totalEarned,
            totalMinutes = totalMinutes,
            totalMilesDriven = totalMilesDriven,
            totalFuelGbp = totalScopedFuelGbp,
            totalFuelMilesGained = totalValidFuelMiles,
            grossPerHourGbp = grossPerHour,
            earningsPerMileGbp = earningsPerMile,
            milesPerHour = milesPerHour,
            fuelPencePerMile = fuelPencePerMile,
            fuelRatioOfEarnings = fuelRatioOfEarnings,
            fuelUsesLatestFallback = fuelUsesLatestFallback,
            fuelUsesDailyMilesMethod = usesDailyMiles,
            avgPricePerLitreGbp = avgPricePerLitreGbp,
            dailyFixedCostGbp = dailyFixedCost
        )
    }

    fun calculateEstimate(
        targetAmountGbp: Double,
        mode: GoalTargetMode,
        includeDailyFixed: Boolean,
        rates: EarningsGoalRates
    ): EarningsGoalEstimate? {
        if (targetAmountGbp <= 0.0 || targetAmountGbp.isNaN() || targetAmountGbp.isInfinite()) {
            return null
        }

        val fixedIncluded = if (includeDailyFixed) rates.dailyFixedCostGbp else 0.0
        val fuelRatio = rates.fuelRatioOfEarnings
        val validFuelRatio = fuelRatio != null && fuelRatio >= 0.0 && fuelRatio < 0.99

        val fuelUnavailableReason: String? = when {
            fuelRatio == null -> "Add a fuel fill-up to estimate fuel cost."
            fuelRatio >= 0.99 -> "Logged fuel cost is too high relative to earnings to solve this target."
            else -> null
        }

        val grossNeeded: Double
        val estimatedFuel: Double?
        when (mode) {
            GoalTargetMode.GROSS -> {
                grossNeeded = targetAmountGbp
                estimatedFuel = if (validFuelRatio) grossNeeded * fuelRatio!! else null
            }
            GoalTargetMode.AFTER_FUEL -> {
                val netTarget = targetAmountGbp + fixedIncluded
                if (validFuelRatio) {
                    grossNeeded = netTarget / (1.0 - fuelRatio!!)
                    estimatedFuel = grossNeeded - netTarget
                } else {
                    grossNeeded = netTarget
                    estimatedFuel = null
                }
            }
        }

        val hoursNeeded = rates.grossPerHourGbp?.let { grossNeeded / it }
        val minutesNeeded = hoursNeeded?.let { (it * 60.0).roundToInt().coerceAtLeast(0) }

        val estimatedMiles: Double? = when {
            rates.earningsPerMileGbp != null && rates.earningsPerMileGbp > 0.0 -> {
                grossNeeded / rates.earningsPerMileGbp
            }
            else -> null
        }

        val estimatedLitres = if (estimatedFuel != null && rates.avgPricePerLitreGbp != null && rates.avgPricePerLitreGbp > 0.0) {
            estimatedFuel / rates.avgPricePerLitreGbp
        } else {
            null
        }

        val afterFuel = estimatedFuel?.let { grossNeeded - it }
        val afterFixed = afterFuel?.let { it - fixedIncluded }

        return EarningsGoalEstimate(
            targetAmountGbp = targetAmountGbp,
            mode = mode,
            includeDailyFixed = includeDailyFixed,
            grossNeededGbp = grossNeeded,
            hoursNeeded = hoursNeeded,
            minutesNeeded = minutesNeeded,
            estimatedMiles = estimatedMiles,
            estimatedFuelCostGbp = estimatedFuel,
            estimatedLitres = estimatedLitres,
            dailyFixedIncludedGbp = fixedIncluded,
            estimatedAfterFuelGbp = afterFuel,
            estimatedNetAfterFixedGbp = afterFixed,
            fuelUnavailableReason = fuelUnavailableReason
        )
    }
}
