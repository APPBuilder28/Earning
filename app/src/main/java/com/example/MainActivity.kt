package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.EarningsEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelFillupEntity
import com.example.data.local.ShiftWithBlocks
import com.example.ui.MainViewModel
import com.example.ui.components.ActivityItem
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.CalculatorScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ReportsExportScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.sheets.EarningsFormSheet
import com.example.ui.sheets.ExpenseFormSheet
import com.example.ui.sheets.FuelFormSheet
import com.example.ui.sheets.QuickAddMenuSheet
import com.example.ui.sheets.QuickAddOption
import com.example.ui.sheets.ShiftFormSheet
import com.example.ui.theme.CabLedgerTheme
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.EmeraldProfitDark
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextSecondary

object Routes {
    const val DASHBOARD = "dashboard"
    const val ACTIVITY = "activity"
    const val CALCULATOR = "calculator"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
}

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private sealed interface ActiveSheet {
    data object QuickAdd : ActiveSheet
    data class Earnings(val existing: EarningsEntity? = null) : ActiveSheet
    data class Shift(val existing: ShiftWithBlocks? = null) : ActiveSheet
    data class Fuel(val existing: FuelFillupEntity? = null) : ActiveSheet
    data class Expense(val existing: ExpenseEntity? = null) : ActiveSheet
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val app = application as CabLedgerApp
        MainViewModel.Factory(app.repository, app.preferences)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            CabLedgerTheme {
                CabLedgerRoot(
                    viewModel = viewModel,
                    onCloseDatabase = { (application as CabLedgerApp).closeDatabaseForRestore() }
                )
            }
        }
    }
}

@Composable
private fun CabLedgerRoot(
    viewModel: MainViewModel,
    onCloseDatabase: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.DASHBOARD

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val allActivity by viewModel.allActivity.collectAsStateWithLifecycle()
    val calculatorData by viewModel.calculatorData.collectAsStateWithLifecycle()
    val recurringCosts by viewModel.recurringCosts.collectAsStateWithLifecycle()
    val pausedWeeks by viewModel.pausedWeeks.collectAsStateWithLifecycle()
    val lastBackupIso by viewModel.lastBackupIso.collectAsStateWithLifecycle()
    val lastBackupLocation by viewModel.lastBackupLocation.collectAsStateWithLifecycle()
    val autoBackupEnabled by viewModel.autoBackupEnabled.collectAsStateWithLifecycle()

    var activeSheet by remember { mutableStateOf<ActiveSheet?>(null) }
    var previewReceipt by remember { mutableStateOf<Pair<String, String>?>(null) }

    val navItems = remember {
        listOf(
            NavDestination(Routes.DASHBOARD, "Home", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
            NavDestination(Routes.ACTIVITY, "Activity", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
            NavDestination(Routes.CALCULATOR, "Calc", Icons.Filled.Calculate, Icons.Outlined.Calculate),
            NavDestination(Routes.REPORTS, "Reports", Icons.Filled.FileDownload, Icons.Outlined.FileDownload),
            NavDestination(Routes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
        )
    }

    val openActivityForEdit: (ActivityItem) -> Unit = { item ->
        activeSheet = when (item) {
            is ActivityItem.Earning -> ActiveSheet.Earnings(item.entity)
            is ActivityItem.Shift -> ActiveSheet.Shift(item.entity)
            is ActivityItem.Fuel -> ActiveSheet.Fuel(item.entity)
            is ActivityItem.Expense -> ActiveSheet.Expense(item.entity)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        floatingActionButton = {
            if (currentRoute == Routes.DASHBOARD || currentRoute == Routes.ACTIVITY) {
                FloatingActionButton(
                    onClick = { activeSheet = ActiveSheet.QuickAdd },
                    containerColor = EmeraldProfit,
                    contentColor = ObsidianBg,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.testTag("fab_quick_add")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Add entry"
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = CockpitSurface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                navItems.forEach { dest ->
                    val selected = currentRoute == dest.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(dest.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = dest.label
                            )
                        },
                        label = { Text(dest.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = EmeraldProfit,
                            selectedTextColor = EmeraldProfit,
                            indicatorColor = EmeraldProfitDark,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary
                        ),
                        modifier = Modifier.testTag("nav_${dest.route}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.DASHBOARD
            ) {
                composable(Routes.DASHBOARD) {
                    DashboardScreen(
                        periodType = dashboardState.periodType,
                        anchorDate = dashboardState.anchorDate,
                        metrics = dashboardState.metrics,
                        recentActivity = dashboardState.periodActivity,
                        isCurrentWeekPaused = dashboardState.isCurrentWeekPaused,
                        onPeriodTypeChange = viewModel::setPeriodType,
                        onStepPeriod = viewModel::stepPeriod,
                        onJumpToday = viewModel::jumpToToday,
                        onTogglePauseWeek = viewModel::toggleCurrentWeekPaused,
                        onActivityClick = openActivityForEdit,
                        onReceiptClick = { uri, type -> previewReceipt = uri to type },
                        onViewAllActivity = {
                            navController.navigate(Routes.ACTIVITY) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onCloseDatabase = onCloseDatabase,
                        onDatabaseRestored = viewModel::onDatabaseRestored
                    )
                }

                composable(Routes.ACTIVITY) {
                    ActivityScreen(
                        allActivity = allActivity,
                        onActivityClick = openActivityForEdit,
                        onReceiptClick = { uri, type -> previewReceipt = uri to type },
                        onCloseDatabase = onCloseDatabase,
                        onDatabaseRestored = viewModel::onDatabaseRestored
                    )
                }

                composable(Routes.CALCULATOR) {
                    CalculatorScreen(
                        data = calculatorData,
                        onAddEarnings = { activeSheet = ActiveSheet.Earnings() },
                        onAddFuel = { activeSheet = ActiveSheet.Fuel() }
                    )
                }

                composable(Routes.REPORTS) {
                    ReportsExportScreen(repository = viewModel.repository)
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        recurringCosts = recurringCosts,
                        pausedWeeks = pausedWeeks,
                        lastBackupIso = lastBackupIso,
                        lastBackupLocation = lastBackupLocation,
                        autoBackupEnabled = autoBackupEnabled,
                        repository = viewModel.repository,
                        preferences = viewModel.preferences,
                        onSaveRecurringCost = viewModel::saveRecurringCost,
                        onToggleWeekPaused = viewModel::setWeekPaused,
                        onCloseDatabase = onCloseDatabase,
                        onDatabaseRestored = viewModel::onDatabaseRestored,
                        onOpenReports = {
                            navController.navigate(Routes.REPORTS) {
                                launchSingleTop = true
                            }
                        },
                        onClearAllData = viewModel::clearAllData
                    )
                }
            }
        }
    }

    // Active Modal Bottom Sheets
    when (val sheet = activeSheet) {
        ActiveSheet.QuickAdd -> {
            QuickAddMenuSheet(
                onDismiss = { activeSheet = null },
                onSelect = { option ->
                    activeSheet = when (option) {
                        QuickAddOption.EARNINGS -> ActiveSheet.Earnings()
                        QuickAddOption.SHIFT -> ActiveSheet.Shift()
                        QuickAddOption.FUEL -> ActiveSheet.Fuel()
                        QuickAddOption.EXPENSE -> ActiveSheet.Expense()
                    }
                }
            )
        }
        is ActiveSheet.Earnings -> {
            EarningsFormSheet(
                existing = sheet.existing,
                defaultDate = dashboardState.anchorDate,
                onDismiss = { activeSheet = null },
                onSave = { earning, shift, blocks ->
                    viewModel.saveEarningWithOptionalShift(earning, shift, blocks)
                    activeSheet = null
                },
                onDelete = {
                    viewModel.deleteEarning(it)
                    activeSheet = null
                }
            )
        }
        is ActiveSheet.Shift -> {
            ShiftFormSheet(
                existing = sheet.existing,
                defaultDate = dashboardState.anchorDate,
                onDismiss = { activeSheet = null },
                onSave = { s, blocks ->
                    viewModel.saveShift(s, blocks)
                    activeSheet = null
                },
                onDelete = {
                    viewModel.deleteShift(it)
                    activeSheet = null
                }
            )
        }
        is ActiveSheet.Fuel -> {
            FuelFormSheet(
                existing = sheet.existing,
                defaultDate = dashboardState.anchorDate,
                onDismiss = { activeSheet = null },
                onPersistUri = viewModel::persistReceiptUri,
                onPreviewReceipt = { path, type -> previewReceipt = path to type },
                onSave = {
                    viewModel.saveFuel(it)
                    activeSheet = null
                },
                onDelete = {
                    viewModel.deleteFuel(it)
                    activeSheet = null
                }
            )
        }
        is ActiveSheet.Expense -> {
            ExpenseFormSheet(
                existing = sheet.existing,
                defaultDate = dashboardState.anchorDate,
                onDismiss = { activeSheet = null },
                onPersistUri = viewModel::persistReceiptUri,
                onPreviewReceipt = { path, type -> previewReceipt = path to type },
                onSave = {
                    viewModel.saveExpense(it)
                    activeSheet = null
                },
                onDelete = {
                    viewModel.deleteExpense(it)
                    activeSheet = null
                }
            )
        }
        null -> Unit
    }

    // Full-Screen Receipt Preview Dialog
    previewReceipt?.let { (path, type) ->
        ReceiptPreviewDialog(
            filePath = path,
            fileType = type,
            onDismiss = { previewReceipt = null }
        )
    }
}
