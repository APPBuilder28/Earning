package com.example.ui.sheets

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
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberEarnings
import com.example.ui.theme.AmberEarningsDark
import com.example.ui.theme.CockpitBorder
import com.example.ui.theme.CockpitElevated
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.ExpenseCoralDark
import com.example.ui.theme.FixedIndigo
import com.example.ui.theme.FixedIndigoDark
import com.example.ui.theme.FuelCyan
import com.example.ui.theme.FuelCyanDark
import com.example.ui.theme.TextSecondary

enum class QuickAddOption {
    EARNINGS,
    SHIFT,
    FUEL,
    EXPENSE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddMenuSheet(
    onDismiss: () -> Unit,
    onSelect: (QuickAddOption) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CockpitSurface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Quick Add",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Log a trip payout, shift, fuel fill-up, or scanned receipt.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))

            QuickAddRow(
                title = "+ Add Earnings",
                subtitle = "Uber, Bolt, Cash fare + optional shift hours",
                icon = Icons.Filled.AccountBalanceWallet,
                tint = AmberEarnings,
                bg = AmberEarningsDark,
                testTag = "quick_add_earnings",
                onClick = { onSelect(QuickAddOption.EARNINGS) }
            )
            QuickAddRow(
                title = "+ Add Shift",
                subtitle = "Split shifts & overnight +1 day rollover",
                icon = Icons.Filled.Schedule,
                tint = FixedIndigo,
                bg = FixedIndigoDark,
                testTag = "quick_add_shift",
                onClick = { onSelect(QuickAddOption.SHIFT) }
            )
            QuickAddRow(
                title = "+ Add Fuel Fill-Up",
                subtitle = "Tank range calculator & pence per mile",
                icon = Icons.Filled.LocalGasStation,
                tint = FuelCyan,
                bg = FuelCyanDark,
                testTag = "quick_add_fuel",
                onClick = { onSelect(QuickAddOption.FUEL) }
            )
            QuickAddRow(
                title = "+ Add Expense / Scan Receipt",
                subtitle = "ML Kit document scanner & HMRC toggle",
                icon = Icons.Filled.DocumentScanner,
                tint = ExpenseCoral,
                bg = ExpenseCoralDark,
                testTag = "quick_add_expense",
                onClick = { onSelect(QuickAddOption.EXPENSE) }
            )
        }
    }
}

@Composable
private fun QuickAddRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    bg: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = CockpitElevated,
        border = BorderStroke(1.dp, CockpitBorder),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = tint,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}
