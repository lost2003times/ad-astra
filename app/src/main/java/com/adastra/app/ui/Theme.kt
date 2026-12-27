package com.adastra.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The app's colours, taken from the chosen [AppTheme]. Reading them in a composable redraws it
 * when the theme changes in Setup.
 */
object Astra {
    var theme by mutableStateOf(Themes.all[0])
    val Bg get() = theme.bg0
    val Bg1 get() = theme.bg1
    /** Opaque panel, for dialogs and sheets that must hide what is under them. */
    val Surface get() = theme.surface
    /** See-through dark glass fill for cards over the atmosphere. */
    val Glass get() = theme.glass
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
val GlassSheen = Brush.verticalGradient(listOf(Color(0x14FFFFFF), Color(0x05FFFFFF)))

/** The glowing hairline round a glass panel, in the theme's colours. */
val GlassEdge: Brush get() = Astra.theme.edge

/** Frosted dark glass: translucent navy fill, sheen and a gradient edge. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(20.dp)): Modifier = this
    .clip(shape)
    .background(Astra.Glass)
    .background(GlassSheen)
    .border(1.dp, GlassEdge, shape)

/** The uneven, hand-pulled edge of a brush stroke. */
val BrushShape = RoundedCornerShape(topStart = 7.dp, topEnd = 2.dp, bottomEnd = 9.dp, bottomStart = 3.dp)

/** Serif for words (ink on paper), heavy sans for the scoreboard numbers. */
val Hand = FontFamily.Serif
val Serif = Hand
val Numbers = TextStyle(fontFamily = FontFamily.SansSerif, fontFeatureSettings = "tnum")
val Score = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum")

/** Small spaced capitals used as labels ("THURSDAY · 27 NOV"). */
@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = Astra.Muted) =
    Text(text.uppercase(), modifier, color = color, fontSize = 11.sp, letterSpacing = 2.sp, fontFamily = FontFamily.SansSerif)

/** A frosted glass card, the scoreboard's building block. */
@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().padding(top = 10.dp).glass().padding(16.dp), content = content)

/** A brush-stroke progress bar. */
@Composable
fun BrushBar(frac: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 9.dp) {
    Box(modifier.fillMaxWidth().height(height).clip(BrushShape).background(Astra.Empty)) {
        if (frac > 0f) Box(Modifier.fillMaxWidth(frac.coerceIn(0.02f, 1f)).height(height).clip(BrushShape).background(color))
    }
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
    surfaceContainer = Astra.Surface, surfaceContainerHigh = Astra.Surface,
    outline = Astra.Line,
)

@Composable
fun AstraTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = scheme(), typography = handType, content = content)

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Astra.Accent, unfocusedBorderColor = Astra.Line, cursorColor = Astra.Ink,
)

@Composable
fun ScreenTitle(title: String, subtitle: String?, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Astra.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            if (subtitle != null) Text(subtitle, color = Astra.Muted, fontSize = 14.sp)
        }
        actions()
    }
}

/** A titled block separated by a hairline, not a card. */
@Composable
fun Section(
    title: String,
    trailing: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        HorizontalDivider(color = Astra.Line)
        Row(Modifier.padding(top = 18.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Astra.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            if (trailing != null) Text(trailing, color = Astra.Muted, fontSize = 14.sp, style = Numbers)
        }
        content()
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) =
    Text(text, color = Astra.Muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = modifier)

/** The notebook's filled square. */
@Composable
fun CheckSquare(on: Boolean, size: Dp = 22.dp, fill: Color = Astra.Ink) {
    val shape = RoundedCornerShape(4.dp)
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
        Box(Modifier.padding(top = 7.dp).size(6.dp).background(marker))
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
