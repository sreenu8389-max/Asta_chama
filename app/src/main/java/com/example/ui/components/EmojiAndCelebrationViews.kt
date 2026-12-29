package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.SpeakerPhone
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.ActiveEmojiReaction
import com.example.model.MatchChatMessage
import com.example.model.MatchMode
import com.example.model.VoiceParticipantState
import com.example.model.paletteForSeat
import com.example.ui.theme.BrightGold
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.CenterGoalGreen
import com.example.ui.theme.PlayerFourTeal
import com.example.ui.theme.PlayerOneCrimson
import com.example.ui.theme.PlayerThreeAmber
import com.example.ui.theme.PlayerTwoSapphire
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val JIGGY_REACTIONS = listOf("👏", "🔥", "🎉", "😂", "😮", "👑", "🤝", "🍀")

@Composable
fun CollapsibleEmojiPickerButton(
    onSendEmoji: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            onClick = { expanded = !expanded },
            shape = CircleShape,
            color = if (expanded) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
            },
            border = BorderStroke(
                width = 1.dp,
                color = if (expanded) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                }
            ),
            modifier = Modifier
                .size(48.dp)
                .testTag("emoji_picker_toggle")
                .semantics { contentDescription = "Open emoji reactions" }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(text = "😊", fontSize = 20.sp)
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(18.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.testTag("emoji_picker_popup")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                JIGGY_REACTIONS.chunked(4).forEachIndexed { rowIdx, rowEmojis ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        rowEmojis.forEachIndexed { colIdx, emoji ->
                            val idx = rowIdx * 4 + colIdx
                            Surface(
                                onClick = {
                                    expanded = false
                                    onSendEmoji(emoji)
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("emoji_btn_$idx")
                                    .semantics { contentDescription = "Send $emoji reaction" }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(text = emoji, fontSize = 20.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingEmojiOverlay(
    reactions: List<ActiveEmojiReaction>,
    matchMode: MatchMode,
    modifier: Modifier = Modifier
) {
    if (reactions.isEmpty()) return

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter
    ) {
        reactions.forEachIndexed { index, reaction ->
            key(reaction.id) {
                val progress = remember { Animatable(0f) }
                val popScale = remember { Animatable(0.4f) }

                LaunchedEffect(reaction.id) {
                    launch {
                        popScale.animateTo(1.15f, spring(dampingRatio = 0.45f, stiffness = 420f))
                        popScale.animateTo(1.0f, tween(220))
                    }
                    progress.animateTo(1f, tween(durationMillis = 2900, easing = FastOutSlowInEasing))
                }

                val seatColor = paletteForSeat(reaction.senderSeat, matchMode).main
                val laneSpread = ((index % 5) - 2) * 52
                val yTravel = (-20f - progress.value * 210f).roundToInt()
                val swayX = (laneSpread + sin(progress.value * PI * 2.5) * 16).roundToInt()
                val fade = if (progress.value < 0.72f) 1f else ((1f - progress.value) / 0.28f).coerceIn(0f, 1f)

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    border = BorderStroke(1.5.dp, seatColor),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .padding(bottom = 18.dp)
                        .offset { IntOffset(swayX, yTravel) }
                        .scale(popScale.value)
                        .alpha(fade)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(text = reaction.emoji, fontSize = 20.sp)
                        Text(
                            text = reaction.senderName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = seatColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private val QUICK_CHAT_PHRASES = listOf(
    "Good move!",
    "Nice kill!",
    "Your turn!",
    "Well played!",
    "Haha!",
    "Rematch?"
)

@Composable
private fun CompactVoicePillButton(
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    contentDesc: String,
    testTagName: String,
    badgeCount: Int = 0,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = contentDesc }
            .testTag(testTagName),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = containerColor,
            contentColor = contentColor,
            border = BorderStroke(1.dp, contentColor.copy(alpha = 0.22f))
        ) {
            Row(
                modifier = Modifier
                    .height(34.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                content()
            }
        }
        if (badgeCount > 0) {
            Surface(
                shape = CircleShape,
                color = Color(0xFFD32F2F),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
            ) {
                Text(
                    text = if (badgeCount > 9) "9+" else "$badgeCount",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
fun OnlineVoiceChatBar(
    isMicMuted: Boolean,
    isSpeakerMuted: Boolean,
    isLoudspeakerEnabled: Boolean = true,
    isPremiumSubscribed: Boolean = true,
    unreadChatCount: Int = 0,
    voiceParticipants: List<VoiceParticipantState>,
    matchMode: MatchMode,
    onToggleMic: (hasRecordPermission: Boolean) -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleLoudspeaker: () -> Unit = {},
    onOpenChat: () -> Unit = {},
    onOpenPremium: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (isMicMuted && isPremiumSubscribed) {
            onToggleMic(granted)
        }
    }

    val infinite = rememberInfiniteTransition(label = "voice_pulse")
    val speakPulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(450), RepeatMode.Reverse),
        label = "speak_scale"
    )

    val proLockedCd = stringResource(R.string.online_chat_pro_locked_cd)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        border = if (!isPremiumSubscribed) {
            BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.65f))
        } else null,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isPremiumSubscribed) Icons.Rounded.GraphicEq else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = when {
                            !isPremiumSubscribed -> BurnishedGold
                            isMicMuted -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> CenterGoalGreen
                        },
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = when {
                            !isPremiumSubscribed -> "Voice & Chat"
                            isMicMuted -> "Voice"
                            else -> "Live"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            !isPremiumSubscribed -> MaterialTheme.colorScheme.onSurface
                            isMicMuted -> MaterialTheme.colorScheme.onSurface
                            else -> CenterGoalGreen
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!isPremiumSubscribed) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = BurnishedGold.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.7f))
                        ) {
                            Text(
                                text = stringResource(R.string.online_chat_pro_badge),
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = BurnishedGold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactVoicePillButton(
                        onClick = {
                            if (!isPremiumSubscribed) {
                                onOpenPremium()
                            } else if (isMicMuted) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    onToggleMic(true)
                                } else {
                                    try {
                                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } catch (_: Throwable) {
                                        onToggleMic(false)
                                    }
                                }
                            } else {
                                onToggleMic(true)
                            }
                        },
                        containerColor = when {
                            !isPremiumSubscribed -> MaterialTheme.colorScheme.surface
                            isMicMuted -> MaterialTheme.colorScheme.surface
                            else -> CenterGoalGreen
                        },
                        contentColor = when {
                            !isPremiumSubscribed -> BurnishedGold
                            isMicMuted -> Color(0xFFC62828)
                            else -> Color.White
                        },
                        contentDesc = when {
                            !isPremiumSubscribed -> proLockedCd
                            isMicMuted -> "Unmute microphone"
                            else -> "Mute microphone"
                        },
                        testTagName = "voice_mic_toggle_button"
                    ) {
                        Icon(
                            imageVector = when {
                                !isPremiumSubscribed -> Icons.Rounded.Lock
                                isMicMuted -> Icons.Rounded.MicOff
                                else -> Icons.Rounded.Mic
                            },
                            contentDescription = null,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (!isPremiumSubscribed) "Mic" else if (isMicMuted) "Muted" else "Mic",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    if (isPremiumSubscribed) {
                        val speakerActive = isLoudspeakerEnabled && !isSpeakerMuted
                        CompactVoicePillButton(
                            onClick = onToggleLoudspeaker,
                            containerColor = if (speakerActive) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            contentColor = if (speakerActive) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            contentDesc = if (isLoudspeakerEnabled) {
                                "Loudspeaker on, tap to switch to earpiece"
                            } else {
                                "Earpiece mode, tap to enable loudspeaker"
                            },
                            testTagName = "voice_loudspeaker_toggle_button"
                        ) {
                            Icon(
                                imageVector = if (isLoudspeakerEnabled) Icons.Rounded.SpeakerPhone else Icons.Rounded.PhoneInTalk,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isLoudspeakerEnabled) "Spk" else "Ear",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        CompactVoicePillButton(
                            onClick = onToggleSpeaker,
                            containerColor = if (isSpeakerMuted) Color(0xFFFFEBEE) else MaterialTheme.colorScheme.surface,
                            contentColor = if (isSpeakerMuted) Color(0xFFC62828) else MaterialTheme.colorScheme.primary,
                            contentDesc = if (isSpeakerMuted) "Unmute room audio" else "Mute room audio",
                            testTagName = "voice_speaker_toggle_button"
                        ) {
                            Icon(
                                imageVector = if (isSpeakerMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isSpeakerMuted) "Off" else "Audio",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    CompactVoicePillButton(
                        onClick = {
                            if (isPremiumSubscribed) onOpenChat() else onOpenPremium()
                        },
                        containerColor = if (isPremiumSubscribed) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        contentColor = if (isPremiumSubscribed) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            BurnishedGold
                        },
                        contentDesc = if (isPremiumSubscribed) {
                            stringResource(R.string.online_chat_open_cd)
                        } else {
                            proLockedCd
                        },
                        testTagName = "match_chat_open_button",
                        badgeCount = if (isPremiumSubscribed) unreadChatCount else 0
                    ) {
                        Icon(
                            imageVector = if (isPremiumSubscribed) Icons.AutoMirrored.Rounded.Chat else Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Chat",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }

            if (isPremiumSubscribed && voiceParticipants.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    voiceParticipants.forEach { vp ->
                        val seatColor = paletteForSeat(vp.resolvedSeat(), matchMode).main
                        val speakingNow = vp.isSpeaking && !vp.isMicMuted
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (speakingNow) 1.5.dp else 1.dp,
                                color = if (speakingNow) CenterGoalGreen else seatColor.copy(alpha = 0.4f)
                            ),
                            modifier = if (speakingNow) Modifier.scale(speakPulse) else Modifier
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (vp.isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                    contentDescription = null,
                                    tint = if (vp.isMicMuted) MaterialTheme.colorScheme.onSurfaceVariant else CenterGoalGreen,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = vp.displayName,
                                    fontSize = 10.sp,
                                    fontWeight = if (speakingNow) FontWeight.Bold else FontWeight.Medium,
                                    color = seatColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnlineMatchChatSheet(
    messages: List<MatchChatMessage>,
    localUserUid: String?,
    matchMode: MatchMode,
    onSendMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draftText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("online_match_chat_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.online_chat_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = BurnishedGold.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = stringResource(R.string.online_chat_pro_badge),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BurnishedGold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("match_chat_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_dialog)
                    )
                }
            }

            if (messages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.online_chat_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 270.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(messages, key = { it.id.ifBlank { "${it.senderUid}_${it.message}" } }) { msg ->
                        val isMe = localUserUid != null && msg.senderUid == localUserUid
                        val seatColor = paletteForSeat(msg.resolvedSeat(), matchMode).main
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 14.dp,
                                    topEnd = 14.dp,
                                    bottomStart = if (isMe) 14.dp else 4.dp,
                                    bottomEnd = if (isMe) 4.dp else 14.dp
                                ),
                                color = if (isMe) {
                                    seatColor.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
                                },
                                border = BorderStroke(1.dp, seatColor.copy(alpha = 0.45f)),
                                modifier = Modifier.widthIn(max = 280.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = if (isMe) "${msg.senderName} (You)" else msg.senderName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = seatColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = msg.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quick-chat chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QUICK_CHAT_PHRASES.forEachIndexed { idx, phrase ->
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(role = Role.Button) { onSendMessage(phrase) }
                            .testTag("quick_chat_chip_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        ) {
                            Text(
                                text = phrase,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Message composer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { if (it.length <= 200) draftText = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.online_chat_placeholder),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            val trimmed = draftText.trim()
                            if (trimmed.isNotEmpty()) {
                                onSendMessage(trimmed)
                                draftText = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("match_chat_input")
                )
                IconButton(
                    onClick = {
                        val trimmed = draftText.trim()
                        if (trimmed.isNotEmpty()) {
                            onSendMessage(trimmed)
                            draftText = ""
                        }
                    },
                    enabled = draftText.isNotBlank(),
                    modifier = Modifier.testTag("match_chat_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.online_chat_send_cd),
                        tint = if (draftText.isNotBlank()) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun WinnerCelebrationStage(
    winnerColor: Color,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "winner_celebration")
    val confettiProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "confetti_fall"
    )
    val sunburstAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "sunburst_spin"
    )
    val trophyBounce by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "trophy_pulse"
    )

    val confettiPalette = remember(winnerColor) {
        listOf(
            BrightGold,
            winnerColor,
            CenterGoalGreen,
            PlayerOneCrimson,
            PlayerTwoSapphire,
            PlayerThreeAmber,
            PlayerFourTeal
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(132.dp)
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(
                        BrightGold.copy(alpha = 0.25f),
                        winnerColor.copy(alpha = 0.08f),
                        Color.Transparent
                    )
                ),
                shape = RoundedCornerShape(18.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            // Rotating golden rays
            val rayCount = 12
            for (i in 0 until rayCount) {
                val deg = sunburstAngle + i * (360f / rayCount)
                val rad = (deg * PI / 180.0).toFloat()
                val end = Offset(
                    center.x + cos(rad) * size.minDimension * 0.62f,
                    center.y + sin(rad) * size.minDimension * 0.62f
                )
                drawLine(
                    color = BrightGold.copy(alpha = 0.22f),
                    start = center,
                    end = end,
                    strokeWidth = 6f
                )
            }

            // Falling & tumbling confetti particles
            val particleCount = 26
            for (i in 0 until particleCount) {
                val seed = (i * 73 + 19) % 100
                val xFrac = ((seed * 13 + 7) % 100) / 100f
                val phase = (confettiProgress + (i * 0.137f)) % 1f
                val px = size.width * xFrac + sin(phase * PI * 4 + i).toFloat() * 14f
                val py = -12f + phase * (size.height + 24f)
                val pColor = confettiPalette[i % confettiPalette.size]
                val rot = (phase * 540f + i * 35f) % 360f
                rotate(degrees = rot, pivot = Offset(px, py)) {
                    drawRoundRect(
                        color = pColor.copy(alpha = (1f - phase * 0.25f).coerceIn(0f, 1f)),
                        topLeft = Offset(px - 5f, py - 3f),
                        size = Size(10f, 6f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                }
            }
        }

        Surface(
            shape = CircleShape,
            color = Color(0xFFFFF8E1),
            border = BorderStroke(3.dp, BrightGold),
            shadowElevation = 8.dp,
            modifier = Modifier
                .size(76.dp)
                .scale(trophyBounce)
                .rotate((trophyBounce - 1.0f) * 35f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = "Winner Trophy Celebration",
                    tint = BrightGold,
                    modifier = Modifier.size(48.dp)
                )
            }
        }
    }
}
