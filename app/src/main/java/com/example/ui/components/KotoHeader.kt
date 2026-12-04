package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.InstrumentSerifFontFamily
import com.example.ui.theme.KotoEditorialTheme
import com.example.ui.theme.LocalKotoPalette
import com.example.ui.theme.PlusJakartaSansFontFamily

@Composable
fun KotoHeader(
    roomTitle: String,
    roomSubtitle: String,
    inviteCode: String,
    hasCompanionBots: Boolean,
    currentTheme: KotoEditorialTheme,
    isPlaying: Boolean,
    friendAuraOn: Boolean,
    inRoomSearchOpen: Boolean,
    inRoomSearchQuery: String,
    mayaKnockSeed: Long,
    aaravKnockSeed: Long,
    onBackToInbox: () -> Unit,
    onToggleInRoomSearch: () -> Unit,
    onInRoomSearchQueryChanged: (String) -> Unit,
    onShareInviteCode: () -> Unit,
    onPresenceTap: (String) -> Unit,
    onToggleAudio: () -> Unit,
    onCycleTheme: () -> Unit,
    onToggleFriendAura: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKotoPalette.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // Row 1: Back to Inbox + Editorial Room Title + Search + QR Code + Optional Bot Presence Dots
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onBackToInbox,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(palette.surfaceSolid)
                            .testTag("back_to_inbox_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_to_inbox),
                            tint = palette.ink,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = roomTitle.ifBlank { stringResource(R.string.brand_title) },
                                fontFamily = InstrumentSerifFontFamily,
                                fontSize = 22.sp,
                                letterSpacing = 0.04.em,
                                color = palette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = roomSubtitle.ifBlank { stringResource(R.string.brand_subtitle) },
                            fontFamily = InstrumentSerifFontFamily,
                            fontStyle = FontStyle.Italic,
                            fontSize = 12.5.sp,
                            color = palette.ink.copy(alpha = 0.62f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // In-Room Search Button + Invite Code / QR Card + Optional Sample Bot Presence Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleInRoomSearch,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(
                                if (inRoomSearchOpen) palette.accent.copy(alpha = 0.16f)
                                else palette.surfaceSolid
                            )
                            .testTag("in_room_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = stringResource(R.string.search_messages),
                            tint = if (inRoomSearchOpen) palette.accent else palette.ink,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    if (inviteCode.isNotBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = palette.surfaceSolid,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onShareInviteCode)
                                .testTag("room_invite_code_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = stringResource(R.string.share_invite_code),
                                    tint = palette.accent,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = inviteCode,
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 9.5.sp,
                                    color = palette.ink
                                )
                            }
                        }
                    }

                    if (hasCompanionBots) {
                        PresenceKnockPill(
                            friendId = "maya",
                            name = stringResource(R.string.friend_maya),
                            dotColor = palette.accent,
                            isPulsing = true,
                            knockSeed = mayaKnockSeed,
                            onClick = { onPresenceTap("maya") },
                            modifier = Modifier.testTag("presence_maya_button")
                        )
                        PresenceKnockPill(
                            friendId = "aarav",
                            name = stringResource(R.string.friend_aarav),
                            dotColor = palette.friendColor,
                            isPulsing = false,
                            knockSeed = aaravKnockSeed,
                            onClick = { onPresenceTap("aarav") },
                            modifier = Modifier.testTag("presence_aarav_button")
                        )
                    }
                }
            }

            // Collapsible In-Room Search Bar
            AnimatedVisibility(visible = inRoomSearchOpen) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = palette.surfaceSolid,
                    border = BorderStroke(1.dp, palette.accent)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (inRoomSearchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.search_in_room_hint),
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontSize = 12.5.sp,
                                    color = palette.inkMuted
                                )
                            }
                            BasicTextField(
                                value = inRoomSearchQuery,
                                onValueChange = onInRoomSearchQueryChanged,
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontSize = 12.5.sp,
                                    color = palette.ink
                                ),
                                cursorBrush = SolidColor(palette.accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("in_room_search_input")
                            )
                        }
                        IconButton(
                            onClick = onToggleInRoomSearch,
                            modifier = Modifier.size(22.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = null,
                                tint = palette.inkMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Row 2: Compact Ambient Pill (Audio + Theme Switcher) + Friend Aura Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = CircleShape,
                    color = palette.surfaceSolid,
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(palette.accent.copy(alpha = 0.14f))
                                .clickable(onClick = onToggleAudio)
                                .testTag("audio_play_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = stringResource(R.string.play_pause_ambient),
                                tint = palette.accent,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        EqualizerBars(
                            isPlaying = isPlaying,
                            color = palette.accent
                        )

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onCycleTheme)
                                .padding(vertical = 2.dp)
                                .testTag("cycle_theme_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = currentTheme.themeName,
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp,
                                    color = palette.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = " · ",
                                    fontSize = 11.sp,
                                    color = palette.ink.copy(alpha = 0.45f)
                                )
                                Text(
                                    text = currentTheme.trackName,
                                    fontFamily = InstrumentSerifFontFamily,
                                    fontStyle = FontStyle.Italic,
                                    fontSize = 13.5.sp,
                                    color = palette.ink.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.UnfoldMore,
                                contentDescription = stringResource(R.string.switch_ambient_theme),
                                tint = palette.ink.copy(alpha = 0.5f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                // Friend Aura Toggle Button
                val auraBorderColor = if (friendAuraOn) palette.accent else palette.border
                Surface(
                    shape = CircleShape,
                    color = palette.surfaceSolid,
                    border = BorderStroke(1.dp, auraBorderColor),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onToggleFriendAura)
                        .testTag("friend_aura_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.5.dp)
                                .clip(CircleShape)
                                .background(
                                    palette.accent.copy(alpha = if (friendAuraOn) 1f else 0.45f)
                                )
                        )
                        Text(
                            text = stringResource(R.string.friend_aura),
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.5.sp,
                            color = palette.ink
                        )
                    }
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = palette.border)
    }
}

@Composable
private fun PresenceKnockPill(
    friendId: String,
    name: String,
    dotColor: androidx.compose.ui.graphics.Color,
    isPulsing: Boolean,
    knockSeed: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKotoPalette.current
    val knockProgress = remember { Animatable(1f) }

    LaunchedEffect(knockSeed) {
        if (knockSeed > 0L) {
            knockProgress.snapTo(0f)
            knockProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing)
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "ping_$friendId")
    val pingScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 2.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ping_scale"
    )
    val pingAlpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ping_alpha"
    )

    val accentColor = palette.accent
    Box(
        modifier = modifier
            .drawBehind {
                val p = knockProgress.value
                if (p < 1f) {
                    val scale = 0.9f + p * 0.95f
                    val alpha = (1f - p) * 0.85f
                    drawCircle(
                        color = accentColor.copy(alpha = alpha),
                        radius = (size.maxDimension / 2f) * scale,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
            .clip(CircleShape)
            .background(palette.surfaceSolid)
            .border(1.dp, palette.border, CircleShape)
            .clickable(onClick = onClick)
            .padding(start = 7.dp, end = 9.dp, top = 4.dp, bottom = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier.size(7.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isPulsing) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .scale(pingScale)
                            .clip(CircleShape)
                            .background(dotColor.copy(alpha = pingAlpha))
                    )
                }
                Box(
                    modifier = Modifier
                        .size(6.5.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = name,
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 10.5.sp,
                color = palette.ink
            )
        }
    }
}

@Composable
private fun EqualizerBars(
    isPlaying: Boolean,
    color: androidx.compose.ui.graphics.Color
) {
    val infiniteTransition = rememberInfiniteTransition(label = "eq_bars")
    val delays = listOf(0, 190, 360, 120)
    Row(
        modifier = Modifier.height(13.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        delays.forEachIndexed { index, delayMs ->
            val scaleY by infiniteTransition.animateFloat(
                initialValue = 0.28f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 525,
                        delayMillis = delayMs,
                        easing = FastOutSlowInEasing
                    ),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "eq_bar_$index"
            )
            val fraction = if (isPlaying) scaleY else 0.32f
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight(fraction)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}
