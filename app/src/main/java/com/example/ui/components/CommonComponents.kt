package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.EarningsEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelFillupEntity
import com.example.data.local.ShiftWithBlocks
import com.example.domain.DatePeriodHelper
import com.example.ui.theme.AmberEarnings
import com.example.ui.theme.AmberEarningsDark
import com.example.ui.theme.CockpitBorder
import com.example.ui.theme.CockpitElevated
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.ExpenseCoralDark
import com.example.ui.theme.FixedIndigo
import com.example.ui.theme.FixedIndigoDark
import com.example.ui.theme.FuelCyan
import com.example.ui.theme.FuelCyanDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

sealed interface ActivityItem {
    val sortDate: String
    val sortKey: String

    data class Earning(val entity: EarningsEntity) : ActivityItem {
        override val sortDate: String = entity.date
        override val sortKey: String = "${entity.date}_4_${entity.id.toString().padStart(10, '0')}"
    }

    data class Shift(val entity: ShiftWithBlocks) : ActivityItem {
        override val sortDate: String = entity.shift.anchorDate
        override val sortKey: String = "${entity.shift.anchorDate}_3_${entity.shift.id.toString().padStart(10, '0')}"
    }

    data class Fuel(val entity: FuelFillupEntity) : ActivityItem {
        override val sortDate: String = entity.date
        override val sortKey: String = "${entity.date}_2_${entity.id.toString().padStart(10, '0')}"
    }

    data class Expense(val entity: ExpenseEntity) : ActivityItem {
        override val sortDate: String = entity.date
        override val sortKey: String = "${entity.date}_1_${entity.id.toString().padStart(10, '0')}"
    }
}

@Composable
fun StatusBadge(
    text: String,
    color: Color,
    containerColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(12.dp)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ActivityRowCard(
    item: ActivityItem,
    onClick: () -> Unit,
    onReceiptClick: ((uri: String, type: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val (icon, iconTint, iconBg, title, subtitle, valueText, valueColor) = when (item) {
        is ActivityItem.Earning -> {
            val e = item.entity
            val subParts = buildList {
                add(DatePeriodHelper.formatUkDate(e.date))
                if (e.milesDriven > 0.0) add(String.format(java.util.Locale.UK, "%.0f mi", e.milesDriven))
                if (e.notes.isNotBlank()) add(e.notes)
            }
            RowSpec(
                icon = Icons.Filled.AccountBalanceWallet,
                iconTint = AmberEarnings,
                iconBg = AmberEarningsDark,
                title = "${e.source} Earnings",
                subtitle = subParts.joinToString(" • "),
                valueText = DatePeriodHelper.formatGbp(e.amountGbp, showPlus = true),
                valueColor = EmeraldProfit
            )
        }
        is ActivityItem.Shift -> {
            val s = item.entity
            val firstStart = s.blocks.minOfOrNull { it.startEpochMs }
            val lastEnd = s.blocks.maxOfOrNull { it.endEpochMs }
            val timeSummary = if (firstStart != null && lastEnd != null) {
                "${DatePeriodHelper.formatEpochTime24h(firstStart)}–${DatePeriodHelper.formatEpochTime24h(lastEnd)}"
            } else {
                ""
            }
            val sub = listOf(
                DatePeriodHelper.formatUkDate(s.shift.anchorDate),
                timeSummary,
                s.shift.notes
            ).filter { it.isNotBlank() }.joinToString(" • ")
            RowSpec(
                icon = Icons.Filled.Schedule,
                iconTint = FixedIndigo,
                iconBg = FixedIndigoDark,
                title = "Shift",
                subtitle = sub,
                valueText = DatePeriodHelper.formatDuration(s.shift.totalMinutes),
                valueColor = MaterialTheme.colorScheme.onSurface
            )
        }
        is ActivityItem.Fuel -> {
            val f = item.entity
            val pPerMi = if (f.milesGained > 0.0) (f.totalGbp / f.milesGained) * 100.0 else null
            val sub = listOf(
                DatePeriodHelper.formatUkDate(f.date),
                String.format(java.util.Locale.UK, "%.1fL", f.litresAdded),
                if (f.milesGained > 0) "+${f.milesGained.toInt()} mi" else "",
                DatePeriodHelper.formatPencePerMile(pPerMi)
            ).filter { it.isNotBlank() && it != "—" }.joinToString(" • ")
            RowSpec(
                icon = Icons.Filled.LocalGasStation,
                iconTint = FuelCyan,
                iconBg = FuelCyanDark,
                title = "Fuel Fill-Up",
                subtitle = sub,
                valueText = "-${DatePeriodHelper.formatGbp(f.totalGbp)}",
                valueColor = FuelCyan
            )
        }
        is ActivityItem.Expense -> {
            val ex = item.entity
            val sub = DatePeriodHelper.formatUkDate(ex.date) + if (ex.notes.isNotBlank()) " • ${ex.notes}" else ""
            RowSpec(
                icon = Icons.Filled.ReceiptLong,
                iconTint = ExpenseCoral,
                iconBg = ExpenseCoralDark,
                title = ex.category,
                subtitle = sub,
                valueText = "-${DatePeriodHelper.formatGbp(ex.amountGbp)}",
                valueColor = ExpenseCoral
            )
        }
    }

    val isSplit = item is ActivityItem.Shift && item.entity.blocks.size > 1
    val isOvernight = item is ActivityItem.Shift && item.entity.blocks.any { it.isOvernight }
    val receiptUri = when (item) {
        is ActivityItem.Fuel -> item.entity.receiptUri
        is ActivityItem.Expense -> item.entity.receiptUri
        else -> null
    }
    val receiptType = when (item) {
        is ActivityItem.Fuel -> item.entity.receiptType ?: "JPEG"
        is ActivityItem.Expense -> item.entity.receiptType ?: "JPEG"
        else -> "JPEG"
    }
    val isNonDeductible = item is ActivityItem.Expense && !item.entity.isTaxDeductible

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("activity_item_card")
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = CockpitSurface,
        border = BorderStroke(1.dp, CockpitBorder),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isSplit || isOvernight || !receiptUri.isNullOrBlank() || isNonDeductible) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSplit) {
                            StatusBadge(
                                text = "Split ×${(item as ActivityItem.Shift).entity.blocks.size}",
                                color = FixedIndigo,
                                containerColor = FixedIndigoDark,
                                icon = Icons.Filled.CallSplit
                            )
                        }
                        if (isOvernight) {
                            StatusBadge(
                                text = "Overnight +1d",
                                color = AmberEarnings,
                                containerColor = AmberEarningsDark,
                                icon = Icons.Filled.NightsStay
                            )
                        }
                        if (!receiptUri.isNullOrBlank()) {
                            StatusBadge(
                                text = receiptType,
                                color = EmeraldProfit,
                                containerColor = CockpitElevated,
                                icon = Icons.Filled.Description,
                                modifier = Modifier.clickable {
                                    onReceiptClick?.invoke(receiptUri, receiptType)
                                }
                            )
                        }
                        if (isNonDeductible) {
                            StatusBadge(
                                text = "Personal",
                                color = TextMuted,
                                containerColor = CockpitElevated
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = valueColor
            )
        }
    }
}

private data class RowSpec(
    val icon: ImageVector,
    val iconTint: Color,
    val iconBg: Color,
    val title: String,
    val subtitle: String,
    val valueText: String,
    val valueColor: Color
)
