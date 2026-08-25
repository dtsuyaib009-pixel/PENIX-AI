package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CyberCardBg
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TextPrimary

data class QuickAction(
    val title: String,
    val command: String,
    val icon: ImageVector
)

@Composable
fun CommandChips(
    onChipClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val quickActions = listOf(
        QuickAction("টর্চ জ্বালাও", "টর্চ জ্বালাও", Icons.Default.FlashlightOn),
        QuickAction("ইউটিউব খোলো", "ইউটিউব খোলো", Icons.Default.PlayArrow),
        QuickAction("ব্যাটারি চেক", "আমার ফোনের ব্যাটারি কত?", Icons.Default.BatteryChargingFull),
        QuickAction("ক্যামেরা খোলো", "ক্যামেরা খোলো", Icons.Default.CameraAlt),
        QuickAction("কল ডায়াল", "ডায়ালার খোলো", Icons.Default.Phone),
        QuickAction("৫ মিনিট টাইমার", "৫ মিনিটের টাইমার দাও", Icons.Default.Alarm),
        QuickAction("ভলিউম বাড়াও", "ভলিউম বাড়াও", Icons.Default.VolumeUp),
        QuickAction("গুগলে সার্চ", "গুগলে আজকের আবহাওয়া সার্চ করো", Icons.Default.Search)
    )

    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        quickActions.forEachIndexed { index, action ->
            AssistChip(
                onClick = { onChipClick(action.command) },
                label = { Text(action.title, color = TextPrimary, fontSize = 13.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = action.title,
                        tint = NeonCyan,
                        modifier = Modifier.size(16.dp)
                    )
                },
                shape = RoundedCornerShape(16.dp),
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = CyberCardBg,
                    labelColor = TextPrimary
                ),
                border = AssistChipDefaults.assistChipBorder(
                    borderColor = ElectricBlue.copy(alpha = 0.4f),
                    borderWidth = 1.dp,
                    enabled = true
                ),
                modifier = Modifier.testTag("quick_action_chip_$index")
            )
        }
    }
}
