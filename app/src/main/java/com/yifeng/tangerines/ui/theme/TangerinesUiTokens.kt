package com.yifeng.tangerines.ui.theme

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    tint: Color = DotTextSecondary
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(DotSurfaceRaised)
            .border(1.dp, DotDivider, RoundedCornerShape(13.dp))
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
    enabled: Boolean = true
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) DotSurfaceInteractive else DotSurfaceRaised,
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(14.dp))
            .border(
                1.dp,
                if (highlighted) DotBorderSubtle else DotDivider,
                RoundedCornerShape(14.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
    ) {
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
    accentDotColor: Color = DotAccent
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) DotSurfaceInteractive else Color.Transparent)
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
