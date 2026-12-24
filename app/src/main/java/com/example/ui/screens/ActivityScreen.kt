package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.DatePeriodHelper
import com.example.ui.components.ActivityItem
import com.example.ui.components.ActivityRowCard
import com.example.ui.components.ImportBackupButton
import com.example.ui.theme.CockpitBorder
import com.example.ui.theme.CockpitElevated
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.EmeraldProfitDark
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.FixedIndigo
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

enum class ActivityFilter(val label: String) {
    ALL("All"),
    EARNINGS("Earnings"),
    SHIFTS("Shifts"),
    FUEL("Fuel"),
    EXPENSES("Expenses")
}

private data class DateGroup(
    val dateIso: String,
    val items: List<ActivityItem>,
    val earnedGbp: Double,
    val spentGbp: Double,
    val totalMinutes: Int,
    val totalMiles: Double
) {
    val netGbp: Double get() = earnedGbp - spentGbp
}

@Composable
fun ActivityScreen(
    allActivity: List<ActivityItem>,
    onActivityClick: (ActivityItem) -> Unit,
    onReceiptClick: (uri: String, type: String) -> Unit,
    onCloseDatabase: () -> Unit,
    onDatabaseRestored: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(ActivityFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    val expandedDates = remember { mutableStateMapOf<String, Boolean>() }

    val dateGroups = remember(allActivity, selectedFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        val filtered = allActivity.filter { item ->
            val matchesType = when (selectedFilter) {
                ActivityFilter.ALL -> true
                ActivityFilter.EARNINGS -> item is ActivityItem.Earning
                ActivityFilter.SHIFTS -> item is ActivityItem.Shift
                ActivityFilter.FUEL -> item is ActivityItem.Fuel
                ActivityFilter.EXPENSES -> item is ActivityItem.Expense
            }
            if (!matchesType) return@filter false
            if (q.isEmpty()) return@filter true
            when (item) {
                is ActivityItem.Earning ->
                    item.entity.source.lowercase().contains(q) ||
                        item.entity.notes.lowercase().contains(q) ||
                        item.entity.date.contains(q)
                is ActivityItem.Shift ->
                    item.entity.shift.notes.lowercase().contains(q) ||
                        item.entity.shift.anchorDate.contains(q)
                is ActivityItem.Fuel ->
                    item.entity.date.contains(q) || "fuel".contains(q)
                is ActivityItem.Expense ->
                    item.entity.category.lowercase().contains(q) ||
                        item.entity.notes.lowercase().contains(q) ||
                        item.entity.date.contains(q)
            }
        }

        filtered
            .groupBy { it.sortDate }
            .entries
            .sortedByDescending { it.key }
            .map { (dateIso, items) ->
                val earned = items.filterIsInstance<ActivityItem.Earning>().sumOf { it.entity.amountGbp }
                val miles = items.filterIsInstance<ActivityItem.Earning>().sumOf { it.entity.milesDriven.coerceAtLeast(0.0) }
                val fuel = items.filterIsInstance<ActivityItem.Fuel>().sumOf { it.entity.totalGbp }
                val expenses = items.filterIsInstance<ActivityItem.Expense>().sumOf { it.entity.amountGbp }
                val minutes = items.filterIsInstance<ActivityItem.Shift>().sumOf { it.entity.shift.totalMinutes }
                DateGroup(
                    dateIso = dateIso,
                    items = items.sortedByDescending { it.sortKey },
                    earnedGbp = earned,
                    spentGbp = fuel + expenses,
                    totalMinutes = minutes,
                    totalMiles = miles
                )
            }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Column {
            Text(
                text = "Activity by Date",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "${dateGroups.size} dates • Tap a date to view earnings, shifts, fuel & expenses",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search source, category, note, or date...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("activity_search_input")
        )
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(ActivityFilter.entries) { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text(filter.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldProfitDark,
                        selectedLabelColor = EmeraldProfit,
                        containerColor = CockpitElevated
                    )
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp)
        ) {
            if (dateGroups.isEmpty()) {
                item {
                    Surface(
                        color = CockpitSurface,
                        border = BorderStroke(1.dp, CockpitBorder),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(CockpitElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CalendarToday,
                                    contentDescription = null,
                                    tint = TextMuted,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Text(
                                text = if (allActivity.isEmpty()) "No activity logged yet" else "No matching dates found",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (allActivity.isEmpty()) {
                                    "Tap + to log earnings, shifts, fuel, or expenses, or import a backup ZIP if switching phones."
                                } else {
                                    "Try clearing your search or choosing a different filter."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                            if (allActivity.isEmpty()) {
                                ImportBackupButton(
                                    label = "Import Backup (.zip)",
                                    onCloseDatabase = onCloseDatabase,
                                    onDatabaseRestored = onDatabaseRestored,
                                    testTag = "activity_import_backup_button"
                                )
                            }
                        }
                    }
                }
            } else {
                items(dateGroups, key = { it.dateIso }) { group ->
                    val autoExpand = searchQuery.isNotBlank()
                    val isExpanded = if (autoExpand) true else (expandedDates[group.dateIso] ?: false)
                    DateAccordionCard(
                        group = group,
                        isExpanded = isExpanded,
                        onToggle = {
                            expandedDates[group.dateIso] = !(expandedDates[group.dateIso] ?: false)
                        },
                        onActivityClick = onActivityClick,
                        onReceiptClick = onReceiptClick
                    )
                }
            }
        }
    }
}

@Composable
private fun DateAccordionCard(
    group: DateGroup,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onActivityClick: (ActivityItem) -> Unit,
    onReceiptClick: (uri: String, type: String) -> Unit
) {
    val parsedDate = remember(group.dateIso) { DatePeriodHelper.parseIsoDate(group.dateIso) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        label = "date_chevron_rotation"
    )

    Surface(
        color = CockpitSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isExpanded) EmeraldProfit.copy(alpha = 0.4f) else CockpitBorder
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("activity_date_card_${group.dateIso}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Clickable Date Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isExpanded) EmeraldProfitDark else CockpitElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarToday,
                        contentDescription = null,
                        tint = if (isExpanded) EmeraldProfit else TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = DatePeriodHelper.formatDayWithUkDate(parsedDate),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    val summaryParts = buildList {
                        add("${group.items.size} ${if (group.items.size == 1) "entry" else "entries"}")
                        if (group.totalMinutes > 0) add(DatePeriodHelper.formatDuration(group.totalMinutes))
                        if (group.totalMiles > 0) add("${group.totalMiles.toInt()} mi")
                        if (group.spentGbp > 0) add("-${DatePeriodHelper.formatGbp(group.spentGbp)}")
                    }
                    Text(
                        text = summaryParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = DatePeriodHelper.formatGbp(group.netGbp, showPlus = group.netGbp > 0),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = when {
                            group.netGbp > 0.004 -> EmeraldProfit
                            group.netGbp < -0.004 -> ExpenseCoral
                            else -> if (group.totalMinutes > 0) FixedIndigo else TextSecondary
                        }
                    )
                    if (group.earnedGbp > 0) {
                        Text(
                            text = "In ${DatePeriodHelper.formatGbp(group.earnedGbp)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Collapse date details" else "Expand date details",
                    tint = TextSecondary,
                    modifier = Modifier
                        .size(24.dp)
                        .rotate(chevronRotation)
                )
            }

            // Expandable Dropdown Content showing all entries for that date
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = CockpitBorder, modifier = Modifier.padding(bottom = 2.dp))
                    group.items.forEach { entry ->
                        ActivityRowCard(
                            item = entry,
                            onClick = { onActivityClick(entry) },
                            onReceiptClick = onReceiptClick
                        )
                    }
                }
            }
        }
    }
}
