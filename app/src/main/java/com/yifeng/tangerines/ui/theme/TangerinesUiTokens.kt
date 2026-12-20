package com.yifeng.tangerines.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.yifeng.tangerines.data.prefs.LiquidGlassStyle

/**
 * Griglia spaziale e primitivi OLED condivisi fra Chat, Progressi, Alimenti e Settings.
 */
object TangerinesDimens {
    val ScreenHorizontalPadding: Dp = 14.dp
    val CardCornerRadius: Dp = 24.dp
    val CardInnerPadding: Dp = 16.dp
    val SectionSpacing: Dp = 12.dp
    val MinTouchTarget: Dp = 48.dp
    val ChartYAxisWidth: Dp = 40.dp
    val FloatingNavBottomClearance: Dp = 78.dp
}

val LocalLiquidGlassStyle = staticCompositionLocalOf { LiquidGlassStyle.DEEP_OBSIDIAN }

enum class LiquidGlassTone {
    NEUTRAL,
    CRIMSON
}

private data class LiquidGlassRecipe(
    val fillColor: Color,
    val fallbackFillColor: Color,
    val blurRadius: Dp,
    val brightness: Float,
    val contrast: Float,
    val refractionHeight: Dp,
    val refractionAmount: Dp,
    val depthEffect: Boolean,
    val rimIntensity: Float,
    val rimFalloff: Float,
    val innerDarkAlpha: Float
)

private fun recipeFor(style: LiquidGlassStyle): LiquidGlassRecipe = when (style) {
    LiquidGlassStyle.DEEP_OBSIDIAN -> LiquidGlassRecipe(
        fillColor = Color(0xFF0E0E11).copy(alpha = 0.68f),
        fallbackFillColor = Color(0xFF101014).copy(alpha = 0.88f),
        blurRadius = 18.dp,
        brightness = 0.01f,
        contrast = 1.03f,
        refractionHeight = 8.dp,
        refractionAmount = 14.dp,
        depthEffect = false,
        rimIntensity = 0.34f,
        rimFalloff = 1.6f,
        innerDarkAlpha = 0.34f
    )
    LiquidGlassStyle.IOS_REGULAR -> LiquidGlassRecipe(
        fillColor = Color(0xFF18181C).copy(alpha = 0.56f),
        fallbackFillColor = Color(0xFF17171B).copy(alpha = 0.86f),
        blurRadius = 16.dp,
        brightness = 0.02f,
        contrast = 1.05f,
        refractionHeight = 8.dp,
        refractionAmount = 15.dp,
        depthEffect = false,
        rimIntensity = 0.42f,
        rimFalloff = 1.5f,
        innerDarkAlpha = 0.24f
    )
    LiquidGlassStyle.IOS_CLEAR -> LiquidGlassRecipe(
        fillColor = Color(0xFF121216).copy(alpha = 0.36f),
        fallbackFillColor = Color(0xFF141418).copy(alpha = 0.82f),
        blurRadius = 11.dp,
        brightness = 0.03f,
        contrast = 1.06f,
        refractionHeight = 9.dp,
        refractionAmount = 17.dp,
        depthEffect = true,
        rimIntensity = 0.48f,
        rimFalloff = 1.45f,
        innerDarkAlpha = 0.18f
    )
}

/**
 * Superficie Apple iOS 26 Dark Liquid Glass:
 * - Interno pulito e profondo (nessuna striscia bianca plastica o bagliore interno bianco)
 * - Rifrazione pulita solo lungo il bordo curvo (senza dispersione RGB arcobaleno sul testo)
 * - Bordo speculare direzionale ultra-sottile (0.75dp) agli angoli opposti + leggera profondità scura interna
 * - Reagisce istantaneamente al preset scelto in Settings via [LocalLiquidGlassStyle]
 */
@Composable
fun Modifier.liquidGlass(
    shape: CornerBasedShape,
    backdrop: Backdrop? = null,
    tone: LiquidGlassTone = LiquidGlassTone.NEUTRAL,
    styleOverride: LiquidGlassStyle? = null,
    elevatedBorder: Boolean = false
): Modifier {
    val activeStyle = styleOverride ?: LocalLiquidGlassStyle.current
    val recipe = recipeFor(activeStyle)
    val activeBackdrop = backdrop ?: emptyBackdrop()
    val hasLiveBackdrop = backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    return this.drawBackdrop(
        backdrop = activeBackdrop,
        shape = { shape },
        effects = {
            if (backdrop != null) {
                vibrancy()
                colorControls(
                    brightness = if (tone == LiquidGlassTone.CRIMSON) 0.02f else recipe.brightness,
                    contrast = if (tone == LiquidGlassTone.CRIMSON) 1.04f else recipe.contrast
                )
                blur(radius = recipe.blurRadius.toPx())
                lens(
                    refractionHeight = recipe.refractionHeight.toPx(),
                    refractionAmount = recipe.refractionAmount.toPx(),
                    depthEffect = if (tone == LiquidGlassTone.CRIMSON) false else recipe.depthEffect,
                    chromaticAberration = false
                )
            }
        },
        highlight = {
            val intensity = when {
                tone == LiquidGlassTone.CRIMSON -> 0.46f
                elevatedBorder -> (recipe.rimIntensity + 0.08f).coerceAtMost(0.58f)
                else -> recipe.rimIntensity
            }
            Highlight(
                width = 0.75.dp,
                blurRadius = 0.35.dp,
                alpha = 1f,
                style = HighlightStyle.Default(
                    intensity = intensity,
                    angle = 45f,
                    falloff = recipe.rimFalloff
                )
            )
        },
        shadow = {
            Shadow(
                radius = 18.dp,
                offset = DpOffset(0.dp, 6.dp),
                color = Color.Black.copy(alpha = 0.56f)
            )
        },
        innerShadow = {
            // Sottile oscuramento interno lungo il perimetro (riflessione totale interna di vetro scuro)
            InnerShadow(
                radius = 8.dp,
                offset = DpOffset.Zero,
                color = Color.Black.copy(
                    alpha = if (tone == LiquidGlassTone.CRIMSON) 0.30f else recipe.innerDarkAlpha
                )
            )
        },
        onDrawSurface = {
            if (tone == LiquidGlassTone.CRIMSON) {
                drawRect(
                    color = if (hasLiveBackdrop) {
                        Color(0xFF2C0E12).copy(alpha = 0.62f)
                    } else {
                        Color(0xFF2A1115).copy(alpha = 0.86f)
                    }
                )
            } else {
                drawRect(
                    color = if (hasLiveBackdrop) recipe.fillColor else recipe.fallbackFillColor
                )
            }
        }
    )
}

/**
 * Pillola attiva discreta in stile iOS 26 Dark Mode (leggero sollevamento traslucido,
 * senza bordi bianchi lucidi o plastificati).
 */
@Composable
fun Modifier.liquidGlassActivePill(shape: CornerBasedShape): Modifier {
    return this
        .clip(shape)
        .background(Color.White.copy(alpha = 0.095f), shape)
        .border(
            width = 0.5.dp,
            brush = Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = 0.14f),
                0.5f to Color.Transparent,
                1.0f to Color.Transparent
            ),
            shape = shape
        )
}

enum class DotButtonStyle {
    PRIMARY,
    TONAL,
    DESTRUCTIVE
}

/**
 * Allinea al pixel un valore numerico in Doto dot-matrix con la sua unità (kcal, kg, g).
 */
@Composable
fun DotMetricValue(
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
    valueSize: TextUnit = 24.sp,
    valueColor: Color = DotTextPrimary,
    unitColor: Color = DotTextSecondary,
    gap: Dp = 4.dp
) {
    Row(modifier = modifier) {
        Text(
            text = value,
            fontFamily = DotDisplayFont,
            fontWeight = FontWeight.Bold,
            fontSize = valueSize,
            lineHeight = (valueSize.value + 2f).sp,
            color = valueColor,
            maxLines = 1,
            modifier = Modifier.alignByBaseline()
        )
        if (unit.isNotBlank()) {
            Spacer(Modifier.width(gap))
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = unitColor,
                maxLines = 1,
                modifier = Modifier.alignByBaseline()
            )
        }
    }
}

/**
 * Renderizza sia il valore assorbito sia il target/denominatore in Doto dot-matrix,
 * allineati sulla stessa baseline.
 */
@Composable
fun DotRatioMetricValue(
    value: String,
    target: String,
    unit: String = "",
    modifier: Modifier = Modifier,
    valueSize: TextUnit = 28.sp,
    targetSize: TextUnit = 17.sp,
    valueColor: Color = DotTextPrimary,
    targetColor: Color = DotTextSecondary,
    unitColor: Color = DotTextSecondary,
    gap: Dp = 4.dp
) {
    Row(modifier = modifier) {
        Text(
            text = value,
            fontFamily = DotDisplayFont,
            fontWeight = FontWeight.Bold,
            fontSize = valueSize,
            lineHeight = (valueSize.value + 2f).sp,
            color = valueColor,
            maxLines = 1,
            modifier = Modifier.alignByBaseline()
        )
        Spacer(Modifier.width(gap))
        Text(
            text = "/ $target",
            fontFamily = DotDisplayFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = targetSize,
            lineHeight = (targetSize.value + 2f).sp,
            color = targetColor,
            maxLines = 1,
            modifier = Modifier.alignByBaseline()
        )
        if (unit.isNotBlank()) {
            Spacer(Modifier.width(gap))
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = unitColor,
                maxLines = 1,
                modifier = Modifier.alignByBaseline()
            )
        }
    }
}

@Composable
fun DotScreenHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TangerinesDimens.ScreenHorizontalPadding, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = DotDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                letterSpacing = 1.sp,
                color = DotTextPrimary,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = DotTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun DotHeaderIconPill(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = DotTextSecondary,
    liquidGlass: Boolean = false
) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = modifier
            .size(40.dp)
            .then(
                if (liquidGlass) {
                    Modifier.liquidGlass(shape = shape)
                } else {
                    Modifier
                        .clip(shape)
                        .background(DotSurfaceRaised)
                        .border(1.dp, DotDivider, shape)
                }
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun DotHeaderActionPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = DotAccent,
    highlighted: Boolean = false,
    showAccentDot: Boolean = false,
    enabled: Boolean = true,
    liquidGlass: Boolean = false
) {
    val shape = RoundedCornerShape(14.dp)
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showAccentDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(DotAccent)
                )
                Spacer(Modifier.width(6.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = DotTextPrimary,
                maxLines = 1
            )
        }
    }

    if (liquidGlass) {
        Box(
            modifier = modifier
                .alpha(if (enabled) 1f else 0.45f)
                .liquidGlass(shape = shape, elevatedBorder = highlighted)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    } else {
        Surface(
            shape = shape,
            color = if (highlighted) DotSurfaceInteractive else DotSurfaceRaised,
            modifier = modifier
                .alpha(if (enabled) 1f else 0.45f)
                .clip(shape)
                .border(
                    1.dp,
                    if (highlighted) DotBorderSubtle else DotDivider,
                    shape
                )
                .clickable(enabled = enabled, onClick = onClick)
        ) {
            content()
        }
    }
}

@Composable
fun DotSelectablePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentDotColor: Color = DotAccent
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) DotSurfaceInteractive else DotSurfaceElevated,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = 1.dp,
                color = if (selected) DotBorderSubtle else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(accentDotColor)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) DotTextPrimary else DotTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun DotMiniSegment(
    label: String,
    selected: Boolean,
    dotColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) DotSurfaceInteractive else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) DotTextPrimary else DotTextSecondary,
            maxLines = 1
        )
    }
}

@Composable
fun DotSegmentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentDot: Boolean = false,
    accentDotColor: Color = DotAccent,
    useGlassActiveStyle: Boolean = false,
    activeShape: CornerBasedShape = RoundedCornerShape(12.dp)
) {
    Row(
        modifier = modifier
            .then(
                if (selected && useGlassActiveStyle) {
                    Modifier.liquidGlassActivePill(activeShape)
                } else {
                    Modifier
                        .clip(activeShape)
                        .background(if (selected) DotSurfaceInteractive else Color.Transparent)
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selected || accentDot) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(if (accentDot) DotPeriwinkle else accentDotColor)
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) DotTextPrimary else DotTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun DotSectionEyebrow(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        color = DotTextSecondary,
        modifier = modifier
    )
}

@Composable
fun DotFilledTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    suffix: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    singleLine: Boolean = true
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                color = DotTextSecondary,
                modifier = Modifier.padding(start = 2.dp, bottom = 5.dp)
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = if (placeholder.isNotBlank()) {
                {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = DotTextSecondary.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else null,
            suffix = suffix?.let {
                {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelMedium,
                        color = DotTextSecondary
                    )
                }
            },
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            singleLine = singleLine,
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = DotTextPrimary),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = DotSurfaceInteractive,
                unfocusedContainerColor = DotSurfaceInteractive,
                focusedBorderColor = DotBorderSubtle,
                unfocusedBorderColor = DotOutline,
                focusedTextColor = DotTextPrimary,
                unfocusedTextColor = DotTextPrimary,
                cursorColor = DotAccent
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Tile numerico interattivo in Doto (per obiettivi giornalieri e valori nutrizionali per 100g).
 */
@Composable
fun DotMetricTileInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    unit: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
    placeholder: String = "0",
    keyboardType: KeyboardType = KeyboardType.Decimal
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = DotSurfaceElevated,
        modifier = modifier.border(1.dp, DotOutline, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = DotTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.fillMaxWidth()
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    cursorBrush = SolidColor(DotAccent),
                    textStyle = TextStyle(
                        fontFamily = DotDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        lineHeight = 22.sp,
                        color = DotTextPrimary
                    ),
                    decorationBox = { innerTextField ->
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (value.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    fontFamily = DotDisplayFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                    lineHeight = 22.sp,
                                    color = DotTextSecondary.copy(alpha = 0.45f),
                                    maxLines = 1
                                )
                            }
                            innerTextField()
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                if (unit.isNotBlank()) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelSmall,
                        color = DotTextSecondary,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DotActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    style: DotButtonStyle = DotButtonStyle.TONAL,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    val bg = when (style) {
        DotButtonStyle.PRIMARY -> DotAccent
        DotButtonStyle.TONAL -> DotSurfaceInteractive
        DotButtonStyle.DESTRUCTIVE -> DotAccentContainer
    }
    val fg = when (style) {
        DotButtonStyle.PRIMARY -> DotTextPrimary
        DotButtonStyle.TONAL -> DotTextPrimary
        DotButtonStyle.DESTRUCTIVE -> DotAccent
    }
    val borderColor = when (style) {
        DotButtonStyle.PRIMARY -> Color.Transparent
        DotButtonStyle.TONAL -> DotOutline
        DotButtonStyle.DESTRUCTIVE -> DotAccent.copy(alpha = 0.4f)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        modifier = modifier
            .height(TangerinesDimens.MinTouchTarget)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled && !loading, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = fg
                )
            } else {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun DotSheetHeader(
    title: String,
    subtitle: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    titleUsesDotFont: Boolean = true,
    trailingExtra: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = if (titleUsesDotFont) DotDisplayFont else TangerinesBodyFont,
                style = MaterialTheme.typography.titleLarge,
                fontSize = if (titleUsesDotFont) 19.sp else 20.sp,
                letterSpacing = if (titleUsesDotFont) 0.8.sp else (-0.1).sp,
                fontWeight = FontWeight.Bold,
                color = DotTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = DotTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            trailingExtra?.invoke()
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(DotSurfaceInteractive)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Chiudi",
                    tint = DotTextSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
fun DotMacroBadge(
    prefix: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = DotSurfaceElevated,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = prefix,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.5.sp,
                color = DotTextPrimary
            )
        }
    }
}

@Composable
fun DotMacroDistributionBar(
    proteinGrams: Double,
    carbsGrams: Double,
    fatGrams: Double,
    modifier: Modifier = Modifier,
    height: Dp = 3.dp
) {
    val pCal = (proteinGrams * 4.0).coerceAtLeast(0.0)
    val cCal = (carbsGrams * 4.0).coerceAtLeast(0.0)
    val fCal = (fatGrams * 9.0).coerceAtLeast(0.0)
    val total = (pCal + cCal + fCal).coerceAtLeast(1.0)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
    ) {
        Box(
            Modifier
                .weight((pCal / total).toFloat().coerceAtLeast(0.01f))
                .fillMaxSize()
                .background(DotPeriwinkle)
        )
        Box(
            Modifier
                .weight((cCal / total).toFloat().coerceAtLeast(0.01f))
                .fillMaxSize()
                .background(DotTextPrimary.copy(alpha = 0.88f))
        )
        Box(
            Modifier
                .weight((fCal / total).toFloat().coerceAtLeast(0.01f))
                .fillMaxSize()
                .background(FatAccent)
        )
    }
}
