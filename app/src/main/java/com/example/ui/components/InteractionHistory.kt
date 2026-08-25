package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.DeviceActionType
import com.example.data.models.VoiceInteraction
import com.example.ui.theme.CyberCardBg
import com.example.ui.theme.CyberNavyLight
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlowingGreen
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun InteractionHistory(
    interactions: List<VoiceInteraction>,
    onReplaySpeech: (String) -> Unit,
    onDeleteItem: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    LaunchedEffect(interactions.size) {
        if (interactions.isNotEmpty()) {
            listState.animateScrollToItem(0)
        }
    }

    if (interactions.isEmpty()) {
        Box(
            modifier = modifier.fillMaxWidth().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "কোনো পূর্ববর্তী কথোপকথন নেই। কথা বলতে মাইক স্পর্শ করুন অথবা হ্যান্ডস-ফ্রি মোড ব্যবহার করুন।",
                color = TextSecondary,
                fontSize = 13.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(interactions, key = { it.id }) { item ->
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn() + slideInVertically()
                ) {
                    InteractionCard(
                        interaction = item,
                        onReplay = { onReplaySpeech(item.aiResponse) },
                        onDelete = { onDeleteItem(item.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun InteractionCard(
    interaction: VoiceInteraction,
    onReplay: () -> Unit,
    onDelete: () -> Unit
) {
    val timeFormatted = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(interaction.timestamp))

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("interaction_card_${interaction.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CyberCardBg)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // User Query Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(ElectricBlue.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "User Voice",
                        tint = NeonCyan,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = interaction.userQuery,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = timeFormatted,
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // AI Response Row
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(NeonPurple.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "AI Assistant",
                        tint = NeonPurple,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = interaction.aiResponse,
                        color = Color(0xFFE1E7F5),
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    )

                    // Action badge if device action was executed
                    if (interaction.actionType != DeviceActionType.NONE) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = CyberNavyLight
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(GlowingGreen)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = formatActionBadge(interaction.actionType, interaction.actionParam),
                                    color = GlowingGreen,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // TTS Replay & Delete actions
                Row {
                    IconButton(
                        onClick = onReplay,
                        modifier = Modifier.size(32.dp).testTag("replay_button_${interaction.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.VolumeUp,
                            contentDescription = "Replay speech",
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(32.dp).testTag("delete_button_${interaction.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete",
                            tint = TextSecondary.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

fun formatActionBadge(type: DeviceActionType, param: String): String {
    return when (type) {
        DeviceActionType.FLASHLIGHT_ON -> "ফ্ল্যাশলাইট চালু"
        DeviceActionType.FLASHLIGHT_OFF -> "ফ্ল্যাশলাইট বন্ধ"
        DeviceActionType.OPEN_APP -> "অ্যাপ: $param"
        DeviceActionType.MAKE_CALL -> "কল ডায়াল: $param"
        DeviceActionType.OPEN_DIALER -> "ডায়ালার ওপেন"
        DeviceActionType.SEND_SMS -> "মেসেজ পাঠানো"
        DeviceActionType.OPEN_WHATSAPP -> "হোয়াটসঅ্যাপ ওপেন"
        DeviceActionType.SET_TIMER -> "টাইমার: $param"
        DeviceActionType.SET_ALARM -> "অ্যালার্ম: $param"
        DeviceActionType.SEARCH_WEB -> "ওয়েব সার্চ: $param"
        DeviceActionType.SEARCH_YOUTUBE -> "ইউটিউব: $param"
        DeviceActionType.BATTERY_STATUS -> "ব্যাটারি স্ট্যাটাস"
        DeviceActionType.OPEN_CAMERA -> "ক্যামেরা ওপেন"
        DeviceActionType.VOLUME_UP -> "সাউন্ড বৃদ্ধি"
        DeviceActionType.VOLUME_DOWN -> "সাউন্ড হ্রাস"
        DeviceActionType.MUTE_AUDIO -> "মিউট সক্রিয়"
        DeviceActionType.OPEN_SETTINGS -> "সেটিংস ওপেন"
        DeviceActionType.TAKE_NOTE -> "নোট সংরক্ষণ: $param"
        DeviceActionType.NONE -> "বার্তা"
    }
}
