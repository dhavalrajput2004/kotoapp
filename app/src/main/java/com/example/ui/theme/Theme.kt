package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class KotoAnimatedPalette(
    val theme: KotoEditorialTheme,
    val bgOuter: Color,
    val bg: Color,
    val surface: Color,
    val surfaceSolid: Color,
    val ink: Color,
    val inkMuted: Color,
    val accent: Color,
    val friendColor: Color,
    val border: Color,
    val bubbleMe: Color,
    val bubbleMeBorder: Color,
    val bubbleThem: Color,
    val bubbleThemBorder: Color,
    val orbA: Color,
    val orbB: Color,
    val btnInk: Color
)

val LocalKotoPalette = staticCompositionLocalOf {
    val t = KotoEditorialTheme.LINEN
    KotoAnimatedPalette(
        theme = t,
        bgOuter = t.bgOuter,
        bg = t.bg,
        surface = t.surface,
        surfaceSolid = t.surfaceSolid,
        ink = t.ink,
        inkMuted = t.inkMuted,
        accent = t.accent,
        friendColor = t.friendRgb.toColor(),
        border = t.border,
        bubbleMe = t.bubbleMe,
        bubbleMeBorder = t.bubbleMeBorder,
        bubbleThem = t.bubbleThem,
        bubbleThemBorder = t.bubbleThemBorder,
        orbA = t.orbA,
        orbB = t.orbB,
        btnInk = t.btnInk
    )
}

private val EditorialEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
fun KotoTheme(
    editorialTheme: KotoEditorialTheme = KotoEditorialTheme.LINEN,
    content: @Composable () -> Unit
) {
    val spec = tween<Color>(durationMillis = 650, easing = EditorialEasing)

    val bgOuter by animateColorAsState(editorialTheme.bgOuter, spec, label = "bgOuter")
    val bg by animateColorAsState(editorialTheme.bg, spec, label = "bg")
    val surface by animateColorAsState(editorialTheme.surface, spec, label = "surface")
    val surfaceSolid by animateColorAsState(editorialTheme.surfaceSolid, spec, label = "surfaceSolid")
    val ink by animateColorAsState(editorialTheme.ink, spec, label = "ink")
    val inkMuted by animateColorAsState(editorialTheme.inkMuted, spec, label = "inkMuted")
    val accent by animateColorAsState(editorialTheme.accent, spec, label = "accent")
    val friendColor by animateColorAsState(editorialTheme.friendRgb.toColor(), spec, label = "friendColor")
    val border by animateColorAsState(editorialTheme.border, spec, label = "border")
    val bubbleMe by animateColorAsState(editorialTheme.bubbleMe, spec, label = "bubbleMe")
    val bubbleMeBorder by animateColorAsState(editorialTheme.bubbleMeBorder, spec, label = "bubbleMeBorder")
    val bubbleThem by animateColorAsState(editorialTheme.bubbleThem, spec, label = "bubbleThem")
    val bubbleThemBorder by animateColorAsState(editorialTheme.bubbleThemBorder, spec, label = "bubbleThemBorder")
    val orbA by animateColorAsState(editorialTheme.orbA, spec, label = "orbA")
    val orbB by animateColorAsState(editorialTheme.orbB, spec, label = "orbB")
    val btnInk by animateColorAsState(editorialTheme.btnInk, spec, label = "btnInk")

    val animatedPalette = KotoAnimatedPalette(
        theme = editorialTheme,
        bgOuter = bgOuter,
        bg = bg,
        surface = surface,
        surfaceSolid = surfaceSolid,
        ink = ink,
        inkMuted = inkMuted,
        accent = accent,
        friendColor = friendColor,
        border = border,
        bubbleMe = bubbleMe,
        bubbleMeBorder = bubbleMeBorder,
        bubbleThem = bubbleThem,
        bubbleThemBorder = bubbleThemBorder,
        orbA = orbA,
        orbB = orbB,
        btnInk = btnInk
    )

    val colorScheme = if (editorialTheme.isDark) {
        darkColorScheme(
            primary = accent,
            onPrimary = btnInk,
            background = bg,
            onBackground = ink,
            surface = surfaceSolid,
            onSurface = ink,
            onSurfaceVariant = inkMuted,
            outline = border
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = btnInk,
            background = bg,
            onBackground = ink,
            surface = surfaceSolid,
            onSurface = ink,
            onSurfaceVariant = inkMuted,
            outline = border
        )
    }

    CompositionLocalProvider(LocalKotoPalette provides animatedPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
