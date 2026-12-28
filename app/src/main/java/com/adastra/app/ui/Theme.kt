package com.adastra.app.ui

import androidx.compose.ui.draw.blur
import androidx.compose.foundation.layout.fillMaxSize

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The app's colours, from the Low orbit [AppTheme].
 */
object Astra {
    val theme = Themes.orbit
    val Bg get() = theme.bg0
    val Bg1 get() = theme.bg1
    /** Opaque panel, for dialogs and sheets that must hide what is under them. */
    val Surface get() = theme.surface
    /** See-through dark glass fill for cards over the atmosphere. */
    val Glass get() = theme.glass
    /** Dialogs and sheets: deep and translucent, frosted by the blur behind them. */
    val Sheet get() = theme.bg0.copy(alpha = 0.92f)
    val Line get() = theme.line
    val Empty = Color(0x1AE2E8F0)
    val Text = Color(0xFFEEF0F8)
    val Muted get() = theme.muted
    /** Light colour for "done", study and text accents. */
    val Ink get() = theme.ink
    val Accent get() = theme.ink
    /** Second colour, for shifts and the streak. */
    val Signal get() = theme.signal
    val Rest = Color(0xFF64748B)
}

/** Dark text on light fills, light text on dark ones. */
fun onFill(fill: Color): Color = if (fill.luminance() > 0.4f) Color(0xFF06070D) else Color(0xFFEEF0F8)

/** Glass sheen: a faint white wash that is brighter at the top edge. */
val GlassSheen = Brush.verticalGradient(listOf(Color(0x1CFFFFFF), Color(0x06FFFFFF)))

/**
 * Bloom: a soft blurred light behind something, in its own colour, spilling past its edges.
 * Used on the things that glow: the amber bars, the sparkle, the chosen day, the status pill.
 */
fun Modifier.bloom(color: Color, radius: Dp = 8.dp, corner: Dp = 999.dp, spread: Dp = 0.dp): Modifier = this.drawBehind {
    drawIntoCanvas { c ->
        val p = androidx.compose.ui.graphics.Paint().asFrameworkPaint().apply {
            isAntiAlias = true
            this.color = color.toArgb()
            maskFilter = android.graphics.BlurMaskFilter(radius.toPx(), android.graphics.BlurMaskFilter.Blur.NORMAL)
        }
        val sp = spread.toPx()
        val r = corner.toPx().coerceAtMost(size.minDimension / 2 + sp)
        c.nativeCanvas.drawRoundRect(-sp, -sp, size.width + sp, size.height + sp, r, r, p)
    }
}

/** A four-pointed sparkle with a warm glow round it, like a star caught in a lens. */
@Composable
fun Sparkle(color: Color, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    androidx.compose.foundation.Canvas(modifier.size(size)) {
        val c = center
        val r = this.size.minDimension / 2
        drawCircle(Brush.radialGradient(0f to color.copy(alpha = 0.55f), 1f to Color.Transparent, center = c, radius = r * 1.6f), r * 1.6f, c)
        val star = androidx.compose.ui.graphics.Path().apply {
            val k = r * 0.16f
            moveTo(c.x, c.y - r)
            quadraticTo(c.x + k, c.y - k, c.x + r, c.y)
            quadraticTo(c.x + k, c.y + k, c.x, c.y + r)
            quadraticTo(c.x - k, c.y + k, c.x - r, c.y)
            quadraticTo(c.x - k, c.y - k, c.x, c.y - r)
            close()
        }
        drawPath(star, Brush.radialGradient(0f to Color(0xFFFFF8EC), 0.55f to lerp(color, Color.White, 0.5f), 1f to color, center = c, radius = r))
    }
}

/** The glowing hairline round a glass panel, in the theme's colours. */
val GlassEdge: Brush get() = Astra.theme.edge

/** Frosted dark glass: translucent navy fill, sheen and a gradient edge. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(24.dp)): Modifier = this
    .clip(shape)
    .background(Astra.Glass)
    .background(GlassSheen)
    .border(1.dp, GlassEdge, shape)

/** The uneven, hand-pulled edge of a brush stroke. */
val BrushShape = RoundedCornerShape(topStart = 7.dp, topEnd = 2.dp, bottomEnd = 9.dp, bottomStart = 3.dp)

/** Clean sans for the interface; serif only for quotes. Big numbers are drawn light, like instruments. */
val Hand = FontFamily.SansSerif
val Serif = FontFamily.Serif
val Numbers = TextStyle(fontFamily = FontFamily.SansSerif, fontFeatureSettings = "tnum")
/** Big instrument numbers: light and tight. */
val Big = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Light, fontFeatureSettings = "tnum", letterSpacing = (-1.5).sp)
val Score = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum")

/** Small spaced capitals used as labels ("THURSDAY · 27 NOV"). */
@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = Astra.Muted) =
    Text(text.uppercase(), modifier, color = color, fontSize = 11.sp, letterSpacing = 2.sp, fontFamily = FontFamily.SansSerif)

/** A frosted glass card, the scoreboard's building block. */
@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().padding(top = 10.dp).glass().padding(16.dp), content = content)

/** A thin instrument-style progress line. */
@Composable
fun BrushBar(frac: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 9.dp) {
    val h = (height * 0.62f).coerceAtLeast(4.dp)
    val shape = RoundedCornerShape(50)
    Box(modifier.fillMaxWidth().height(h).background(Color.White.copy(alpha = 0.10f), shape)) {
        // The filled part glows: a lighter tip and a soft bloom of its own colour around it.
        if (frac > 0f) Box(
            Modifier.fillMaxWidth(frac.coerceIn(0.02f, 1f)).height(h)
                .bloom(color.copy(alpha = 0.55f), radius = 7.dp)
                .clip(shape)
                .background(Brush.horizontalGradient(listOf(lerp(color, Color.Black, 0.04f), lerp(color, Color.White, 0.22f)))),
        )
    }
}

/** A big, light number with a small unit after it, like a flight instrument ("76 days"). */
@Composable
fun BigNumber(value: String, unit: String? = null, color: Color = Astra.Text, size: Int = 84) {
    // A bold serif, white fading to lavender, with a faint warm bloom behind it.
    val plain = color == Astra.Text
    val style = TextStyle(
        fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontFeatureSettings = "lnum",
        brush = if (plain) Brush.verticalGradient(listOf(Color.White, Color(0xFFD6D3EE))) else null,
        shadow = androidx.compose.ui.graphics.Shadow((if (plain) Color(0xFFFFCFA6) else color).copy(alpha = 0.5f), blurRadius = size * 0.7f),
    )
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, color = if (plain) Color.Unspecified else color, fontSize = size.sp, lineHeight = size.sp, letterSpacing = (-1).sp, style = style)
        if (unit != null) Text(
            unit, color = Color(0xFFB3B5D6), fontSize = (size * 0.3f).sp, fontWeight = FontWeight.Normal,
            modifier = Modifier.padding(start = 4.dp, bottom = (size * 0.12f).dp),
        )
    }
}

/** A round glass button for the top bar. */
@Composable
fun GlassCircle(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(46.dp).glass(androidx.compose.foundation.shape.CircleShape)
            // Frosted and lit from the top left, a little brighter than the panels.
            .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.03f))))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = Color.White.copy(alpha = 0.92f), modifier = Modifier.size(21.dp)) }
}

/** A glass pill with a glowing status dot ("● Streak alive"). */
@Composable
fun StatusPill(text: String, dot: Color, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Row(
        // Rimmed and haloed in the colour of its dot, so the state glows.
        modifier.bloom(dot.copy(alpha = 0.22f), radius = 12.dp)
            .glass(RoundedCornerShape(50))
            .border(1.2.dp, Brush.verticalGradient(listOf(dot.copy(alpha = 0.55f), dot.copy(alpha = 0.85f))), RoundedCornerShape(50))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(9.dp).bloom(dot.copy(alpha = 0.7f), radius = 5.dp).clip(androidx.compose.foundation.shape.CircleShape).background(dot))
        Spacer(Modifier.width(9.dp))
        Text(text, color = Astra.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** Small round glass chip, on or off. */
@Composable
fun GlassChip(text: String, on: Boolean, color: Color = Astra.Ink, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier.clip(shape).then(if (on) Modifier.background(color) else Modifier.glass(shape))
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp),
    ) { Text(text, color = if (on) onFill(color) else Astra.Text, fontSize = 14.sp) }
}

private val handType = Typography().run {
    Typography(
        displayLarge = displayLarge.copy(fontFamily = Hand),
        displayMedium = displayMedium.copy(fontFamily = Hand),
        displaySmall = displaySmall.copy(fontFamily = Hand),
        headlineLarge = headlineLarge.copy(fontFamily = Hand),
        headlineMedium = headlineMedium.copy(fontFamily = Hand),
        headlineSmall = headlineSmall.copy(fontFamily = Hand),
        titleLarge = titleLarge.copy(fontFamily = Hand),
        titleMedium = titleMedium.copy(fontFamily = Hand),
        titleSmall = titleSmall.copy(fontFamily = Hand),
        bodyLarge = bodyLarge.copy(fontFamily = Hand),
        bodyMedium = bodyMedium.copy(fontFamily = Hand),
        bodySmall = bodySmall.copy(fontFamily = Hand),
        labelLarge = labelLarge.copy(fontFamily = Hand),
        labelMedium = labelMedium.copy(fontFamily = Hand),
        labelSmall = labelSmall.copy(fontFamily = Hand),
    )
}

private fun scheme() = darkColorScheme(
    primary = Astra.Ink, onPrimary = Astra.Bg,
    secondary = Astra.Signal, onSecondary = Astra.Text,
    background = Astra.Bg, onBackground = Astra.Text,
    surface = Astra.Surface, onSurface = Astra.Text,
    surfaceVariant = Astra.Surface, onSurfaceVariant = Astra.Muted,
    surfaceContainer = Astra.Sheet, surfaceContainerHigh = Astra.Sheet, surfaceContainerLow = Astra.Sheet,
    outline = Astra.Line,
)

@Composable
fun AstraTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = scheme(), typography = handType, content = content)

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Astra.Ink.copy(alpha = 0.7f), unfocusedBorderColor = Astra.Line, cursorColor = Astra.Signal,
    focusedContainerColor = Color.White.copy(alpha = 0.07f), unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
    focusedLabelColor = Astra.Ink, unfocusedLabelColor = Astra.Muted,
)

val FieldShape = RoundedCornerShape(18.dp)

/**
 * Frosts whatever is behind the dialog or sheet this is called from (Android 12+, where the phone
 * allows window blur). Elsewhere it does nothing and the translucent sheet colour carries the look.
 */
@Composable
fun BlurBehind(radius: Int = 70) {
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.SideEffect {
        if (android.os.Build.VERSION.SDK_INT < 31) return@SideEffect
        var v: android.view.ViewParent? = view.parent
        while (v != null && v !is androidx.compose.ui.window.DialogWindowProvider) v = v.parent
        val w = (v as? androidx.compose.ui.window.DialogWindowProvider)?.window ?: return@SideEffect
        w.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        w.attributes = w.attributes.apply { blurBehindRadius = radius }
        w.setDimAmount(0.35f)
    }
}

/**
 * Behind a full-screen overlay: the orbit, softly blurred and dimmed, so the page reads as frosted
 * glass. Drawn by the app itself because many phones (Samsung among them) switch window blur off.
 */
@Composable
fun FrostedBackdrop() {
    AtmosphereBackground(if (android.os.Build.VERSION.SDK_INT >= 31) Modifier.blur(28.dp) else Modifier, still = true)
    Box(Modifier.fillMaxSize().background(Astra.Bg.copy(alpha = 0.50f)).background(GlassSheen))
}

/** Every dialog in the app: a frosted glass card with the gradient edge. */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") containerColor: Color = Astra.Sheet,
) {
    val shape = RoundedCornerShape(28.dp)
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = { BlurBehind(); confirmButton() },
        modifier = modifier.clip(shape).background(GlassSheen).border(1.dp, GlassEdge, shape),
        dismissButton = dismissButton,
        title = title,
        text = text,
        shape = shape,
        containerColor = Astra.Sheet,
        titleContentColor = Astra.Text,
        textContentColor = Astra.Muted,
        tonalElevation = 0.dp,
    )
}

/** A full-width glass button. [primary] tints it with the signal colour. */
@Composable
fun GlassButton(text: String, modifier: Modifier = Modifier, primary: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier.height(52.dp).glass(shape)
            .then(if (primary) Modifier.background(Astra.Signal.copy(alpha = if (enabled) 0.30f else 0.10f)) else Modifier)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, fontSize = 16.sp, fontWeight = FontWeight.Medium,
            color = when { !enabled -> Astra.Muted; primary -> Color(0xFFFFE2C2); else -> Astra.Text },
        )
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String?, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 14.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Astra.Text, fontSize = 38.sp, lineHeight = 42.sp, fontWeight = FontWeight.Light, letterSpacing = (-1).sp)
            if (subtitle != null) Text(subtitle, color = Astra.Muted, fontSize = 14.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

/** A titled glass panel. */
@Composable
fun Section(
    title: String,
    trailing: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).glass().padding(horizontal = 16.dp, vertical = 14.dp)) {
        Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Astra.Text, fontSize = 17.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            if (trailing != null) Text(trailing, color = Astra.Muted, fontSize = 14.sp, style = Numbers)
        }
        content()
    }
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) =
    Text(text, color = Astra.Muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = modifier)

/** The notebook's filled square. */
@Composable
fun CheckSquare(on: Boolean, size: Dp = 22.dp, fill: Color = Astra.Ink) {
    val shape = RoundedCornerShape(size * 0.3f)
    Box(
        Modifier
            .size(size)
            .clip(shape)
            .then(if (on) Modifier.background(fill) else Modifier.border(1.5.dp, Astra.Line, shape)),
        contentAlignment = Alignment.Center,
    ) {
        if (on) Icon(Icons.Filled.Check, null, Modifier.size(size * 0.72f), tint = onFill(fill))
    }
}

/** A plain line of review text with a small ink square as its marker. */
@Composable
fun Point(text: String, marker: Color = Astra.Ink) {
    Row(Modifier.padding(vertical = 5.dp)) {
        Box(Modifier.padding(top = 7.dp).size(6.dp).clip(androidx.compose.foundation.shape.CircleShape).background(marker))
        Spacer(Modifier.width(12.dp))
        Text(text, color = Astra.Text, fontSize = 15.sp, lineHeight = 21.sp)
    }
}

/** Lays text out sideways (bottom-to-top), like the column headings in the notebook. */
fun Modifier.sideways(): Modifier = this.layout { measurable, constraints ->
    val p = measurable.measure(
        Constraints(maxWidth = if (constraints.hasBoundedHeight) constraints.maxHeight else Constraints.Infinity)
    )
    layout(p.height, p.width) {
        p.placeWithLayer(x = (p.height - p.width) / 2, y = (p.width - p.height) / 2) { rotationZ = -90f }
    }
}
