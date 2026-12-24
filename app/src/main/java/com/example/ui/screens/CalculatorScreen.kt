package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.DatePeriodHelper
import com.example.domain.EarningsGoalCalculator
import com.example.domain.EarningsGoalEstimate
import com.example.domain.EarningsGoalRates
import com.example.domain.GoalDataScope
import com.example.domain.GoalTargetMode
import com.example.ui.CalculatorDataSnapshot
import com.example.ui.theme.AmberEarnings
import com.example.ui.theme.AmberEarningsDark
import com.example.ui.theme.CockpitBorder
import com.example.ui.theme.CockpitElevated
import com.example.ui.theme.CockpitHigh
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.EmeraldProfitDark
import com.example.ui.theme.FixedIndigo
import com.example.ui.theme.FixedIndigoDark
import com.example.ui.theme.FuelCyan
import com.example.ui.theme.FuelCyanDark
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import java.util.Locale

private val QUICK_TARGETS = listOf(100, 150, 200, 250, 500, 1000)

@Composable
fun CalculatorScreen(
    data: CalculatorDataSnapshot,
    onAddEarnings: () -> Unit,
    onAddFuel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var scope by rememberSaveable { mutableStateOf(GoalDataScope.ALL_TIME) }
    var targetMode by rememberSaveable { mutableStateOf(GoalTargetMode.GROSS) }
    var targetText by rememberSaveable { mutableStateOf("200") }
    var includeDailyFixed by rememberSaveable { mutableStateOf(false) }

    val rates = remember(data, scope) {
        EarningsGoalCalculator.computeRates(
            allEarnings = data.earnings,
            allShifts = data.shifts,
            allFuel = data.fuel,
            recurringCosts = data.recurringCosts,
            scope = scope
        )
    }

    val targetAmount = targetText.replace(",", "").trim().toDoubleOrNull()
    val estimate = remember(targetAmount, targetMode, includeDailyFixed, rates) {
        if (targetAmount != null && targetAmount > 0.0) {
            EarningsGoalCalculator.calculateEstimate(
                targetAmountGbp = targetAmount,
                mode = targetMode,
                includeDailyFixed = includeDailyFixed && rates.dailyFixedCostGbp > 0.0,
                rates = rates
            )
        } else {
            null
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Column {
                Text(
                    text = "Goal Calculator",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Estimate hours & fuel needed from your real driving data",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Data Scope Toggle [ All Data | Last 30d | This Week ]
        item {
            ScopeSegmentedToggle(
                selected = scope,
                onSelect = { scope = it }
            )
        }

        // Target Input Card
        item {
            Surface(
                color = CockpitSurface,
                border = BorderStroke(1.dp, CockpitBorder),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Target Amount",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GoalTargetMode.entries.forEach { mode ->
                            val selected = targetMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { targetMode = mode },
                                label = {
                                    Text(
                                        text = mode.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldProfitDark,
                                    selectedLabelColor = EmeraldProfit,
                                    containerColor = CockpitElevated,
                                    labelColor = TextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = CockpitBorder,
                                    selectedBorderColor = EmeraldProfit.copy(alpha = 0.5f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("goal_mode_${mode.name.lowercase()}")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() || it == '.' }
                            if (cleaned.count { it == '.' } <= 1) {
                                targetText = cleaned
                            }
                        },
                        label = {
                            Text(
                                if (targetMode == GoalTargetMode.GROSS) {
                                    "How much do you want to earn?"
                                } else {
                                    "How much do you want left after fuel?"
                                }
                            )
                        },
                        prefix = {
                            Text(
                                text = "£ ",
                                style = MaterialTheme.typography.titleLarge,
                                color = EmeraldProfit
                            )
                        },
                        trailingIcon = {
                            if (targetText.isNotEmpty()) {
                                IconButton(
                                    onClick = { targetText = "" },
                                    modifier = Modifier.testTag("goal_clear_input")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear amount",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EmeraldProfit,
                            unfocusedBorderColor = CockpitBorder,
                            focusedContainerColor = CockpitElevated,
                            unfocusedContainerColor = CockpitElevated
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("goal_target_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QUICK_TARGETS.forEach { preset ->
                            val selected = targetText == preset.toString()
                            Surface(
                                color = if (selected) AmberEarningsDark else CockpitElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) AmberEarnings.copy(alpha = 0.6f) else CockpitBorder
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { targetText = preset.toString() }
                                    .testTag("goal_preset_$preset")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "£$preset",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) AmberEarnings else TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    if (rates.dailyFixedCostGbp > 0.0) {
                        Surface(
                            color = CockpitElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Include 1 day fixed costs",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Rental & insurance (${DatePeriodHelper.formatGbp(rates.dailyFixedCostGbp)}/day)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                Switch(
                                    checked = includeDailyFixed,
                                    onCheckedChange = { includeDailyFixed = it },
                                    modifier = Modifier.testTag("goal_include_fixed_switch")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Empty / Insufficient Data Card
        if (!rates.hasHourlyRate) {
            item {
                MissingDataCard(
                    scope = scope,
                    hasEarnings = rates.earningsCount > 0,
                    hasShifts = rates.totalMinutes > 0,
                    hasFuel = rates.hasFuelEstimate,
                    onAddEarnings = onAddEarnings,
                    onAddFuel = onAddFuel
                )
            }
        } else if (estimate != null) {
            // Hero Results Card
            item {
                GoalEstimateHeroCard(
                    estimate = estimate,
                    rates = rates,
                    onAddFuel = onAddFuel
                )
            }
        } else {
            item {
                Surface(
                    color = CockpitSurface,
                    border = BorderStroke(1.dp, CockpitBorder),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Enter a target amount above to calculate hours and fuel needed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        }

        // Based On Your Data Card
        item {
            BasedOnDataCard(rates = rates)
        }
    }
}

@Composable
private fun ScopeSegmentedToggle(
    selected: GoalDataScope,
    onSelect: (GoalDataScope) -> Unit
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
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            GoalDataScope.entries.forEach { scope ->
                val isSelected = scope == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) CockpitHigh else Color.Transparent)
                        .clickable { onSelect(scope) }
                        .testTag("goal_scope_${scope.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = scope.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) EmeraldProfit else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalEstimateHeroCard(
    estimate: EarningsGoalEstimate,
    rates: EarningsGoalRates,
    onAddFuel: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = CockpitSurface,
        border = BorderStroke(1.dp, EmeraldProfit.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("goal_result_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(EmeraldProfitDark.copy(alpha = 0.9f), CockpitSurface)
                    )
                )
                .drawBehind {
                    drawCircle(
                        color = EmeraldProfit.copy(alpha = 0.14f),
                        radius = size.width * 0.45f,
                        center = Offset(size.width * 0.85f, 0f)
                    )
                }
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (estimate.mode == GoalTargetMode.GROSS) {
                                "TO EARN ${DatePeriodHelper.formatGbp(estimate.targetAmountGbp)} GROSS"
                            } else {
                                "FOR ${DatePeriodHelper.formatGbp(estimate.targetAmountGbp)} AFTER FUEL"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                            color = EmeraldProfit
                        )
                        if (estimate.mode == GoalTargetMode.AFTER_FUEL) {
                            Text(
                                text = "Gross needed: ${DatePeriodHelper.formatGbp(estimate.grossNeededGbp)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        } else if (estimate.estimatedAfterFuelGbp != null) {
                            Text(
                                text = "Est. left after fuel: ${DatePeriodHelper.formatGbp(estimate.estimatedAfterFuelGbp)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(EmeraldProfitDark),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Calculate,
                            contentDescription = "Goal estimate",
                            tint = EmeraldProfit,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Primary split KPIs: Hours Needed | Fuel Cost
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ResultMetricTile(
                        title = "Hours Needed",
                        value = estimate.minutesNeeded?.let { DatePeriodHelper.formatDuration(it) } ?: "—",
                        subtitle = rates.grossPerHourGbp?.let { "at ${DatePeriodHelper.formatGbp(it)}/hr" } ?: "Need shifts",
                        icon = Icons.Filled.Schedule,
                        accent = FixedIndigo,
                        accentBg = FixedIndigoDark,
                        modifier = Modifier.weight(1f)
                    )
                    ResultMetricTile(
                        title = "Est. Fuel Cost",
                        value = estimate.estimatedFuelCostGbp?.let { DatePeriodHelper.formatGbp(it) } ?: "—",
                        subtitle = when {
                            estimate.estimatedLitres != null -> String.format(Locale.UK, "~%.1fL fuel", estimate.estimatedLitres)
                            rates.fuelRatioOfEarnings != null -> "${DatePeriodHelper.formatPercent(rates.fuelRatioOfEarnings * 100.0)} of gross"
                            else -> "Log a fill-up"
                        },
                        icon = Icons.Filled.LocalGasStation,
                        accent = FuelCyan,
                        accentBg = FuelCyanDark,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Secondary breakdown row
                if (estimate.estimatedMiles != null || estimate.dailyFixedIncludedGbp > 0.0 || estimate.estimatedNetAfterFixedGbp != null) {
                    Surface(
                        color = ObsidianBg.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            estimate.estimatedMiles?.let { miles ->
                                MiniBreakdownCell(
                                    label = "Est. Miles",
                                    value = String.format(Locale.UK, "%.0f mi", miles),
                                    color = AmberEarnings
                                )
                            }
                            if (estimate.dailyFixedIncludedGbp > 0.0) {
                                MiniBreakdownCell(
                                    label = "1d Fixed",
                                    value = DatePeriodHelper.formatGbp(estimate.dailyFixedIncludedGbp),
                                    color = FixedIndigo
                                )
                            }
                            estimate.estimatedNetAfterFixedGbp?.let { net ->
                                MiniBreakdownCell(
                                    label = if (estimate.dailyFixedIncludedGbp > 0.0) "Pure Profit" else "After Fuel",
                                    value = DatePeriodHelper.formatGbp(net),
                                    color = EmeraldProfit
                                )
                            }
                        }
                    }
                }

                // Helpful fuel notice when missing fuel data or using fallback
                if (estimate.fuelUnavailableReason != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = estimate.fuelUnavailableReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = FuelCyan,
                            modifier = Modifier.weight(1f)
                        )
                        if (!rates.hasFuelEstimate) {
                            OutlinedButton(
                                onClick = onAddFuel,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.padding(start = 8.dp)
                            ) {
                                Text("Add Fuel")
                            }
                        }
                    }
                } else if (rates.fuelUsesLatestFallback) {
                    Text(
                        text = "Fuel estimate uses your latest fill-up because no fill-up was logged in ${rates.scope.label}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultMetricTile(
    title: String,
    value: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    accentBg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianBg.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accentBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MiniBreakdownCell(
    label: String,
    value: String,
    color: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = color
        )
    }
}

@Composable
private fun MissingDataCard(
    scope: GoalDataScope,
    hasEarnings: Boolean,
    hasShifts: Boolean,
    hasFuel: Boolean,
    onAddEarnings: () -> Unit,
    onAddFuel: () -> Unit
) {
    Surface(
        color = CockpitSurface,
        border = BorderStroke(1.dp, CockpitBorder),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("goal_empty_state")
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(EmeraldProfitDark),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Calculate,
                    contentDescription = null,
                    tint = EmeraldProfit,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = "Need a little data first",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            val missingMessage = when {
                !hasEarnings && !hasShifts ->
                    "No earnings or shift hours logged in ${scope.label} yet. Add an earning with shift hours so CabLedger can calculate your real hourly rate."
                !hasEarnings ->
                    "Add at least one earning entry in ${scope.label} to work out your £/hr rate."
                else ->
                    "Add shift hours inside your earning entry (or as a shift) so CabLedger can calculate hours needed."
            }
            Text(
                text = missingMessage,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onAddEarnings,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldProfit),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Earnings", maxLines = 1)
                }
                if (!hasFuel) {
                    OutlinedButton(
                        onClick = onAddFuel,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.LocalGasStation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Fuel", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun BasedOnDataCard(rates: EarningsGoalRates) {
    Surface(
        color = CockpitSurface,
        border = BorderStroke(1.dp, CockpitBorder),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                Text(
                    text = "Based on Your Data (${rates.scope.label})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            RateRow(
                label = "Avg Gross Rate",
                value = rates.grossPerHourGbp?.let { "${DatePeriodHelper.formatGbp(it)}/hr" } ?: "—",
                valueColor = AmberEarnings
            )
            RateRow(
                label = "Avg Fuel Cost",
                value = DatePeriodHelper.formatPencePerMile(rates.fuelPencePerMile),
                valueColor = FuelCyan
            )
            RateRow(
                label = if (rates.fuelUsesDailyMilesMethod) "Fuel % (from Daily Miles)" else "Fuel % of Earnings",
                value = DatePeriodHelper.formatPercent(rates.fuelRatioOfEarnings?.times(100.0)),
                valueColor = FuelCyan
            )
            if (rates.earningsPerMileGbp != null) {
                RateRow(
                    label = "Avg Earnings / Mile",
                    value = "${DatePeriodHelper.formatGbp(rates.earningsPerMileGbp)}/mi",
                    valueColor = EmeraldProfit
                )
            }
            if (rates.avgPricePerLitreGbp != null) {
                RateRow(
                    label = "Avg Fuel Price",
                    value = String.format(Locale.UK, "£%.3f/L", rates.avgPricePerLitreGbp),
                    valueColor = TextSecondary
                )
            }
            if (rates.dailyFixedCostGbp > 0.0) {
                RateRow(
                    label = "Fixed Costs / Day",
                    value = "${DatePeriodHelper.formatGbp(rates.dailyFixedCostGbp)}/day",
                    valueColor = FixedIndigo
                )
            }

            Text(
                text = "Sample: ${rates.earningsCount} earnings • ${DatePeriodHelper.formatDuration(rates.totalMinutes)} shifts • ${rates.fuelCount} fill-ups",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun RateRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = valueColor
        )
    }
}
