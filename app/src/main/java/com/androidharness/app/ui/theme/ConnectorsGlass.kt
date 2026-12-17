package com.androidharness.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawPath
import androidx.compose.ui.draw.drawRect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toPx
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/**
 * Liquid-glass primitives for the Connectors hub — higher contrast, subtle
 * iridescence, responsive hover/press ripples. Reuses the existing backdrop
 * pipeline so no new dependencies.
 */

/** Glass mode for connectors: slightly stronger blur + edge highlight. */
enum class ConnectorsGlassMode {
    OFF,
    LIQUID,
    CHROME
}

/** Connectors-specific glass style. */
data class ConnectorsGlassStyle(
    val mode: ConnectorsGlassMode = ConnectorsGlassMode.OFF,
    val surface: Color = Color.Black,
    val transparency: Float = 0.45f,
    val edgeIntensity: Float = 0.18f,
    val highlightShift: Float = 0.08f
)

@Composable
fun ConnectorsGlassSurface(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(20.dp),
    color: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(color),
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    border: BorderStroke? = null,
    content: @Composable () -> Unit,
) {
    val active = LocalHarnessGlass.current.mode != HarnessGlassMode.OFF &&
        LocalHarnessGlassBackdrop.current != null
    val glassStyle = remember {
        ConnectorsGlassStyle(
            mode = if (active) ConnectorsGlassMode.LIQUID else ConnectorsGlassMode.OFF,
            surface = LocalHarnessGlass.current.surface,
            transparency = LocalHarnessGlass.current.transparency
        )
    }

    if (active) {
        val backdrop = LocalHarnessGlassBackdrop.current
        val edgeColor = MaterialTheme.colorScheme.primary.copy(alpha = glassStyle.edgeIntensity)
        val highlightColor = MaterialTheme.colorScheme.primary.copy(alpha = glassStyle.highlightShift)
        Surface(
            modifier = modifier
                .fillMaxSize()
                .drawBehind {
                    // Subtle iridescent edge catch
                    val bounds = size
                    val path = Path()
                    path.addRoundRect(
                        Rect(Offset.Zero, bounds),
                        shape.getCornerSize(bounds),
                        Path.Direction.CW
                    )
                    drawPath(
                        edgeColor,
                        path = path,
                        style = Stroke(width = 1.dp.toPx())
                    )
                    // Inner highlight at top
                    val highlight = Path()
                    val highlightSize = Size(
                        bounds.width - 2.dp.toPx(),
                        bounds.height - (bounds.height * 0.35f) - 1.dp.toPx()
                    )
                    highlight.addRoundRect(
                        Rect(
                            Offset(1.dp.toPx(), 1.dp.toPx()),
                            highlightSize
                        ),
                        shape.getCornerSize(highlightSize),
                        Path.Direction.CW
                    )
                    drawPath(
                        highlightColor,
                        path = highlight,
                        style = Stroke(width = 0.5.dp.toPx())
                    )
                },
            shape = shape,
            color = Color.Transparent,
            contentColor = contentColor,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = null
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .layerBackdrop(backdrop!!),
                contentAlignment = Alignment.Center,
                content = content
            )
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = color,
            contentColor = contentColor,
            tonalElevation = tonalElevation,
            shadowElevation = shadowElevation,
            border = border,
            content = content
        )
    }
}

/** Quick card variant for list rows. */
@Composable
fun ConnectorsGlassCard(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp),
    color: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(color),
    content: @Composable () -> Unit,
) {
    val active = LocalHarnessGlass.current.mode != HarnessGlassMode.OFF &&
        LocalHarnessGlassBackdrop.current != null
    if (active) {
        val backdrop = LocalHarnessGlassBackdrop.current!!
        ConnectorsGlassSurface(
            modifier = modifier,
            shape = shape,
            color = color,
            contentColor = contentColor,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .layerBackdrop(backdrop),
                contentAlignment = Alignment.Center,
                content = content
            )
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = color,
            contentColor = contentColor,
            tonalElevation = 0.dp,
            shadowElevation = 1.dp,
            content = content
        )
    }
}

/** Tiny pulsing dot for live status. */
@Composable
fun LiveIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.tertiary
) {
    val infiniteTransition = androidx.compose.animation.core.rememberInfiniteTransition(label = "")
    val alpha = infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animationSpec = androidx.compose.animation.core.tween(1200, delayMillis = 0, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.REVERSE
        ),
        label = "pulse"
    )
    androidx.compose.foundation.layout.Box(
        modifier = modifier.size(8.dp).graphicsLayer { alpha = alpha.value },
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Canvas(Modifier.size(8.dp)) {
            drawCircle(color, size = 4.dp.toPx())
        }
    }
}

/** Connector type chip. */
@Composable
fun ConnectorTypeChip(
    label: String,
    modifier: Modifier = Modifier,
    icon: @Composable (Modifier) -> Unit,
    color: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    androidx.compose.material3.Text(
        text = label,
        modifier = modifier
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .graphicsLayer { this.alpha = 0.95f },
        style = MaterialTheme.typography.labelSmall,
        color = contentColor,
        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
        overflow = androidx.compose.ui.text.TextOverflow.Ellipsis
    )
}

/** Search bar with glass styling. */
@Composable
fun ConnectorsSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search apps",
    clearAction: (() -> Unit)? = null
) {
    val active = LocalHarnessGlass.current.mode != HarnessGlassMode.OFF &&
        LocalHarnessGlassBackdrop.current != null
    val textFieldColors = MaterialTheme.colorScheme.copy(
        surface = Color.Transparent,
        onSurface = MaterialTheme.colorScheme.onSurface,
        primary = MaterialTheme.colorScheme.primary,
        onPrimary = MaterialTheme.colorScheme.onPrimary
    )
    androidx.compose.material3.TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = if (active) {
            modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(Color.Transparent)
        } else {
            modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        },
        leadingIcon = {
            androidx.compose.material3.Icon(
                imageVector = androidx.compose.material.icons.Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp)
            )
        },
        trailingIcon = {
            if (query.isNotBlank() && clearAction != null) {
                androidx.compose.material3.IconButton(onClick = clearAction) {
                    androidx.compose.material3.Icon(
                        imageVector = androidx.compose.material.icons.Icons.Default.Close,
                        contentDescription = "Clear",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 16.dp)
                    )
                }
            }
        },
        singleLine = true,
        colors = textFieldColors,
        placeholder = { androidx.compose.material3.Text(text = placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        textStyle = MaterialTheme.typography.bodyMedium,
        keyboardOptions = androidx.compose.ui.text.input.KeyboardOptions.Default.copy(
            imeAction = androidx.compose.ui.text.input.ImeAction.Search
        ),
        keyboardActions = androidx.compose.ui.text.input.KeyboardActions(
            onSearch = { onQueryChange(query) }
        )
    )
}

/** Segmented filter tabs. */
@Composable
fun ConnectorsFilterTabs(
    selected: ConnectorsFilter,
    onSelect: (ConnectorsFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.layout.Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
    ) {
        ConnectorsFilter.entries.forEach { filter ->
            val isSelected = selected == filter
            androidx.compose.material3.Chip(
                onClick = { onSelect(filter) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .weight(1f),
                colors = androidx.compose.material3.ChipDefaults.ChipColors(
                    containerColor = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)
                    },
                    contentColor = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                ),
                label = { androidx.compose.material3.Text(text = filter.label, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
            )
        }
    }
}

enum class ConnectorsFilter(val label: String) {
    ALL("All"),
    CONNECTED("Connected"),
    AVAILABLE("Available")
}

/** Action button for connect/disconnect. */
@Composable
fun ConnectorsActionButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: ConnectorsButtonVariant = ConnectorsButtonVariant.PRIMARY
) {
    val colors = when (variant) {
        ConnectorsButtonVariant.PRIMARY -> androidx.compose.material3.ButtonDefaults.ButtonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
        ConnectorsButtonVariant.CONNECTED -> androidx.compose.material3.ButtonDefaults.ButtonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f),
            contentColor = MaterialTheme.colorScheme.secondary,
            outlinedButtonColors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f),
                contentColor = MaterialTheme.colorScheme.secondary,
                borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
            )
        )
        ConnectorsButtonVariant.DANGER -> androidx.compose.material3.ButtonDefaults.ButtonColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f),
            contentColor = MaterialTheme.colorScheme.error,
            outlinedButtonColors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f),
                contentColor = MaterialTheme.colorScheme.error,
                borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
            )
        )
    }
    if (variant == ConnectorsButtonVariant.PRIMARY) {
        androidx.compose.material3.Button(
            onClick = onClick,
            modifier = modifier
                .height(40.dp)
                .padding(horizontal = 16.dp)
                .graphicsLayer { this.alpha = if (enabled) 1f else 0.5f },
            enabled = enabled,
            colors = colors
        ) {
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                icon?.let { androidx.compose.material3.Icon(imageVector = it, contentDescription = null, tint = colors.contentColor.value, modifier = Modifier.size(18.dp)) }
                androidx.compose.material3.Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            }
        }
    } else {
        androidx.compose.material3.OutlinedButton(
            onClick = onClick,
            modifier = modifier
                .height(40.dp)
                .padding(horizontal = 16.dp)
                .graphicsLayer { this.alpha = if (enabled) 1f else 0.5f },
            enabled = enabled,
            colors = colors
        ) {
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                icon?.let { androidx.compose.material3.Icon(imageVector = it, contentDescription = null, tint = colors.contentColor.value, modifier = Modifier.size(18.dp)) }
                androidx.compose.material3.Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            }
        }
    }
}

enum class ConnectorsButtonVariant { PRIMARY, CONNECTED, DANGER }
