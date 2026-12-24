package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.EarningsEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelFillupEntity
import com.example.data.local.PausedWeekEntity
import com.example.data.local.RecurringCostEntity
import com.example.data.local.ShiftBlockEntity
import com.example.data.local.ShiftEntity
import com.example.data.prefs.AppPreferences
import com.example.data.repository.CabLedgerRepository
import com.example.domain.Calculations
import com.example.domain.DashboardMetrics
import com.example.domain.DatePeriodHelper
import com.example.domain.PeriodType
import com.example.ui.components.ActivityItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class DashboardUiState(
    val periodType: PeriodType = PeriodType.WEEKLY,
    val anchorDate: LocalDate = DatePeriodHelper.today(),
    val metrics: DashboardMetrics = DashboardMetrics(),
    val periodActivity: List<ActivityItem> = emptyList(),
    val isCurrentWeekPaused: Boolean = false
)

data class CalculatorDataSnapshot(
    val earnings: List<EarningsEntity> = emptyList(),
    val shifts: List<com.example.data.local.ShiftWithBlocks> = emptyList(),
    val fuel: List<FuelFillupEntity> = emptyList(),
    val recurringCosts: List<RecurringCostEntity> = emptyList()
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MainViewModel(
    val repository: CabLedgerRepository,
    val preferences: AppPreferences
) : ViewModel() {

    private val _periodType = MutableStateFlow(PeriodType.WEEKLY)
    private val _anchorDate = MutableStateFlow(DatePeriodHelper.today())
    private val _dbEpoch = MutableStateFlow(0)

    val periodType: StateFlow<PeriodType> = _periodType.asStateFlow()
    val anchorDate: StateFlow<LocalDate> = _anchorDate.asStateFlow()

    val lastBackupIso: StateFlow<String?> = preferences.lastBackupIso
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val lastBackupLocation: StateFlow<String?> = preferences.lastBackupLocation
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val autoBackupEnabled: StateFlow<Boolean> = preferences.autoBackupEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val allEarnings = _dbEpoch.flatMapLatest { repository.observeAllEarnings() }
    private val allShifts = _dbEpoch.flatMapLatest { repository.observeAllShifts() }
    private val allFuel = _dbEpoch.flatMapLatest { repository.observeAllFuel() }
    private val allExpenses = _dbEpoch.flatMapLatest { repository.observeAllExpenses() }

    val recurringCosts: StateFlow<List<RecurringCostEntity>> = _dbEpoch
        .flatMapLatest { repository.observeRecurringCosts() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pausedWeeks: StateFlow<List<PausedWeekEntity>> = _dbEpoch
        .flatMapLatest { repository.observePausedWeeks() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allActivity: StateFlow<List<ActivityItem>> = combine(
        allEarnings,
        allShifts,
        allFuel,
        allExpenses
    ) { earnings, shifts, fuel, expenses ->
        buildActivityList(earnings, shifts, fuel, expenses)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val calculatorData: StateFlow<CalculatorDataSnapshot> = combine(
        allEarnings,
        allShifts,
        allFuel,
        recurringCosts
    ) { earnings, shifts, fuel, recurring ->
        CalculatorDataSnapshot(
            earnings = earnings,
            shifts = shifts,
            fuel = fuel,
            recurringCosts = recurring
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CalculatorDataSnapshot())

    val dashboardState: StateFlow<DashboardUiState> = combine(
        _periodType,
        _anchorDate,
        allEarnings,
        allShifts,
        allFuel
    ) { type, anchor, earnings, shifts, fuel ->
        RawTopInputs(type, anchor, earnings, shifts, fuel)
    }.combine(
        combine(allExpenses, recurringCosts, pausedWeeks) { ex, rec, paused ->
            Triple(ex, rec, paused)
        }
    ) { top, (expenses, recurring, paused) ->
        val range = DatePeriodHelper.rangeForPeriod(top.anchor, top.type)
        val startIso = range.startIso
        val endIso = range.endIso

        val pEarnings = top.earnings.filter { it.date in startIso..endIso }
        val pShifts = top.shifts.filter { it.shift.anchorDate in startIso..endIso }
        val pFuel = top.fuel.filter { it.date in startIso..endIso }
        val pExpenses = expenses.filter { it.date in startIso..endIso }

        val metrics = Calculations.calculateMetrics(
            earnings = pEarnings,
            shifts = pShifts,
            fuelFillups = pFuel,
            expenses = pExpenses,
            recurringCosts = recurring,
            pausedWeeks = paused,
            range = range,
            periodType = top.type,
            allFuelFillups = top.fuel
        )
        val weekMonIso = DatePeriodHelper.toIsoDate(DatePeriodHelper.weekStartMonday(top.anchor))
        val weekPaused = paused.any { it.weekStartMonday == weekMonIso }

        DashboardUiState(
            periodType = top.type,
            anchorDate = top.anchor,
            metrics = metrics,
            periodActivity = buildActivityList(pEarnings, pShifts, pFuel, pExpenses),
            isCurrentWeekPaused = weekPaused
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    fun setPeriodType(type: PeriodType) {
        _periodType.value = type
    }

    fun stepPeriod(delta: Long) {
        _anchorDate.value = DatePeriodHelper.stepPeriod(_anchorDate.value, _periodType.value, delta)
    }

    fun jumpToToday() {
        _anchorDate.value = DatePeriodHelper.today()
    }

    fun toggleCurrentWeekPaused() {
        val mondayIso = DatePeriodHelper.toIsoDate(DatePeriodHelper.weekStartMonday(_anchorDate.value))
        val isPaused = pausedWeeks.value.any { it.weekStartMonday == mondayIso }
        viewModelScope.launch {
            repository.setWeekPaused(mondayIso, !isPaused)
        }
    }

    fun setWeekPaused(weekMondayIso: String, paused: Boolean) {
        viewModelScope.launch {
            repository.setWeekPaused(weekMondayIso, paused)
        }
    }

    fun saveEarning(entity: EarningsEntity) {
        viewModelScope.launch {
            if (entity.id == 0L) repository.saveEarning(entity) else repository.updateEarning(entity)
        }
    }

    fun saveEarningWithOptionalShift(
        earning: EarningsEntity,
        shift: ShiftEntity?,
        blocks: List<ShiftBlockEntity>
    ) {
        viewModelScope.launch {
            if (earning.id == 0L) repository.saveEarning(earning) else repository.updateEarning(earning)
            if (shift != null && shift.totalMinutes > 0 && blocks.isNotEmpty()) {
                repository.saveShift(shift, blocks)
            }
        }
    }

    fun deleteEarning(entity: EarningsEntity) {
        viewModelScope.launch { repository.deleteEarning(entity) }
    }

    fun saveShift(shift: ShiftEntity, blocks: List<ShiftBlockEntity>) {
        viewModelScope.launch { repository.saveShift(shift, blocks) }
    }

    fun deleteShift(shift: ShiftEntity) {
        viewModelScope.launch { repository.deleteShift(shift) }
    }

    fun saveFuel(entity: FuelFillupEntity) {
        viewModelScope.launch {
            if (entity.id == 0L) repository.saveFuel(entity) else repository.updateFuel(entity)
        }
    }

    fun deleteFuel(entity: FuelFillupEntity) {
        viewModelScope.launch { repository.deleteFuel(entity) }
    }

    fun saveExpense(entity: ExpenseEntity) {
        viewModelScope.launch {
            if (entity.id == 0L) repository.saveExpense(entity) else repository.updateExpense(entity)
        }
    }

    fun deleteExpense(entity: ExpenseEntity) {
        viewModelScope.launch { repository.deleteExpense(entity) }
    }

    fun saveRecurringCost(entity: RecurringCostEntity) {
        viewModelScope.launch {
            if (entity.id == 0L) repository.saveRecurringCost(entity) else repository.updateRecurringCost(entity)
        }
    }

    suspend fun persistReceiptUri(uri: Uri, preferredType: String): Pair<String, String>? {
        return repository.persistReceiptUri(uri, preferredType)
    }

    fun onDatabaseRestored() {
        _dbEpoch.value = _dbEpoch.value + 1
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
        }
    }

    private fun buildActivityList(
        earnings: List<EarningsEntity>,
        shifts: List<com.example.data.local.ShiftWithBlocks>,
        fuel: List<FuelFillupEntity>,
        expenses: List<ExpenseEntity>
    ): List<ActivityItem> {
        return buildList {
            earnings.forEach { add(ActivityItem.Earning(it)) }
            shifts.forEach { add(ActivityItem.Shift(it)) }
            fuel.forEach { add(ActivityItem.Fuel(it)) }
            expenses.forEach { add(ActivityItem.Expense(it)) }
        }.sortedByDescending { it.sortKey }
    }

    private data class RawTopInputs(
        val type: PeriodType,
        val anchor: LocalDate,
        val earnings: List<EarningsEntity>,
        val shifts: List<com.example.data.local.ShiftWithBlocks>,
        val fuel: List<FuelFillupEntity>
    )

    class Factory(
        private val repository: CabLedgerRepository,
        private val preferences: AppPreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository, preferences) as T
        }
    }
}
