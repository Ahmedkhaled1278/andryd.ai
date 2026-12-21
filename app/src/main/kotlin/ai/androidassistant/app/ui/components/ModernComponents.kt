package ai.androidassistant.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ai.androidassistant.app.ui.AppTab
import ai.androidassistant.app.ui.theme.LocalSpatialConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Multi-layered atmospheric radial backdrop creating spatial 3D depth across every screen.
 */
@Composable
fun Modifier.ambientBackdrop(): Modifier {
    val spatial = LocalSpatialConfig.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val base = MaterialTheme.colorScheme.background

    if (!spatial.depthEnabled) {
        return this.background(base)
    }

    val pAlpha = if (spatial.isDark) 0.16f else 0.11f
    val sAlpha = if (spatial.isDark) 0.14f else 0.08f
    val tAlpha = if (spatial.isDark) 0.09f else 0.06f

    return this
        .background(base)
        .drawWithCache {
            val c1 = Offset(size.width * 0.14f, size.height * 0.08f)
            val r1 = size.maxDimension * 0.56f
            val b1 = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = pAlpha), Color.Transparent),
                center = c1,
                radius = r1
            )
            val c2 = Offset(size.width * 0.88f, size.height * 0.22f)
            val r2 = size.maxDimension * 0.50f
            val b2 = Brush.radialGradient(
                colors = listOf(secondary.copy(alpha = sAlpha), Color.Transparent),
                center = c2,
                radius = r2
            )
            val c3 = Offset(size.width * 0.50f, size.height * 0.92f)
            val r3 = size.maxDimension * 0.45f
            val b3 = Brush.radialGradient(
                colors = listOf(tertiary.copy(alpha = tAlpha), Color.Transparent),
                center = c3,
                radius = r3
            )
            onDrawBehind {
                drawCircle(brush = b1, radius = r1, center = c1)
                drawCircle(brush = b2, radius = r2, center = c2)
                drawCircle(brush = b3, radius = r3, center = c3)
            }
        }
}

private object SpatialOrbBitmapCache {
    private val cache = ConcurrentHashMap<Int, ImageBitmap>()
    fun get(resId: Int): ImageBitmap? = cache[resId]
    fun put(resId: Int, bitmap: ImageBitmap) {
        cache[resId] = bitmap
    }
}

/**
 * Decodes the spatial orb drawable off the main thread with downsampling so the first frame
 * commits immediately without stalling SurfaceSyncGroup on cold start.
 */
@Composable
fun SpatialOrbImage(
    @DrawableRes resId: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    sampleSize: Int = 2
) {
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    val bitmap by produceState(
        initialValue = SpatialOrbBitmapCache.get(resId),
        key1 = resId,
        key2 = sampleSize
    ) {
        if (value != null) return@produceState
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize.coerceAtLeast(1)
                    inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeResource(context.resources, resId, opts)?.asImageBitmap()
            }.getOrNull()
        }
        if (decoded != null) {
            SpatialOrbBitmapCache.put(resId, decoded)
            value = decoded
        }
    }

    val currentBitmap = bitmap
    if (currentBitmap != null) {
        Image(
            bitmap = currentBitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.85f),
                            primary.copy(alpha = 0.72f),
                            secondary.copy(alpha = 0.78f),
                            tertiary.copy(alpha = 0.55f)
                        )
                    )
                )
        )
    }
}

/**
 * Spatial 3D glass card with specular top-edge highlight, soft ambient shadow,
 * subtle inner tonal gradient, and spring press physics.
 */
@Composable
fun ModernSurfaceCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    tonalElevation: Dp = 2.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val spatial = LocalSpatialConfig.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null && spatial.depthEnabled) 0.982f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "spatial_card_scale"
    )

    val rimBrush = remember(spatial.depthEnabled, spatial.isDark, borderColor) {
        if (!spatial.depthEnabled) {
            Brush.verticalGradient(listOf(borderColor, borderColor))
        } else if (spatial.isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.16f),
                    borderColor.copy(alpha = 0.42f),
                    Color.Black.copy(alpha = 0.25f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.95f),
                    borderColor.copy(alpha = 0.52f),
                    borderColor.copy(alpha = 0.30f)
                )
            )
        }
    }

    val surfaceBrush = remember(spatial.depthEnabled, spatial.isDark, containerColor) {
        if (!spatial.depthEnabled) {
            Brush.verticalGradient(listOf(containerColor, containerColor))
        } else if (spatial.isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    containerColor.copy(alpha = 0.96f),
                    containerColor.copy(alpha = 0.86f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.94f),
                    containerColor.copy(alpha = 0.92f)
                )
            )
        }
    }

    val elev = if (spatial.depthEnabled) (if (spatial.isDark) 8.dp else 6.dp) else 0.dp
    val shadowAmbient = if (spatial.isDark) Color.Black.copy(alpha = 0.55f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    val shadowSpot = if (spatial.isDark) Color.Black.copy(alpha = 0.65f) else Color.Black.copy(alpha = 0.10f)

    val baseModifier = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .then(
            if (elev > 0.dp) {
                Modifier.shadow(
                    elevation = elev,
                    shape = shape,
                    ambientColor = shadowAmbient,
                    spotColor = shadowSpot
                )
            } else Modifier
        )
        .clip(shape)
        .background(brush = surfaceBrush)
        .border(width = 1.dp, brush = rimBrush, shape = shape)

    if (onClick != null) {
        Column(
            modifier = baseModifier.clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true)
            ) {
                if (spatial.hapticsEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            },
            content = content
        )
    } else {
        Column(
            modifier = baseModifier,
            content = content
        )
    }
}

@Composable
fun IconBadge(
    icon: ImageVector,
    tint: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp
) {
    val spatial = LocalSpatialConfig.current
    val rim = if (spatial.depthEnabled) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (spatial.isDark) 0.24f else 0.72f),
                containerColor.copy(alpha = 0.25f)
            )
        )
    } else {
        Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
    }

    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .size(size)
            .then(
                if (spatial.depthEnabled) {
                    Modifier.shadow(
                        elevation = 4.dp,
                        shape = shape,
                        ambientColor = containerColor.copy(alpha = 0.4f),
                        spotColor = containerColor.copy(alpha = 0.5f)
                    )
                } else Modifier
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        containerColor,
                        containerColor.copy(alpha = 0.78f)
                    )
                )
            )
            .border(width = 1.dp, brush = rim, shape = shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    dotColor: Color,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    pulsing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val pulseAlphaState = if (pulsing) {
        val transition = rememberInfiniteTransition(label = "status_pulse")
        transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dot_alpha"
        )
    } else null

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.30f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer { alpha = pulseAlphaState?.value ?: 1f }
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Composable
fun CopyIconButton(
    textToCopy: String,
    clipLabel: String = "Android AI",
    contentDescription: String = "نسخ",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }

    IconButton(
        onClick = {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText(clipLabel, textToCopy))
            copied = true
        },
        modifier = modifier
    ) {
        Icon(
            imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
            contentDescription = contentDescription,
            modifier = Modifier.size(18.dp),
            tint = if (copied) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Floating 3D glass pill bottom navigation dock with specular rim, elevation,
 * haptic feedback, and proper system navigation bar insets.
 */
@Composable
fun ModernFloatingDock(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    agentRunning: Boolean,
    memoryCount: Int = 0,
    studioGenerating: Boolean = false,
    modifier: Modifier = Modifier
) {
    val spatial = LocalSpatialConfig.current
    val haptics = LocalHapticFeedback.current
    val dockShape = RoundedCornerShape(30.dp)
    val rimBrush = if (spatial.depthEnabled) {
        Brush.verticalGradient(
            if (spatial.isDark) {
                listOf(
                    Color.White.copy(alpha = 0.22f),
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    Color.Black.copy(alpha = 0.30f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.96f),
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.50f),
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                )
            }
        )
    } else {
        Brush.verticalGradient(
            listOf(
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            )
        )
    }

    val dockBg = if (spatial.isDark) {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f)
    } else {
        Color.White.copy(alpha = 0.93f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .then(
                    if (spatial.depthEnabled) {
                        Modifier.shadow(
                            elevation = if (spatial.isDark) 18.dp else 14.dp,
                            shape = dockShape,
                            ambientColor = if (spatial.isDark) Color.Black.copy(alpha = 0.72f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            spotColor = Color.Black.copy(alpha = if (spatial.isDark) 0.8f else 0.14f)
                        )
                    } else Modifier
                )
                .clip(dockShape)
                .background(dockBg)
                .border(width = 1.dp, brush = rimBrush, shape = dockShape)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppTab.entries.forEach { tab ->
                    val selected = tab == currentTab
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (spatial.isDark) 0.9f else 0.95f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "dock_pill"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "dock_tint"
                    )
                    val scale by animateFloatAsState(
                        targetValue = if (selected && spatial.depthEnabled) 1.03f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "dock_scale"
                    )

                    val interactionSource = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(22.dp))
                            .background(pillColor)
                            .then(
                                if (selected && spatial.depthEnabled) {
                                    Modifier.border(
                                        width = 0.8.dp,
                                        color = Color.White.copy(alpha = if (spatial.isDark) 0.16f else 0.65f),
                                        shape = RoundedCornerShape(22.dp)
                                    )
                                } else Modifier
                            )
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(bounded = true)
                            ) {
                                if (spatial.hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSelectTab(tab)
                            }
                            .padding(vertical = 8.dp, horizontal = 1.dp)
                            .testTag("dock_${tab.tag}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label,
                                tint = contentColor,
                                modifier = Modifier.size(20.dp)
                            )
                            if (tab == AppTab.CHAT && agentRunning) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .align(Alignment.TopEnd)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.tertiary)
                                )
                            } else if (tab == AppTab.STUDIO && studioGenerating) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .align(Alignment.TopEnd)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.tertiary)
                                )
                            } else if (tab == AppTab.MEMORY && memoryCount > 0 && !selected) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .align(Alignment.TopEnd)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
