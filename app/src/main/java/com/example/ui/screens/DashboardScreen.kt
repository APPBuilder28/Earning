package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.DashboardMetrics
import com.example.domain.DatePeriodHelper
import com.example.domain.PeriodType
import com.example.ui.components.ActivityItem
import com.example.ui.components.ActivityRowCard
import com.example.ui.components.ImportBackupButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberEarnings
import com.example.ui.theme.AmberEarningsDark
import com.example.ui.theme.CockpitBorder
import com.example.ui.theme.CockpitElevated
import com.example.ui.theme.CockpitHigh
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.EmeraldProfitDark
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.ExpenseCoralDark
import com.example.ui.theme.FixedIndigo
import com.example.ui.theme.FixedIndigoDark
import com.example.ui.theme.FuelCyan
import com.example.ui.theme.FuelCyanDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import java.time.LocalDate

@Composable
fun DashboardScreen(
    periodType: PeriodType,
    anchorDate: LocalDate,
    metrics: DashboardMetrics,
    recentActivity: List<ActivityItem>,
    isCurrentWeekPaused: Boolean,
    onPeriodTypeChange: (PeriodType) -> Unit,
    onStepPeriod: (Long) -> Unit,
    onJumpToday: () -> Unit,
    onTogglePauseWeek: () -> Unit,
    onActivityClick: (ActivityItem) -> Unit,
    onReceiptClick: (uri: String, type: String) -> Unit,
    onViewAllActivity: () -> Unit,
    onCloseDatabase: () -> Unit,
    onDatabaseRestored: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isTodayVisible = when (periodType) {
        PeriodType.DAILY -> anchorDate == DatePeriodHelper.today()
        PeriodType.WEEKLY -> DatePeriodHelper.weekStartMonday(anchorDate) == DatePeriodHelper.weekStartMonday(DatePeriodHelper.today())
        PeriodType.MONTHLY -> anchorDate.year == DatePeriodHelper.today().year && anchorDate.month == DatePeriodHelper.today().month
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Brand Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "CabLedger",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "UK Private Hire • Mon–Sun Weeks",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                if (!isTodayVisible) {
                    TextButton(
                        onClick = onJumpToday,
                        modifier = Modifier.testTag("jump_today_button")
                    ) {
                        Text(
                            text = "Today",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldProfit
                        )
                    }
                }
            }
        }

        // Top Segmented Toggle [ Daily | Weekly | Monthly ]
        item {
            PeriodSegmentedToggle(
                selected = periodType,
                onSelect = onPeriodTypeChange
            )
        }

        // Date Navigator with < and > arrows
        item {
            DateNavigatorBar(
                label = DatePeriodHelper.formatPeriodLabel(anchorDate, periodType),
                onPrevious = { onStepPeriod(-1) },
                onNext = { onStepPeriod(1) },
                onTapLabel = onJumpToday
            )
        }

        // Paused Week Banner (shown when viewing Weekly or Daily inside a paused week)
        if (isCurrentWeekPaused && periodType != PeriodType.MONTHLY) {
            item {
                Surface(
                    color = FixedIndigoDark,
                    border = BorderStroke(1.dp, FixedIndigo.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onTogglePauseWeek)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PauseCircle,
                                contentDescription = "Week paused",
                                tint = FixedIndigo,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Rental & insurance paused for this week",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Resume",
                            style = MaterialTheme.typography.labelLarge,
                            color = FixedIndigo
                        )
                    }
                }
            }
        }

        // Hero Pure Profit KPI Card
        item {
            HeroProfitCard(
                metrics = metrics,
                periodType = periodType
            )
        }

        // Secondary KPI Split Cards: Total Earned | Fuel Cost
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SecondaryKpiCard(
                    title = "Total Earned",
                    value = DatePeriodHelper.formatGbp(metrics.totalEarnedGbp),
                    icon = Icons.Filled.AccountBalanceWallet,
                    accentColor = AmberEarnings,
                    accentBg = AmberEarningsDark,
                    badgeText = "${metrics.earningsCount} entries",
                    modifier = Modifier.weight(1f)
                )
                SecondaryKpiCard(
                    title = "Fuel Cost",
                    value = DatePeriodHelper.formatGbp(metrics.fuelCostGbp),
                    icon = Icons.Filled.LocalGasStation,
                    accentColor = FuelCyan,
                    accentBg = FuelCyanDark,
                    badgeText = DatePeriodHelper.formatPencePerMile(metrics.avgPencePerMile),
                    highlightBadge = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Latest Cost per Mile Card (refreshes automatically after every fill-up)
        item {
            CostPerMileCard(metrics = metrics)
        }

        // Other Expenses Breakdown Card (Fixed Weekly + Variable)
        item {
            OtherExpensesBreakdownCard(
                metrics = metrics,
                periodType = periodType,
                isPaused = isCurrentWeekPaused,
                onTogglePause = if (periodType == PeriodType.WEEKLY) onTogglePauseWeek else null
            )
        }

        // Metrics Strip: Hours | Gross £/hr | Pure Profit £/hr | Fuel %
        item {
            MetricsStripCard(metrics = metrics)
        }

        // Recent Activity Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Activity",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (recentActivity.isNotEmpty()) {
                    TextButton(onClick = onViewAllActivity) {
                        Text(
                            text = "View all",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldProfit
                        )
                    }
                }
            }
        }

        if (recentActivity.isEmpty()) {
            item {
                Surface(
                    color = CockpitSurface,
                    border = BorderStroke(1.dp, CockpitBorder),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(CockpitElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DirectionsCar,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No entries in this period",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap the + button below to log earnings, shifts, fuel, or receipts — or import a backup if switching phones.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        ImportBackupButton(
                            label = "Import Backup (.zip)",
                            onCloseDatabase = onCloseDatabase,
                            onDatabaseRestored = onDatabaseRestored,
                            testTag = "dashboard_import_backup_button"
                        )
                    }
                }
            }
        } else {
            items(
                items = recentActivity,
                key = { it.sortKey }
            ) { item ->
                ActivityRowCard(
                    item = item,
                    onClick = { onActivityClick(item) },
                    onReceiptClick = onReceiptClick
                )
            }
        }
    }
}

@Composable
private fun PeriodSegmentedToggle(
    selected: PeriodType,
    onSelect: (PeriodType) -> Unit
) {
    val options = listOf(
        PeriodType.DAILY to "Daily",
        PeriodType.WEEKLY to "Weekly",
        PeriodType.MONTHLY to "Monthly"
    )
    Surface(
        color = CockpitSurface,
        border = BorderStroke(1.dp, CockpitBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { (type, label) ->
                val isSelected = selected == type
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) CockpitHigh else Color.Transparent)
                        .testTag("period_tab_${label.lowercase()}")
                        .clickable { onSelect(type) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) EmeraldProfit else TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun DateNavigatorBar(
    label: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onTapLabel: () -> Unit
) {
    Surface(
        color = CockpitSurface,
        border = BorderStroke(1.dp, CockpitBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onPrevious,
                modifier = Modifier.testTag("date_prev_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Previous period",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            AnimatedContent(
                targetState = label,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "period_date_label",
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onTapLabel)
                    .padding(vertical = 10.dp)
            ) { targetLabel ->
                Text(
                    text = targetLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onNext,
                modifier = Modifier.testTag("date_next_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Next period",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun HeroProfitCard(
    metrics: DashboardMetrics,
    periodType: PeriodType
) {
    val isPositive = metrics.pureProfitGbp >= -0.004
    val accent = if (isPositive) EmeraldProfit else ExpenseCoral
    val accentBg = if (isPositive) EmeraldProfitDark else ExpenseCoralDark
    val periodSubtitle = when (periodType) {
        PeriodType.DAILY -> "Daily Pure Profit"
        PeriodType.WEEKLY -> "Weekly Pure Profit (Mon–Sun)"
        PeriodType.MONTHLY -> "Monthly Pure Profit"
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.32f)),
        color = CockpitSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.18f), Color.Transparent),
                            center = Offset(size.width * 0.85f, size.height * 0.15f),
                            radius = size.maxDimension * 0.9f
                        )
                    )
                }
                .padding(20.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = periodSubtitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    StatusBadge(
                        text = if (isPositive) "NET +" else "NET −",
                        color = accent,
                        containerColor = accentBg,
                        icon = if (isPositive) Icons.Filled.TrendingUp else Icons.Filled.TrendingDown
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = DatePeriodHelper.formatGbp(metrics.pureProfitGbp),
                    style = MaterialTheme.typography.displayLarge,
                    color = accent,
                    modifier = Modifier.testTag("hero_pure_profit_text")
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CockpitElevated.copy(alpha = 0.8f))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Earned − (Fuel + Fixed + Variable)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Costs: -${DatePeriodHelper.formatGbp(metrics.totalAllCostsGbp)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun SecondaryKpiCard(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    accentBg: Color,
    badgeText: String,
    highlightBadge: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = CockpitSurface,
        border = BorderStroke(1.dp, CockpitBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                StatusBadge(
                    text = badgeText,
                    color = if (highlightBadge) accentColor else TextSecondary,
                    containerColor = if (highlightBadge) accentBg else CockpitElevated
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun OtherExpensesBreakdownCard(
    metrics: DashboardMetrics,
    periodType: PeriodType,
    isPaused: Boolean,
    onTogglePause: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CockpitSurface,
        border = BorderStroke(1.dp, CockpitBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ExpenseCoralDark),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ReceiptLong,
                            contentDescription = "Other Expenses",
                            tint = ExpenseCoral,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Other Expenses",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Fixed prorated + variable spend",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
                Text(
                    text = DatePeriodHelper.formatGbp(metrics.totalOtherExpensesGbp),
                    style = MaterialTheme.typography.titleLarge,
                    color = ExpenseCoral
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = FixedIndigoDark.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = when (periodType) {
                                PeriodType.DAILY -> "Fixed (÷7/day)"
                                PeriodType.WEEKLY -> "Fixed (Weekly)"
                                PeriodType.MONTHLY -> "Fixed (Active days)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = FixedIndigo
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = DatePeriodHelper.formatGbp(metrics.totalFixedCostsGbp),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Rent ${DatePeriodHelper.formatGbp(metrics.fixedVehicleRentalGbp)} • Ins ${DatePeriodHelper.formatGbp(metrics.fixedInsuranceGbp)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    color = CockpitElevated,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Variable Expenses",
                            style = MaterialTheme.typography.bodySmall,
                            color = ExpenseCoral
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = DatePeriodHelper.formatGbp(metrics.variableExpensesGbp),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${metrics.expenseCount} logged items",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
            if (onTogglePause != null && (metrics.totalFixedCostsGbp > 0 || isPaused)) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onTogglePause) {
                        Text(
                            text = if (isPaused) "Resume this week's fixed costs" else "Pause/skip this week's fixed costs",
                            style = MaterialTheme.typography.labelMedium,
                            color = FixedIndigo
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricsStripCard(metrics: DashboardMetrics) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CockpitSurface,
        border = BorderStroke(1.dp, CockpitBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MetricStripCell(
                label = "Hours",
                value = DatePeriodHelper.formatDuration(metrics.totalMinutes),
                valueColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            StripDivider()
            MetricStripCell(
                label = "Gross £/hr",
                value = DatePeriodHelper.formatGbpPerHour(metrics.totalEarnedGbp, metrics.totalMinutes).replace("/hr", ""),
                valueColor = AmberEarnings,
                modifier = Modifier.weight(1f)
            )
            StripDivider()
            MetricStripCell(
                label = "Profit £/hr",
                value = DatePeriodHelper.formatGbpPerHour(metrics.pureProfitGbp, metrics.totalMinutes).replace("/hr", ""),
                valueColor = if (metrics.pureProfitGbp >= -0.004) EmeraldProfit else ExpenseCoral,
                modifier = Modifier.weight(1f)
            )
            StripDivider()
            MetricStripCell(
                label = "Fuel %",
                value = DatePeriodHelper.formatPercent(metrics.fuelPercentOfEarnings),
                valueColor = FuelCyan,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetricStripCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CostPerMileCard(metrics: DashboardMetrics) {
    val latestText = DatePeriodHelper.formatPencePerMile(metrics.latestFillupPencePerMile)
    val periodAvgText = DatePeriodHelper.formatPencePerMile(metrics.avgPencePerMile)
    val hasLatest = metrics.latestFillupPencePerMile != null
    val hasMilesThisPeriod = metrics.totalMilesDriven > 0.0

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CockpitSurface,
        border = BorderStroke(1.dp, if (hasLatest) FuelCyan.copy(alpha = 0.35f) else CockpitBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_cost_per_mile_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(FuelCyanDark),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Speed,
                            contentDescription = "Cost per mile",
                            tint = FuelCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Cost per Mile",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val subtitle = if (hasLatest && metrics.latestFillupDate != null) {
                            val parts = buildList {
                                add("Last fill-up ${DatePeriodHelper.formatUkDate(metrics.latestFillupDate)}")
                                metrics.latestFillupMilesGained?.let { add("+${it.toInt()} mi") }
                                metrics.latestFillupMpl?.let { add(String.format(java.util.Locale.UK, "%.1f mi/L", it)) }
                            }
                            parts.joinToString(" • ")
                        } else {
                            "Refreshes automatically after each fuel fill-up"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = latestText,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (hasLatest) FuelCyan else TextMuted,
                        modifier = Modifier.testTag("home_cost_per_mile_value")
                    )
                    Text(
                        text = "Avg $periodAvgText",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }

            if (hasMilesThisPeriod) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CockpitElevated)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Business miles driven: ${metrics.totalMilesDriven.toInt()} mi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (metrics.totalEarnedGbp > 0.0) {
                        Text(
                            text = "Earned ${DatePeriodHelper.formatGbp(metrics.totalEarnedGbp / metrics.totalMilesDriven)}/mi",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberEarnings
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StripDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(30.dp)
            .background(CockpitBorder)
    )
}
