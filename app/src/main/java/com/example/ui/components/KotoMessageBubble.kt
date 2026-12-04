package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ChatMessage
import com.example.model.LiveInkPreviewState
import com.example.model.MessageMode
import com.example.ui.theme.InstrumentSerifFontFamily
import com.example.ui.theme.LocalKotoPalette
import com.example.ui.theme.PlusJakartaSansFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToInt

private val KineticEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
fun KotoMessageItem(
    message: ChatMessage,
    isHiddenForLiftOff: Boolean,
    onBubbleTap: (String) -> Unit,
    onBubbleDoubleTap: (String) -> Unit,
    onSwipeReply: (ChatMessage) -> Unit,
    onBubblePositioned: (String, Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKotoPalette.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val isMe = message.sender == "me"

    // Entry animation (Slam vs Glide)
    val entryTranslateY = remember(message.id) { Animatable(0f) }
    val entryScale = remember(message.id) { Animatable(1f) }
    val entryAlpha = remember(message.id) { Animatable(1f) }

    LaunchedEffect(message.animationSeed) {
        if (message.animationSeed > 0L) {
            if (message.mode == MessageMode.SLAM) {
                launch {
                    entryAlpha.snapTo(0f)
                    entryAlpha.animateTo(1f, tween(210))
                }
                launch {
                    entryTranslateY.snapTo(-26f)
                    entryTranslateY.animateTo(
                        targetValue = 0f,
                        animationSpec = keyframes {
                            durationMillis = 520
                            (-26f) at 0 using KineticEasing
                            5f at 285 using KineticEasing
                            (-2f) at 425 using KineticEasing
                            0f at 520
                        }
                    )
                }
                launch {
                    entryScale.snapTo(1.13f)
                    entryScale.animateTo(
                        targetValue = 1f,
                        animationSpec = keyframes {
                            durationMillis = 520
                            1.13f at 0 using KineticEasing
                            0.96f at 285 using KineticEasing
                            1.01f at 425 using KineticEasing
                            1f at 520
                        }
                    )
                }
            } else {
                launch {
                    entryAlpha.snapTo(0f)
                    entryAlpha.animateTo(1f, tween(340, easing = KineticEasing))
                }
                launch {
                    entryTranslateY.snapTo(12f)
                    entryTranslateY.animateTo(0f, tween(420, easing = KineticEasing))
                }
                launch {
                    entryScale.snapTo(0.97f)
                    entryScale.animateTo(1f, tween(420, easing = KineticEasing))
                }
            }
        }
    }

    // Double-Tap Reaction Shimmer & Pop
    val shimmerProgress = remember { Animatable(-1.35f) }
    val reactPopScale = remember { Animatable(1f) }

    LaunchedEffect(message.reactionCount) {
        if (message.reactionCount > 0 && message.animationSeed > 0L || message.reactionCount > 1) {
            launch {
                shimmerProgress.snapTo(-1.35f)
                shimmerProgress.animateTo(
                    targetValue = 1.35f,
                    animationSpec = tween(durationMillis = 720, easing = KineticEasing)
                )
            }
            launch {
                reactPopScale.snapTo(1f)
                reactPopScale.animateTo(
                    targetValue = 1f,
                    animationSpec = keyframes {
                        durationMillis = 540
                        1f at 0
                        1.03f at 210 using KineticEasing
                        1f at 540
                    }
                )
            }
        }
    }

    // Swipe-Right to Reply state
    var rawDragPx by remember { mutableFloatStateOf(0f) }
    val animatedPullPx = remember { Animatable(0f) }
    val maxPullPx = with(density) { 68.dp.toPx() }
    val triggerPullPx = with(density) { 42.dp.toPx() }

    val bubbleShape = RoundedCornerShape(
        topStart = 16.dp,
        topEnd = 16.dp,
        bottomStart = if (isMe) 16.dp else 4.dp,
        bottomEnd = if (isMe) 4.dp else 16.dp
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (isHiddenForLiftOff) 0f else entryAlpha.value)
            .graphicsLayer {
                translationY = entryTranslateY.value.dp.toPx()
                scaleX = entryScale.value * reactPopScale.value
                scaleY = entryScale.value * reactPopScale.value
            },
        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
    ) {
        // Metadata line: Sender · Time + Mode Tag
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val senderLabel = if (isMe) stringResource(R.string.sender_you) else message.name
            Text(
                text = "$senderLabel · ${message.time}",
                fontFamily = InstrumentSerifFontFamily,
                fontStyle = FontStyle.Italic,
                fontSize = 13.sp,
                color = palette.ink.copy(alpha = 0.6f)
            )
            if (message.mode != MessageMode.NORMAL) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = message.mode.id.uppercase(),
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 9.sp,
                    letterSpacing = 0.14.em,
                    color = palette.accent
                )
            }
        }

        // Message Bubble Row with Swipe-Right Reply Indicator
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = if (isMe) Alignment.CenterEnd else Alignment.CenterStart
        ) {
            val currentPullPx = animatedPullPx.value
            val indicatorAlpha = (currentPullPx / triggerPullPx).coerceIn(0f, 1f)

            // Swipe-Right Reply Indicator Icon on Left
            if (indicatorAlpha > 0.02f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(28.dp)
                        .alpha(indicatorAlpha)
                        .clip(CircleShape)
                        .background(palette.surfaceSolid)
                        .border(1.dp, palette.accent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Reply,
                        contentDescription = stringResource(R.string.replying_to),
                        tint = palette.accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // Message Bubble Surface
            val accentColor = palette.accent
            Surface(
                modifier = Modifier
                    .offset { IntOffset(currentPullPx.roundToInt(), 0) }
                    .widthIn(max = 310.dp)
                    .onGloballyPositioned { coords ->
                        onBubblePositioned(message.id, coords.positionInRoot())
                    }
                    .clip(bubbleShape)
                    .pointerInput(message.id) {
                        detectTapGestures(
                            onTap = { onBubbleTap(message.id) },
                            onDoubleTap = { onBubbleDoubleTap(message.id) }
                        )
                    }
                    .pointerInput(message.id) {
                        detectHorizontalDragGestures(
                            onDragStart = { rawDragPx = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                val nextRaw = (rawDragPx + dragAmount).coerceAtLeast(0f)
                                if (nextRaw > 0f) {
                                    change.consume()
                                    rawDragPx = nextRaw
                                    val resisted = min(maxPullPx, rawDragPx * 0.58f)
                                    scope.launch {
                                        animatedPullPx.snapTo(resisted)
                                    }
                                }
                            },
                            onDragEnd = {
                                val finalPull = animatedPullPx.value
                                rawDragPx = 0f
                                if (finalPull >= triggerPullPx) {
                                    onSwipeReply(message)
                                }
                                scope.launch {
                                    animatedPullPx.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                }
                            },
                            onDragCancel = {
                                rawDragPx = 0f
                                scope.launch {
                                    animatedPullPx.animateTo(0f, tween(250))
                                }
                            }
                        )
                    }
                    .drawWithContent {
                        drawContent()
                        // Shimmer Veil Overlay
                        val progress = shimmerProgress.value
                        if (progress > -1.25f && progress < 1.25f) {
                            val centerX = size.width * (0.5f + progress * 0.75f)
                            val bandHalfWidth = size.width * 0.45f
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        accentColor.copy(alpha = 0.38f),
                                        Color.Transparent
                                    ),
                                    start = Offset(centerX - bandHalfWidth, 0f),
                                    end = Offset(centerX + bandHalfWidth, size.height)
                                )
                            )
                        }
                    }
                    .testTag("message_bubble_${message.id}"),
                shape = bubbleShape,
                color = if (isMe) palette.bubbleMe else palette.bubbleThem,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isMe) palette.bubbleMeBorder else palette.bubbleThemBorder
                )
            ) {
                Box(
                    modifier = Modifier.padding(
                        start = 15.dp,
                        end = 15.dp,
                        top = 10.dp,
                        bottom = 10.dp
                    )
                ) {
                    Column {
                        // Quoted Reply Block
                        if (message.replyTo != null) {
                            Row(
                                modifier = Modifier
                                    .padding(bottom = 6.dp)
                                    .drawBehind {
                                        drawLine(
                                            color = accentColor,
                                            start = Offset(0f, 0f),
                                            end = Offset(0f, size.height),
                                            strokeWidth = 2.dp.toPx()
                                        )
                                    }
                                    .padding(start = 9.dp, top = 2.dp, bottom = 2.dp)
                            ) {
                                Text(
                                    text = "${message.replyTo.name}: ${message.replyTo.text}",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontSize = 11.sp,
                                    color = palette.ink.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Body Content by Mode
                        when (message.mode) {
                            MessageMode.RESONATE -> {
                                ResonateStaggeredText(
                                    text = message.text,
                                    animationSeed = message.animationSeed
                                )
                            }
                            MessageMode.WHISPER -> {
                                WhisperVeilContent(
                                    text = message.text,
                                    revealed = message.revealed
                                )
                            }
                            MessageMode.SLAM, MessageMode.NORMAL -> {
                                Text(
                                    text = message.text,
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontSize = 13.5.sp,
                                    lineHeight = 20.sp,
                                    color = palette.ink
                                )
                            }
                        }
                    }

                    // Subtle Glowing Reaction Mark in Bottom-Right Corner
                    if (message.reacted) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 6.dp, y = 4.dp)
                                .size(6.dp)
                                .drawBehind {
                                    drawCircle(
                                        color = accentColor.copy(alpha = 0.45f),
                                        radius = 6.dp.toPx()
                                    )
                                }
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                    }
                }
            }
        }

        // Editorial Read Receipt caption beneath outgoing messages
        if (isMe) {
            val othersWhoSaw = remember(message.seenByNames) {
                message.seenByNames.filter { name ->
                    !name.equals("You", ignoreCase = true)
                }.distinct()
            }
            val receiptText = if (othersWhoSaw.isNotEmpty()) {
                "${stringResource(R.string.seen_by_prefix)} ${othersWhoSaw.joinToString(", ")}"
            } else {
                stringResource(R.string.status_delivered)
            }
            Text(
                text = receiptText,
                fontFamily = PlusJakartaSansFontFamily,
                fontSize = 10.sp,
                color = palette.inkMuted.copy(alpha = 0.72f),
                modifier = Modifier.padding(top = 3.dp, end = 4.dp)
            )
        }
    }
}

@Composable
private fun WhisperVeilContent(
    text: String,
    revealed: Boolean
) {
    val palette = LocalKotoPalette.current
    val blurRadiusDp by animateFloatAsState(
        targetValue = if (revealed) 0f else 5.5f,
        animationSpec = tween(durationMillis = 520, easing = KineticEasing),
        label = "whisper_blur"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.55f,
        animationSpec = tween(durationMillis = 520, easing = KineticEasing),
        label = "whisper_alpha"
    )

    Column {
        Box {
            // Multi-layered soft frosted ink shadow fallback so pre-API 31 devices also show a frosted blur
            if (!revealed) {
                val offsets = listOf(
                    Offset(-2.5f, -1.5f),
                    Offset(2.5f, 1.5f),
                    Offset(-1.8f, 2.2f),
                    Offset(2.0f, -2.0f)
                )
                offsets.forEach { off ->
                    Text(
                        text = text,
                        fontFamily = InstrumentSerifFontFamily,
                        fontStyle = FontStyle.Italic,
                        fontSize = 19.sp,
                        lineHeight = 25.sp,
                        color = palette.ink.copy(alpha = 0.16f),
                        modifier = Modifier.offset(x = off.x.dp, y = off.y.dp)
                    )
                }
            }

            Text(
                text = text,
                style = TextStyle(
                    fontFamily = InstrumentSerifFontFamily,
                    fontStyle = FontStyle.Italic,
                    fontSize = 19.sp,
                    lineHeight = 25.sp,
                    color = palette.ink.copy(alpha = textAlpha),
                    shadow = if (revealed) {
                        Shadow(
                            color = palette.accent.copy(alpha = 0.28f),
                            offset = Offset.Zero,
                            blurRadius = 18f
                        )
                    } else {
                        Shadow(
                            color = palette.ink.copy(alpha = 0.5f),
                            offset = Offset.Zero,
                            blurRadius = 16f
                        )
                    }
                ),
                modifier = Modifier.blur(blurRadiusDp.dp)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(
                if (revealed) R.string.whisper_revealed else R.string.tap_to_unblur
            ).uppercase(),
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 9.sp,
            letterSpacing = 0.14.em,
            color = palette.ink.copy(alpha = 0.45f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResonateStaggeredText(
    text: String,
    animationSeed: Long
) {
    val palette = LocalKotoPalette.current
    val words = remember(text) { text.split(" ") }

    // Precompute global character start indices for each word
    val wordStartIndices = remember(words) {
        val starts = IntArray(words.size)
        var acc = 0
        for (i in words.indices) {
            starts[i] = acc
            acc += words[i].length + 1
        }
        starts
    }

    FlowRow(
        horizontalArrangement = Arrangement.Start,
        verticalArrangement = Arrangement.Center
    ) {
        words.forEachIndexed { wIdx, word ->
            val baseCharIdx = wordStartIndices[wIdx]
            Row {
                word.forEachIndexed { cIdx, ch ->
                    val globalIndex = baseCharIdx + cIdx
                    ResonateCharItem(
                        char = ch,
                        charIndex = globalIndex,
                        animationSeed = animationSeed,
                        inkColor = palette.ink,
                        accentColor = palette.accent
                    )
                }
                if (wIdx < words.lastIndex) {
                    Text(
                        text = " ",
                        fontFamily = InstrumentSerifFontFamily,
                        fontStyle = FontStyle.Italic,
                        fontSize = 21.sp,
                        lineHeight = 27.sp,
                        color = palette.ink
                    )
                }
            }
        }
    }
}

@Composable
private fun ResonateCharItem(
    char: Char,
    charIndex: Int,
    animationSeed: Long,
    inkColor: Color,
    accentColor: Color
) {
    val progress = remember(animationSeed, charIndex) { Animatable(if (animationSeed == 0L) 1f else 0f) }

    LaunchedEffect(animationSeed) {
        if (animationSeed > 0L) {
            progress.snapTo(0f)
            delay(charIndex * 22L)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 680, easing = KineticEasing)
            )
        }
    }

    val p = progress.value
    val offsetY = when {
        p < 0.55f -> {
            val t = p / 0.55f
            9f * (1f - t) + (-3f) * t
        }
        else -> {
            val t = (p - 0.55f) / 0.45f
            (-3f) * (1f - t)
        }
    }
    val scale = when {
        p < 0.55f -> {
            val t = p / 0.55f
            0.92f + (1.04f - 0.92f) * t
        }
        else -> {
            val t = (p - 0.55f) / 0.45f
            1.04f - 0.04f * t
        }
    }
    val charColor = when {
        p < 0.55f -> accentColor
        else -> {
            val t = ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)
            Color(
                red = accentColor.red + (inkColor.red - accentColor.red) * t,
                green = accentColor.green + (inkColor.green - accentColor.green) * t,
                blue = accentColor.blue + (inkColor.blue - accentColor.blue) * t,
                alpha = (p * 1.6f).coerceIn(0f, 1f)
            )
        }
    }

    Text(
        text = char.toString(),
        fontFamily = InstrumentSerifFontFamily,
        fontStyle = FontStyle.Italic,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        color = charColor,
        modifier = Modifier.graphicsLayer {
            translationY = offsetY.dp.toPx()
            scaleX = scale
            scaleY = scale
            alpha = (p * 1.8f).coerceIn(0f, 1f)
        }
    )
}

@Composable
fun KotoLiveInkPreviewBubble(
    preview: LiveInkPreviewState,
    modifier: Modifier = Modifier
) {
    val palette = LocalKotoPalette.current
    val infiniteTransition = rememberInfiniteTransition(label = "ink_cursor")
    val cursorAlpha by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursor_blink"
    )

    val bubbleShape = RoundedCornerShape(
        topStart = 16.dp,
        topEnd = 16.dp,
        bottomStart = 4.dp,
        bottomEnd = 16.dp
    )

    Surface(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .widthIn(max = 310.dp),
        shape = bubbleShape,
        color = palette.bubbleThem,
        border = BorderStroke(1.dp, palette.bubbleThemBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = preview.name,
                    fontFamily = InstrumentSerifFontFamily,
                    fontStyle = FontStyle.Italic,
                    fontSize = 13.5.sp,
                    color = palette.accent
                )
                Text(
                    text = stringResource(R.string.live_ink).uppercase(),
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 9.sp,
                    letterSpacing = 0.14.em,
                    color = palette.ink.copy(alpha = 0.45f)
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = preview.visibleText,
                    fontFamily = PlusJakartaSansFontFamily,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    color = palette.ink
                )
                Spacer(modifier = Modifier.width(3.dp))
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(14.dp)
                        .alpha(cursorAlpha)
                        .clip(RoundedCornerShape(2.dp))
                        .background(palette.accent)
                )
            }
        }
    }
}
