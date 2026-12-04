package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.MessageMode
import com.example.model.ReplyQuote
import com.example.ui.theme.InstrumentSerifFontFamily
import com.example.ui.theme.LocalKotoPalette
import com.example.ui.theme.PlusJakartaSansFontFamily
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun KotoComposer(
    messageInput: String,
    selectedTone: MessageMode,
    liveInkEnabled: Boolean,
    replyTo: ReplyQuote?,
    onInputChanged: (String) -> Unit,
    onSelectTone: (MessageMode) -> Unit,
    onCycleToneStyle: () -> Unit,
    onToggleLiveInk: () -> Unit,
    onClearReply: () -> Unit,
    onSendMessage: (MessageMode) -> Unit,
    onGestureHudDirectionChanged: () -> Unit,
    onInputPositioned: (Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKotoPalette.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var isHoldingSend by remember { mutableStateOf(false) }
    var gestureMode by remember { mutableStateOf(MessageMode.NORMAL) }
    var lastSendTapTime by remember { mutableLongStateOf(0L) }
    var singleTapJob by remember { mutableStateOf<Job?>(null) }

    val dragThresholdPx = with(density) { 26.dp.toPx() }
    val diagThresholdPx = with(density) { 20.dp.toPx() }

    // Dynamic Font Style for the text input box based on selectedTone
    val inputFontFamily = when (selectedTone) {
        MessageMode.NORMAL, MessageMode.SLAM -> PlusJakartaSansFontFamily
        MessageMode.WHISPER, MessageMode.RESONATE -> InstrumentSerifFontFamily
    }
    val inputFontStyle = when (selectedTone) {
        MessageMode.WHISPER, MessageMode.RESONATE -> FontStyle.Italic
        MessageMode.NORMAL, MessageMode.SLAM -> FontStyle.Normal
    }
    val inputFontWeight = when (selectedTone) {
        MessageMode.SLAM -> FontWeight.Bold
        MessageMode.NORMAL, MessageMode.WHISPER, MessageMode.RESONATE -> FontWeight.Normal
    }
    val inputFontSize = when (selectedTone) {
        MessageMode.NORMAL -> 14.5.sp
        MessageMode.SLAM -> 15.5.sp
        MessageMode.WHISPER -> 18.sp
        MessageMode.RESONATE -> 19.sp
    }
    val inputTextColor = when (selectedTone) {
        MessageMode.WHISPER -> palette.ink.copy(alpha = 0.76f)
        MessageMode.RESONATE -> palette.ink
        MessageMode.SLAM -> palette.ink
        MessageMode.NORMAL -> palette.ink
    }

    Box(modifier = modifier.fillMaxWidth()) {
        // Directional Gesture HUD floating above the right side of the composer while holding Send
        AnimatedVisibility(
            visible = isHoldingSend,
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.86f, animationSpec = tween(180)),
            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.86f, animationSpec = tween(120)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(y = (-118).dp)
                .padding(end = 14.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GestureHudPill(
                    symbol = "↑",
                    label = stringResource(R.string.tone_slam),
                    isActive = gestureMode == MessageMode.SLAM,
                    isSerifItalic = false,
                    isBold = true
                )
                GestureHudPill(
                    symbol = "↖",
                    label = stringResource(R.string.tone_resonate),
                    isActive = gestureMode == MessageMode.RESONATE,
                    isSerifItalic = true,
                    isBold = false,
                    modifier = Modifier.padding(end = 26.dp)
                )
                GestureHudPill(
                    symbol = "←",
                    label = stringResource(R.string.tone_whisper),
                    isActive = gestureMode == MessageMode.WHISPER,
                    isSerifItalic = true,
                    isBold = false,
                    modifier = Modifier.padding(end = 46.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface)
                .navigationBarsPadding()
        ) {
            HorizontalDivider(thickness = 1.dp, color = palette.border)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                // Quoted Reply Bar (when swiping right on a message)
                if (replyTo != null) {
                    val accentColor = palette.accent
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = palette.surfaceSolid,
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawBehind {
                                    drawLine(
                                        color = accentColor,
                                        start = Offset(0f, 0f),
                                        end = Offset(0f, size.height),
                                        strokeWidth = 3.dp.toPx()
                                    )
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = stringResource(R.string.replying_to).uppercase() + " ",
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontSize = 9.5.sp,
                                        letterSpacing = 0.12.em,
                                        color = palette.ink.copy(alpha = 0.55f)
                                    )
                                    Text(
                                        text = replyTo.name.uppercase(),
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 9.5.sp,
                                        letterSpacing = 0.12.em,
                                        color = palette.ink.copy(alpha = 0.85f)
                                    )
                                }
                                Text(
                                    text = replyTo.text,
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontSize = 12.sp,
                                    color = palette.ink.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = onClearReply,
                                modifier = Modifier
                                    .size(26.dp)
                                    .testTag("clear_reply_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.cancel_reply),
                                    tint = palette.ink.copy(alpha = 0.6f),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }

                // Font Style Selector Chips + Live Typing Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MessageMode.entries.forEach { mode ->
                            val isSelected = selectedTone == mode
                            val isSerifItalic = mode == MessageMode.RESONATE || mode == MessageMode.WHISPER
                            val isBold = mode == MessageMode.SLAM
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) palette.ink else palette.surfaceSolid,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isSelected) palette.ink else palette.border
                                ),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onSelectTone(mode) }
                                    .testTag("tone_chip_${mode.id}")
                            ) {
                                Text(
                                    text = mode.label,
                                    fontFamily = if (isSerifItalic) InstrumentSerifFontFamily else PlusJakartaSansFontFamily,
                                    fontStyle = if (isSerifItalic) FontStyle.Italic else FontStyle.Normal,
                                    fontWeight = if (isBold) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = if (isSerifItalic) 14.sp else 11.5.sp,
                                    color = if (isSelected) palette.bg else palette.ink,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Live Typing Toggle Button
                    val liveBorder = if (liveInkEnabled) palette.accent else palette.border
                    val liveBg = if (liveInkEnabled) palette.accent.copy(alpha = 0.12f) else palette.surfaceSolid.copy(alpha = 0f)
                    val liveTextColor = if (liveInkEnabled) palette.accent else palette.inkMuted
                    Surface(
                        shape = CircleShape,
                        color = liveBg,
                        border = BorderStroke(1.dp, liveBorder),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onToggleLiveInk)
                            .testTag("live_ink_toggle_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(liveTextColor)
                            )
                            Text(
                                text = stringResource(R.string.live_ink),
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 10.sp,
                                color = liveTextColor
                            )
                        }
                    }
                }

                // Input Field (with live Font Style preview + "Aa" Font Switcher) + Kinetic Send Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val placeholderText = when (selectedTone) {
                        MessageMode.NORMAL -> stringResource(R.string.hint_normal)
                        MessageMode.SLAM -> stringResource(R.string.hint_slam)
                        MessageMode.WHISPER -> stringResource(R.string.hint_whisper)
                        MessageMode.RESONATE -> stringResource(R.string.hint_resonate)
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .onGloballyPositioned { coords ->
                                onInputPositioned(coords.positionInRoot())
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = palette.surfaceSolid,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selectedTone != MessageMode.NORMAL) palette.accent.copy(alpha = 0.55f) else palette.border
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 6.dp, end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Live "Aa" Font Style Toggle Pill inside the input bar
                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = palette.accent.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(11.dp))
                                    .clickable(onClick = onCycleToneStyle)
                                    .testTag("font_style_cycle_button")
                            ) {
                                Text(
                                    text = "Aa",
                                    fontFamily = inputFontFamily,
                                    fontStyle = inputFontStyle,
                                    fontWeight = if (selectedTone == MessageMode.SLAM) FontWeight.Bold else FontWeight.SemiBold,
                                    fontSize = if (selectedTone == MessageMode.WHISPER || selectedTone == MessageMode.RESONATE) 15.sp else 12.5.sp,
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }

                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (messageInput.isEmpty()) {
                                    Text(
                                        text = placeholderText,
                                        fontFamily = inputFontFamily,
                                        fontStyle = inputFontStyle,
                                        fontWeight = inputFontWeight,
                                        fontSize = inputFontSize,
                                        color = palette.inkMuted.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = messageInput,
                                    onValueChange = onInputChanged,
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontFamily = inputFontFamily,
                                        fontStyle = inputFontStyle,
                                        fontWeight = inputFontWeight,
                                        fontSize = inputFontSize,
                                        color = inputTextColor
                                    ),
                                    cursorBrush = SolidColor(palette.accent),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(
                                        onSend = { onSendMessage(selectedTone) }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("message_input_field")
                                )
                            }
                        }
                    }

                    // Kinetic Send Button (supports quick tap, double-tap for Italic, and Hold-Drag directional HUD)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.accent)
                            .pointerInput(selectedTone) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val startPos = down.position
                                    gestureMode = selectedTone
                                    var holdActivated = false

                                    val holdTimerJob = scope.launch {
                                        delay(175L)
                                        holdActivated = true
                                        isHoldingSend = true
                                        onGestureHudDirectionChanged()
                                    }

                                    var pointerUp = false
                                    while (!pointerUp) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull()
                                        if (change == null || !change.pressed) {
                                            pointerUp = true
                                        } else if (holdActivated) {
                                            val dx = change.position.x - startPos.x
                                            val dy = change.position.y - startPos.y
                                            val nextMode = when {
                                                dx < -diagThresholdPx && dy < -diagThresholdPx -> MessageMode.RESONATE
                                                dy < -dragThresholdPx -> MessageMode.SLAM
                                                dx < -dragThresholdPx -> MessageMode.WHISPER
                                                else -> selectedTone
                                            }
                                            if (nextMode != gestureMode) {
                                                gestureMode = nextMode
                                                onGestureHudDirectionChanged()
                                            }
                                        }
                                    }

                                    holdTimerJob.cancel()
                                    if (holdActivated) {
                                        isHoldingSend = false
                                        val dispatched = gestureMode
                                        gestureMode = MessageMode.NORMAL
                                        onSendMessage(dispatched)
                                    } else {
                                        val now = System.currentTimeMillis()
                                        if (now - lastSendTapTime < 300L) {
                                            singleTapJob?.cancel()
                                            lastSendTapTime = 0L
                                            onSendMessage(MessageMode.RESONATE)
                                        } else {
                                            lastSendTapTime = now
                                            val currentSelected = selectedTone
                                            singleTapJob = scope.launch {
                                                delay(210L)
                                                onSendMessage(currentSelected)
                                                lastSendTapTime = 0L
                                            }
                                        }
                                    }
                                }
                            }
                            .testTag("kinetic_send_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = stringResource(R.string.send_message),
                            tint = palette.btnInk,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Subtle Micro-Hint
                Text(
                    text = stringResource(R.string.micro_hint),
                    fontFamily = PlusJakartaSansFontFamily,
                    fontSize = 9.5.sp,
                    color = palette.ink.copy(alpha = 0.45f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun GestureHudPill(
    symbol: String,
    label: String,
    isActive: Boolean,
    isSerifItalic: Boolean,
    isBold: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalKotoPalette.current
    val scale by animateFloatAsState(
        targetValue = if (isActive) 1.08f else 1f,
        animationSpec = tween(150),
        label = "hud_scale"
    )

    Surface(
        modifier = modifier.scale(scale),
        shape = CircleShape,
        color = if (isActive) palette.accent else palette.surfaceSolid,
        border = BorderStroke(1.dp, if (isActive) palette.accent else palette.border),
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = symbol,
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                color = if (isActive) palette.btnInk else palette.ink
            )
            Text(
                text = label,
                fontFamily = if (isSerifItalic) InstrumentSerifFontFamily else PlusJakartaSansFontFamily,
                fontStyle = if (isSerifItalic) FontStyle.Italic else FontStyle.Normal,
                fontWeight = if (isBold) FontWeight.Bold else FontWeight.Medium,
                fontSize = if (isSerifItalic) 14.sp else 11.sp,
                color = if (isActive) palette.btnInk else palette.ink
            )
        }
    }
}
