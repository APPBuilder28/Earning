package com.example

import com.example.data.local.PausedWeekEntity
import com.example.data.local.RecurringCostEntity
import com.example.domain.Calculations
import com.example.domain.DatePeriodHelper
import com.example.domain.DateRange
import com.example.domain.PeriodType
import com.example.domain.RecurringTypes
import com.example.domain.ShiftBlockDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class CabLedgerLogicTest {

    @Test
    fun weekRunsMondayToSunday() {
        val sunday = LocalDate.of(2026, 12, 27)
        val monday = DatePeriodHelper.weekStartMonday(sunday)
        val endSunday = DatePeriodHelper.weekEndSunday(monday)
        assertEquals(DayOfWeek.MONDAY, monday.dayOfWeek)
        assertEquals(LocalDate.of(2026, 12, 21), monday)
        assertEquals(DayOfWeek.SUNDAY, endSunday.dayOfWeek)
        assertEquals(LocalDate.of(2026, 12, 27), endSunday)
    }

    @Test
    fun overnightShiftAutoDetectsNextDayAndSubtractsBreak() {
        val overnight = ShiftBlockDraft(
            startTime = LocalTime.of(20, 0),
            endTime = LocalTime.of(3, 30),
            breakMinutes = 30
        )
        assertTrue(overnight.isOvernight)
        assertEquals(450, overnight.rawMinutes())
        assertEquals(420, overnight.netMinutes())

        val dayBlock = ShiftBlockDraft(
            startTime = LocalTime.of(8, 0),
            endTime = LocalTime.of(12, 0),
            breakMinutes = 15
        )
        assertFalse(dayBlock.isOvernight)
        assertEquals(225, dayBlock.netMinutes())
    }

    @Test
    fun fuelCalculatorHandlesGbpAndPenceModes() {
        val priceFromGbp = Calculations.normalizeFuelPriceToGbp("1.389", isPenceMode = false)
        val priceFromPence = Calculations.normalizeFuelPriceToGbp("138.9", isPenceMode = true)
        assertNotNull(priceFromGbp)
        assertEquals(priceFromGbp!!, priceFromPence!!, 0.0001)

        val preview = Calculations.calculateFuelPreview(
            totalSpentGbp = 50.0,
            pricePerLitreGbp = 1.25,
            rangeBeforeMi = 50.0,
            rangeAfterMi = 450.0
        )
        assertNotNull(preview)
        assertEquals(40.0, preview!!.litresAdded, 0.001)
        assertEquals(400.0, preview.milesGained, 0.001)
        assertEquals(12.5, preview.costPerMilePence!!, 0.01)
        assertEquals(10.0, preview.milesPerLitre!!, 0.01)
    }

    @Test
    fun recurringProrationRespectsStartDateAndPausedWeeks() {
        val costs = listOf(
            RecurringCostEntity(
                id = 1,
                type = RecurringTypes.VEHICLE_RENTAL,
                weeklyAmountGbp = 210.0, // £30/day
                startDate = "2026-12-14",
                isActive = true,
                isTaxDeductible = true
            ),
            RecurringCostEntity(
                id = 2,
                type = RecurringTypes.INSURANCE,
                weeklyAmountGbp = 70.0, // £10/day
                startDate = "2026-12-14",
                isActive = true,
                isTaxDeductible = true
            )
        )
        val paused = listOf(PausedWeekEntity("2026-12-21"))

        // Daily on active day -> £40
        val dailyActive = Calculations.calculateRecurringForRange(
            costs, paused, DateRange(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 15)), PeriodType.DAILY
        )
        assertEquals(40.0, dailyActive.totalGbp, 0.001)

        // Daily before start date -> £0
        val dailyBefore = Calculations.calculateRecurringForRange(
            costs, paused, DateRange(LocalDate.of(2026, 12, 13), LocalDate.of(2026, 12, 13)), PeriodType.DAILY
        )
        assertEquals(0.0, dailyBefore.totalGbp, 0.001)

        // Weekly paused week -> £0
        val weeklyPaused = Calculations.calculateRecurringForRange(
            costs, paused, DateRange(LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 27)), PeriodType.WEEKLY
        )
        assertEquals(0.0, weeklyPaused.totalGbp, 0.001)

        // Weekly active week -> £280
        val weeklyActive = Calculations.calculateRecurringForRange(
            costs, paused, DateRange(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 20)), PeriodType.WEEKLY
        )
        assertEquals(280.0, weeklyActive.totalGbp, 0.001)

        // December 2026: active from 14 Dec to 31 Dec = 18 days minus 7 paused days (21-27 Dec) = 11 active days = £440
        val monthly = Calculations.calculateRecurringForRange(
            costs, paused, DateRange(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)), PeriodType.MONTHLY
        )
        assertEquals(11, monthly.activeDaysCount)
        assertEquals(440.0, monthly.totalGbp, 0.001)
    }

    @Test
    fun ukTaxYearBoundariesAreCorrect() {
        val beforeApril6 = DatePeriodHelper.currentUkTaxYearRange(LocalDate.of(2027, 4, 5))
        assertEquals(LocalDate.of(2026, 4, 6), beforeApril6.start)
        assertEquals(LocalDate.of(2027, 4, 5), beforeApril6.end)

        val onApril6 = DatePeriodHelper.currentUkTaxYearRange(LocalDate.of(2027, 4, 6))
        assertEquals(LocalDate.of(2027, 4, 6), onApril6.start)
        assertEquals(LocalDate.of(2028, 4, 5), onApril6.end)
    }

    @Test
    fun divisionByZeroFormatsSafely() {
        assertEquals("£0.00/hr", DatePeriodHelper.formatGbpPerHour(150.0, 0))
        assertEquals("—", DatePeriodHelper.formatPencePerMile(null))
        assertEquals("—", DatePeriodHelper.formatPencePerMile(0.0))
        assertEquals("—", DatePeriodHelper.formatPercent(null))
        assertEquals("15.0p/mi", DatePeriodHelper.formatPencePerMile(15.0))
    }

    @Test
    fun latestFillupCostPerMileRefreshesWithNewestFillup() {
        val older = com.example.data.local.FuelFillupEntity(
            id = 1,
            date = "2026-12-20",
            totalGbp = 50.0,
            pricePerLitreGbp = 1.40,
            litresAdded = 35.71,
            rangeBeforeMi = 50.0,
            rangeAfterMi = 450.0,
            milesGained = 400.0
        )
        val newer = com.example.data.local.FuelFillupEntity(
            id = 2,
            date = "2026-12-23",
            totalGbp = 60.0,
            pricePerLitreGbp = 1.50,
            litresAdded = 40.0,
            rangeBeforeMi = 40.0,
            rangeAfterMi = 340.0,
            milesGained = 300.0
        )
        val range = DateRange(LocalDate.of(2026, 12, 23), LocalDate.of(2026, 12, 23))
        val metrics = Calculations.calculateMetrics(
            earnings = emptyList(),
            shifts = emptyList(),
            fuelFillups = listOf(newer),
            expenses = emptyList(),
            recurringCosts = emptyList(),
            pausedWeeks = emptyList(),
            range = range,
            periodType = PeriodType.DAILY,
            allFuelFillups = listOf(older, newer)
        )
        // Newer fill-up: £60 / 300 mi = 20.0p/mi, 300 / 40 = 7.5 mi/L
        assertEquals(20.0, metrics.latestFillupPencePerMile!!, 0.01)
        assertEquals("2026-12-23", metrics.latestFillupDate)
        assertEquals(7.5, metrics.latestFillupMpl!!, 0.01)
    }

    @Test
    fun earningsGoalCalculatorUsesDailyMilesAndFuelRate() {
        val earnings = listOf(
            com.example.data.local.EarningsEntity(
                id = 1,
                date = "2026-12-22",
                amountGbp = 200.0,
                source = "Uber",
                milesDriven = 100.0 // £2.00/mi
            )
        )
        val shifts = listOf(
            com.example.data.local.ShiftWithBlocks(
                shift = com.example.data.local.ShiftEntity(
                    id = 1,
                    anchorDate = "2026-12-22",
                    totalMinutes = 480 // 8h -> £25/hr
                ),
                blocks = emptyList()
            )
        )
        val fuel = listOf(
            com.example.data.local.FuelFillupEntity(
                id = 1,
                date = "2026-12-22",
                totalGbp = 60.0,
                pricePerLitreGbp = 1.50,
                litresAdded = 40.0,
                rangeBeforeMi = 50.0,
                rangeAfterMi = 350.0,
                milesGained = 300.0 // 20.0p/mi -> 10% of £2.00/mi earnings
            )
        )
        val recurring = listOf(
            RecurringCostEntity(
                id = 1,
                type = RecurringTypes.VEHICLE_RENTAL,
                weeklyAmountGbp = 210.0, // £30/day
                startDate = "2026-12-01",
                isActive = true
            )
        )

        val rates = com.example.domain.EarningsGoalCalculator.computeRates(
            allEarnings = earnings,
            allShifts = shifts,
            allFuel = fuel,
            recurringCosts = recurring,
            scope = com.example.domain.GoalDataScope.ALL_TIME,
            today = LocalDate.of(2026, 12, 23)
        )
        assertTrue(rates.fuelUsesDailyMilesMethod)
        assertEquals(25.0, rates.grossPerHourGbp!!, 0.01)
        assertEquals(2.0, rates.earningsPerMileGbp!!, 0.01)
        assertEquals(20.0, rates.fuelPencePerMile!!, 0.01)
        assertEquals(0.10, rates.fuelRatioOfEarnings!!, 0.001)
        assertEquals(30.0, rates.dailyFixedCostGbp, 0.01)

        // Gross target £250 -> 10h, 125 mi, £25 fuel, 16.67L, £225 left after fuel
        val grossEst = com.example.domain.EarningsGoalCalculator.calculateEstimate(
            targetAmountGbp = 250.0,
            mode = com.example.domain.GoalTargetMode.GROSS,
            includeDailyFixed = false,
            rates = rates
        )!!
        assertEquals(600, grossEst.minutesNeeded)
        assertEquals(125.0, grossEst.estimatedMiles!!, 0.01)
        assertEquals(25.0, grossEst.estimatedFuelCostGbp!!, 0.01)
        assertEquals(25.0 / 1.50, grossEst.estimatedLitres!!, 0.01)
        assertEquals(225.0, grossEst.estimatedAfterFuelGbp!!, 0.01)

        // After-fuel target £180 + £30 daily fixed = £210 net -> / 0.9 = £233.33 gross
        val netEst = com.example.domain.EarningsGoalCalculator.calculateEstimate(
            targetAmountGbp = 180.0,
            mode = com.example.domain.GoalTargetMode.AFTER_FUEL,
            includeDailyFixed = true,
            rates = rates
        )!!
        assertEquals(210.0 / 0.9, netEst.grossNeededGbp, 0.01)
        assertEquals(netEst.grossNeededGbp - 210.0, netEst.estimatedFuelCostGbp!!, 0.01)
        assertEquals(180.0, netEst.estimatedNetAfterFixedGbp!!, 0.01)
    }

    @Test
    fun earningsGoalCalculatorHandlesFallbackAndEmptyData() {
        val emptyRates = com.example.domain.EarningsGoalCalculator.computeRates(
            allEarnings = emptyList(),
            allShifts = emptyList(),
            allFuel = emptyList(),
            recurringCosts = emptyList(),
            scope = com.example.domain.GoalDataScope.ALL_TIME
        )
        assertFalse(emptyRates.hasHourlyRate)
        assertFalse(emptyRates.hasFuelEstimate)
        assertNull(emptyRates.grossPerHourGbp)
        assertNull(emptyRates.fuelRatioOfEarnings)

        // No Daily Miles -> falls back to fuel / earnings ratio
        val ratesNoMiles = com.example.domain.EarningsGoalCalculator.computeRates(
            allEarnings = listOf(
                com.example.data.local.EarningsEntity(
                    id = 1,
                    date = "2026-12-22",
                    amountGbp = 400.0,
                    source = "Bolt",
                    milesDriven = 0.0
                )
            ),
            allShifts = listOf(
                com.example.data.local.ShiftWithBlocks(
                    shift = com.example.data.local.ShiftEntity(id = 1, anchorDate = "2026-12-22", totalMinutes = 960),
                    blocks = emptyList()
                )
            ),
            allFuel = listOf(
                com.example.data.local.FuelFillupEntity(
                    id = 1,
                    date = "2026-12-22",
                    totalGbp = 80.0,
                    pricePerLitreGbp = 1.40,
                    litresAdded = 57.14,
                    rangeBeforeMi = 20.0,
                    rangeAfterMi = 420.0,
                    milesGained = 400.0
                )
            ),
            recurringCosts = emptyList(),
            scope = com.example.domain.GoalDataScope.ALL_TIME
        )
        assertFalse(ratesNoMiles.fuelUsesDailyMilesMethod)
        assertEquals(0.20, ratesNoMiles.fuelRatioOfEarnings!!, 0.001)
        val est = com.example.domain.EarningsGoalCalculator.calculateEstimate(
            targetAmountGbp = 200.0,
            mode = com.example.domain.GoalTargetMode.GROSS,
            includeDailyFixed = false,
            rates = ratesNoMiles
        )!!
        assertEquals(480, est.minutesNeeded) // £200 / £25/hr = 8h
        assertEquals(40.0, est.estimatedFuelCostGbp!!, 0.01) // 20% of £200
        assertNull(est.estimatedMiles) // omitted when Daily Miles aren't logged
    }
}
