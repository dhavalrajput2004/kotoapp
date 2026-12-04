package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.model.MessageMode
import com.example.ui.theme.LocalKotoPalette
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun KotoAtmosphereBackground(
    isPlaying: Boolean,
    audioEnergy: Float,
    bpm: Int,
    isInChatRoom: Boolean = false,
    typingPulseSeed: Long = 0L,
    selectedTone: MessageMode = MessageMode.NORMAL,
    modifier: Modifier = Modifier
) {
    val palette = LocalKotoPalette.current
    val infiniteTransition = rememberInfiniteTransition(label = "live_background_lighting")

    // Continuous 60fps live drifting phase (always active so the chat background has live lighting)
    val driftPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 7200,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "drift_phase"
    )

    // Secondary breathing wave synced to room BPM
    val breathPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (60000f / bpm.coerceAtLeast(48) * 2.0f).toInt(),
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "breath_phase"
    )

    // Reactive typing pulse glow when the user types or changes font style
    val typingGlow = remember { Animatable(0f) }
    LaunchedEffect(typingPulseSeed) {
        if (typingPulseSeed > 0L) {
            typingGlow.snapTo(1f)
            typingGlow.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 1100, easing = FastOutSlowInEasing)
            )
        }
    }

    // Pre-generate deterministic subtle paper-grain specks so we don't allocate per frame
    val grainSpecks = remember {
        val rng = Random(42)
        List(220) {
            Triple(
                rng.nextFloat(),
                rng.nextFloat(),
                0.014f + rng.nextFloat() * 0.022f
            )
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        val roomBoost = if (isInChatRoom) 1.38f else 1.0f
        val audioBoost = if (isPlaying) (0.18f + audioEnergy * 0.28f) else 0.06f
        val typingBoost = typingGlow.value * 0.25f

        val toneAccentColor = when (selectedTone) {
            MessageMode.SLAM -> palette.accent
            MessageMode.WHISPER -> palette.friendColor
            MessageMode.RESONATE -> Color(
                red = (palette.accent.red * 0.65f + palette.friendColor.red * 0.35f),
                green = (palette.accent.green * 0.65f + palette.friendColor.green * 0.35f),
                blue = (palette.accent.blue * 0.65f + palette.friendColor.blue * 0.35f),
                alpha = 1f
            )
            MessageMode.NORMAL -> palette.accent
        }

        // 1. Soft Angled Live Aurora Wash across the chat canvas
        val beamShiftX = sin(driftPhase) * w * 0.18f
        val beamShiftY = cos(driftPhase) * h * 0.12f
        val auroraAlpha = (0.11f * roomBoost + audioBoost * 0.25f + typingBoost * 0.3f).coerceIn(0.06f, 0.34f)
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    palette.accent.copy(alpha = auroraAlpha * 0.85f),
                    Color.Transparent,
                    palette.friendColor.copy(alpha = auroraAlpha * 0.75f)
                ),
                start = Offset(w * 0.1f + beamShiftX, h * 0.08f + beamShiftY),
                end = Offset(w * 0.9f - beamShiftX, h * 0.92f - beamShiftY)
            ),
            size = size
        )

        // 2. Upper Drifting Live Spotlight Orb
        val breathScaleA = 1f + sin(breathPhase) * 0.12f + audioBoost + typingBoost * 0.4f
        val orbTopRadius = 265.dp.toPx() * breathScaleA * roomBoost
        val orbTopCenter = Offset(
            x = w * (0.76f + cos(driftPhase) * 0.16f),
            y = h * (0.18f + sin(driftPhase * 1.3f) * 0.09f)
        )
        val topOrbColor = palette.accent.copy(
            alpha = (0.24f * roomBoost + audioBoost * 0.3f).coerceIn(0.14f, 0.48f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to topOrbColor,
                0.55f to palette.orbA.copy(alpha = topOrbColor.alpha * 0.55f),
                1.0f to Color.Transparent,
                center = orbTopCenter,
                radius = orbTopRadius.coerceAtLeast(12f)
            ),
            radius = orbTopRadius.coerceAtLeast(12f),
            center = orbTopCenter
        )

        // 3. Mid-Canvas Floating Ambient Light Wave
        val breathScaleMid = 1f + cos(breathPhase) * 0.14f + audioBoost * 0.8f
        val orbMidRadius = 240.dp.toPx() * breathScaleMid * roomBoost
        val orbMidCenter = Offset(
            x = w * (0.26f + sin(driftPhase + 1.2f) * 0.18f),
            y = h * (0.48f + cos(driftPhase * 0.9f) * 0.12f)
        )
        val midOrbColor = palette.friendColor.copy(
            alpha = (0.20f * roomBoost + audioBoost * 0.25f).coerceIn(0.12f, 0.42f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to midOrbColor,
                0.6f to palette.orbB.copy(alpha = midOrbColor.alpha * 0.5f),
                1.0f to Color.Transparent,
                center = orbMidCenter,
                radius = orbMidRadius.coerceAtLeast(12f)
            ),
            radius = orbMidRadius.coerceAtLeast(12f),
            center = orbMidCenter
        )

        // 4. Lower Composer-Reactive Live Lighting Halo (pulses as you type or switch font styles)
        val orbBottomRadius = (230.dp.toPx() + typingGlow.value * 75.dp.toPx()) * roomBoost
        val orbBottomCenter = Offset(
            x = w * (0.55f + sin(driftPhase * 1.5f) * 0.2f),
            y = h * (0.82f + cos(driftPhase) * 0.06f)
        )
        val bottomAlpha = (0.18f * roomBoost + typingBoost * 0.65f + audioBoost * 0.25f)
            .coerceIn(0.12f, 0.52f)
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to toneAccentColor.copy(alpha = bottomAlpha),
                0.55f to toneAccentColor.copy(alpha = bottomAlpha * 0.38f),
                1.0f to Color.Transparent,
                center = orbBottomCenter,
                radius = orbBottomRadius.coerceAtLeast(12f)
            ),
            radius = orbBottomRadius.coerceAtLeast(12f),
            center = orbBottomCenter
        )

        // 5. Subtle Paper-Grain Texture Overlay
        val grainColor = palette.ink
        val dotRadius = 0.9.dp.toPx()
        for ((nx, ny, alpha) in grainSpecks) {
            drawCircle(
                color = grainColor.copy(alpha = alpha),
                radius = dotRadius,
                center = Offset(nx * w, ny * h)
            )
        }
    }
}

@Composable
fun KotoAuraOverlayCanvas(
    friendAuraOn: Boolean,
    friendAuraNormalizedPos: Offset,
    userAuraActive: Boolean,
    userAuraPosPx: Offset,
    modifier: Modifier = Modifier
) {
    val palette = LocalKotoPalette.current
    val density = LocalDensity.current

    val targetFriendRadiusPx = with(density) { 128.dp.toPx() }
    val targetUserRadiusPx = with(density) { 132.dp.toPx() }
    val targetMergedRadiusPx = with(density) { 170.dp.toPx() }
    val blendDistanceThresholdPx = with(density) { 130.dp.toPx() }

    val friendRadius by animateFloatAsState(
        targetValue = if (friendAuraOn) targetFriendRadiusPx else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "friend_aura_radius"
    )
    val userRadius by animateFloatAsState(
        targetValue = if (userAuraActive) targetUserRadiusPx else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "user_aura_radius"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "aura_pulse")
    val pulseA by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_a"
    )
    val pulseB by infiniteTransition.animateFloat(
        initialValue = 1.09f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_b"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val friendCenter = Offset(
            x = size.width * friendAuraNormalizedPos.x,
            y = size.height * friendAuraNormalizedPos.y
        )

        if (friendRadius > 2f) {
            drawConcentricAura(
                center = friendCenter,
                radius = friendRadius * pulseA,
                baseColor = palette.friendColor,
                alpha = 0.42f
            )
        }

        if (userRadius > 2f) {
            drawConcentricAura(
                center = userAuraPosPx,
                radius = userRadius * pulseB,
                baseColor = palette.accent,
                alpha = 0.45f
            )
        }

        if (userAuraActive && friendAuraOn) {
            val dist = hypot(
                (userAuraPosPx.x - friendCenter.x).toDouble(),
                (userAuraPosPx.y - friendCenter.y).toDouble()
            ).toFloat()
            if (dist < blendDistanceThresholdPx) {
                val midCenter = Offset(
                    x = (userAuraPosPx.x + friendCenter.x) / 2f,
                    y = (userAuraPosPx.y + friendCenter.y) / 2f
                )
                val mergedColor = Color(
                    red = (palette.accent.red + palette.friendColor.red) / 2f,
                    green = (palette.accent.green + palette.friendColor.green) / 2f,
                    blue = (palette.accent.blue + palette.friendColor.blue) / 2f,
                    alpha = 1f
                )
                drawConcentricAura(
                    center = midCenter,
                    radius = targetMergedRadiusPx * pulseA,
                    baseColor = mergedColor,
                    alpha = 0.52f
                )
            }
        }
    }
}

private fun DrawScope.drawConcentricAura(
    center: Offset,
    radius: Float,
    baseColor: Color,
    alpha: Float
) {
    val safeRadius = radius.coerceAtLeast(8f)
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to baseColor.copy(alpha = alpha),
            0.55f to baseColor.copy(alpha = alpha * 0.36f),
            1.0f to baseColor.copy(alpha = 0f),
            center = center,
            radius = safeRadius
        ),
        radius = safeRadius,
        center = center
    )

    drawCircle(
        color = baseColor.copy(alpha = (alpha * 0.6f).coerceIn(0f, 1f)),
        radius = safeRadius * 0.62f,
        center = center,
        style = Stroke(width = 1.2.dp.toPx())
    )
}
