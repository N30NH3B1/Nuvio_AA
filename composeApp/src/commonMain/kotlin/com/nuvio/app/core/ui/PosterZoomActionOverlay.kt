package com.nuvio.app.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import coil3.compose.AsyncImage
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Geometry of the shelf card that was long-pressed, captured in root coordinates
 * right before the long-press callback fires. Used as the start frame of the
 * shared-element zoom in [NuvioPosterZoomActionOverlay].
 */
data class PosterZoomAnchor(
    val boundsInRoot: Rect,
    val imageUrl: String?,
    val cornerRadius: Dp,
) {
    internal var source: PosterLiftSource? = null
}

/**
 * Hand-off slot between the pressed card and the overlay host. The card stashes
 * its anchor synchronously inside the long-press callback; the host consumes it
 * in the same call stack, so the value can never go stale.
 */
object PosterZoomAnchorHolder {
    private var pending: PosterZoomAnchor? = null

    fun stash(anchor: PosterZoomAnchor) {
        pending = anchor
    }

    fun consume(): PosterZoomAnchor? = pending.also { pending = null }
}

enum class PosterZoomOverlayExitAnimation {
    COLLAPSE,
    DISINTEGRATE,
}

class PosterZoomOverlayAction(
    val icon: ImageVector,
    val label: String,
    val isDestructive: Boolean = false,
    val exitAnimation: PosterZoomOverlayExitAnimation = if (isDestructive) {
        PosterZoomOverlayExitAnimation.DISINTEGRATE
    } else {
        PosterZoomOverlayExitAnimation.COLLAPSE
    },
    val onSelected: () -> Unit,
)

private enum class PosterZoomPhase {
    Open,
    Closing,
    Disintegrating,
}

private const val PosterZoomVisibilityThreshold = 0.0005f
private val PosterZoomExpandSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 340f,
    visibilityThreshold = PosterZoomVisibilityThreshold,
)
private val PosterZoomCollapseSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 460f,
    visibilityThreshold = PosterZoomVisibilityThreshold,
)
private val PosterZoomMenuSpring = spring<Float>(
    dampingRatio = 0.8f,
    stiffness = 420f,
    visibilityThreshold = Spring.DefaultDisplacementThreshold,
)

/**
 * Apple-style long-press preview: the pressed poster lifts off the shelf and
 * springs into a preview, with the blurred and dimmed app behind it.
 * Actions appear under the preview in portrait and beside it in landscape. Destructive actions burn
 * the centred poster away with [DisintegratingContainer] instead of zooming back.
 */
@Composable
internal fun NuvioPosterZoomActionOverlay(
    imageUrl: String?,
    title: String,
    subtitle: String?,
    isWatched: Boolean = false,
    blurred: Boolean = false,
    depthSurface: NuvioCardDepthSurface = NuvioCardDepthSurface.Posters,
    anchor: PosterZoomAnchor?,
    actions: List<PosterZoomOverlayAction>,
    hazeState: HazeState,
    onDismissed: () -> Unit,
    modifier: Modifier = Modifier,
    landscapeBrowsing: Boolean = LocalLandscapeBrowsing.current,
    anchorContainsTitle: Boolean = false,
    fallbackAspectRatio: Float = 0.675f,
    driverSide: LandscapeDriverSide = LocalLandscapeDriverSide.current,
) {
    val tokens = MaterialTheme.nuvio
    val previewShape = RoundedCornerShape(PosterZoomFinalCornerRadius)
    val hapticFeedback = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val source = remember(anchor) { anchor?.source }
    val currentOnDismissed by rememberUpdatedState(onDismissed)

    // A context menu shows a snapshot of the moment it was invoked; don't let
    // repository updates mid-animation relabel or reorder the rows.
    val frozenActions = remember { actions }

    val zoom = remember { Animatable(0f) }
    val scrim = remember { Animatable(0f) }
    val menu = remember { Animatable(0f) }
    val shadowFade = remember { Animatable(1f) }
    var phase by remember { mutableStateOf(PosterZoomPhase.Open) }
    var destructiveAction by remember { mutableStateOf<PosterZoomOverlayAction?>(null) }
    var returnBounds by remember { mutableStateOf<Rect?>(null) }
    var lifted by remember { mutableStateOf(false) }
    var showFallback by remember { mutableStateOf(source == null) }

    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var slotBounds by remember { mutableStateOf<Rect?>(null) }

    DisposableEffect(source) {
        onDispose { source?.land() }
    }

    LaunchedEffect(slotBounds != null, phase) {
        if (slotBounds == null || phase != PosterZoomPhase.Open) return@LaunchedEffect
        lifted = source?.lift() == true
        showFallback = !lifted
        launch { scrim.animateTo(1f, tween(durationMillis = 260, easing = NuvioTokens.Motion.standard)) }
        launch { zoom.animateTo(1f, PosterZoomExpandSpring) }
        launch {
            delay(60)
            menu.animateTo(1f, PosterZoomMenuSpring)
        }
    }

    fun close(afterClose: (() -> Unit)? = null) {
        if (phase != PosterZoomPhase.Open) return
        returnBounds = source?.bounds
        phase = PosterZoomPhase.Closing
        scope.launch {
            coroutineScope {
                launch { menu.animateTo(0f, tween(durationMillis = 140)) }
                launch {
                    delay(80)
                    scrim.animateTo(0f, tween(durationMillis = 260, easing = NuvioTokens.Motion.standard))
                }
                launch { zoom.animateTo(0f, PosterZoomCollapseSpring) }
            }
            currentOnDismissed()
            afterClose?.invoke()
        }
    }

    fun select(action: PosterZoomOverlayAction) {
        if (phase != PosterZoomPhase.Open) return
        if (action.exitAnimation == PosterZoomOverlayExitAnimation.DISINTEGRATE) {
            phase = PosterZoomPhase.Disintegrating
            destructiveAction = action
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            scope.launch {
                launch { menu.animateTo(0f, tween(durationMillis = 160)) }
                launch { shadowFade.animateTo(0f, tween(durationMillis = 350)) }
            }
        } else {
            close(afterClose = action.onSelected)
        }
    }

    PlatformBackHandler(enabled = true) {
        close()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates -> rootOrigin = coordinates.positionInRoot() }
            .pointerInput(Unit) {
                detectTapGestures { close() }
            },
    ) {
        val anchorAspect = anchor
            ?.boundsInRoot
            ?.takeIf { it.height > 0f }
            ?.let { it.width / it.height }
            ?: fallbackAspectRatio
        val aspect = anchorAspect.coerceIn(0.35f, 2.4f)
        val insets = WindowInsets.safeDrawing.asPaddingValues()
        val layoutDirection = LocalLayoutDirection.current
        val margin = NuvioTokens.Space.s16
        val gap = NuvioTokens.Space.s20
        val safeWidth = (maxWidth - insets.calculateLeftPadding(layoutDirection) -
            insets.calculateRightPadding(layoutDirection) - margin * 2).coerceAtLeast(0.dp)
        val safeHeight = (maxHeight - insets.calculateTopPadding() -
            insets.calculateBottomPadding() - margin * 2).coerceAtLeast(0.dp)
        val rowWidth = min(800.dp, safeWidth)
        val menuWidth = if (landscapeBrowsing) min(340.dp, rowWidth * 0.49f)
            else min(280.dp, maxWidth - NuvioTokens.Space.s48)
        val showPreviewTitle = !landscapeBrowsing || !anchorContainsTitle || showFallback
        val maxPosterWidth = when {
            landscapeBrowsing -> (rowWidth - menuWidth - gap).coerceAtLeast(0.dp)
            aspect >= 1f -> maxWidth * 0.8f
            else -> maxWidth * 0.6f
        }
        val titleReserve = if (showPreviewTitle) 80.dp else 0.dp
        val maxPosterHeight = if (landscapeBrowsing) (safeHeight - titleReserve).coerceAtLeast(0.dp)
            else maxHeight * 0.44f
        val posterHeight = min(maxPosterWidth / aspect, maxPosterHeight)
        val posterWidth = posterHeight * aspect

        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeEffect(state = hazeState) {
                    blurRadius = 36.dp
                    inputScale = HazeInputScale.Auto
                    noiseFactor = 0f
                    blurredEdgeTreatment = BlurredEdgeTreatment.Rectangle
                    clipToAreasBounds = false
                    expandLayerBounds = true
                    alpha = scrim.value.coerceIn(0f, 1f)
                },
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Color.Black.copy(alpha = 0.45f * scrim.value.coerceIn(0f, 1f)),
                ),
        )

        val posterSlot: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .size(width = posterWidth, height = posterHeight)
                    .onGloballyPositioned { coordinates -> slotBounds = coordinates.boundsInRoot() },
            )
        }
        val previewTitle: @Composable (Modifier) -> Unit = { titleModifier ->
            PosterZoomPreviewTitle(title, subtitle, titleModifier, menuProgress = { menu.value })
        }
        val actionMenu: @Composable () -> Unit = {
            PosterZoomActionMenu(
                actions = frozenActions,
                enabled = phase == PosterZoomPhase.Open,
                onSelected = ::select,
                menuProgress = { menu.value },
                modifier = Modifier.width(menuWidth),
                landscapeMaxHeight = safeHeight.takeIf { landscapeBrowsing },
            )
        }

        if (landscapeBrowsing) {
            Box(
                modifier = Modifier.fillMaxSize().padding(insets).padding(margin),
                contentAlignment = Alignment.Center,
            ) {
                OrderedLandscapeRow(
                    direction = driverSide.rowDirection,
                    modifier = Modifier.width(rowWidth),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    actionMenu()
                    Column(
                        modifier = Modifier.width(maxPosterWidth),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        posterSlot()
                        if (showPreviewTitle) {
                            Spacer(Modifier.height(NuvioTokens.Space.s10))
                            previewTitle(Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        } else {
            val columnWidth = max(posterWidth, menuWidth)
            Column(
                modifier = Modifier.align(Alignment.Center).width(columnWidth),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                posterSlot()
                Spacer(Modifier.height(NuvioTokens.Space.s18))
                previewTitle(Modifier.width(columnWidth))
                Spacer(Modifier.height(NuvioTokens.Space.s14))
                actionMenu()
            }
        }

        // The travelling poster itself, drawn above the slot column.
        Box(
            modifier = Modifier
                .align(AbsoluteAlignment.TopLeft)
                .size(width = posterWidth, height = posterHeight)
                .then(
                    if (showPreviewTitle) Modifier else Modifier.semantics {
                        contentDescription = if (subtitle.isNullOrBlank()) title else "$title, $subtitle"
                    },
                )
                .graphicsLayer {
                    val slot = slotBounds
                    if (slot == null || slot.width <= 0f) {
                        alpha = 0f
                        return@graphicsLayer
                    }
                    val progress = zoom.value
                    val clamped = progress.coerceIn(0f, 1f)
                    val start = returnBounds ?: posterStartBounds(anchor = anchor, slot = slot)
                    val scale = lerp(start.width / slot.width, 1f, progress)
                    scaleX = scale
                    scaleY = lerp(start.height / slot.height, 1f, progress)
                    transformOrigin = TransformOrigin(0f, 0f)
                    translationX = lerp(start.left, slot.left, progress) - rootOrigin.x
                    translationY = lerp(start.top, slot.top, progress) - rootOrigin.y
                    alpha = when {
                        lifted -> 1f
                        !showFallback -> 0f
                        anchor == null -> clamped
                        else -> (clamped / 0.08f).coerceIn(0f, 1f)
                    }
                    shape = RoundedCornerShape(
                        if (lifted && anchor != null) {
                            anchor.cornerRadius.toPx() * slot.width / anchor.boundsInRoot.width
                        } else {
                            posterCornerRadiusPx(anchor, clamped, scale)
                        },
                    )
                    clip = false
                    shadowElevation = NuvioTokens.Space.s24.toPx() * clamped * shadowFade.value
                },
        ) {
            DisintegratingContainer(
                disintegrating = phase == PosterZoomPhase.Disintegrating,
                onDisintegrationStarted = {
                    destructiveAction?.onSelected?.invoke()
                    destructiveAction = null
                },
                onDisintegrated = {
                    scope.launch {
                        scrim.animateTo(0f, tween(durationMillis = 300, easing = NuvioTokens.Motion.standard))
                        currentOnDismissed()
                    }
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                if (!showFallback && source != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind { drawLiftedPoster(source) },
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val clamped = zoom.value.coerceIn(0f, 1f)
                                val slot = slotBounds
                                val scale = if (slot != null && slot.width > 0f) {
                                    posterScale(anchor = anchor, slot = slot, progress = zoom.value)
                                } else {
                                    1f
                                }
                                shape = RoundedCornerShape(posterCornerRadiusPx(anchor, clamped, scale))
                                clip = true
                            }
                            .background(tokens.colors.surfaceCard)
                            .nuvioCardDepth(
                                shape = previewShape,
                                surface = depthSurface,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (imageUrl != null) {
                            AsyncImage(
                                model = imageUrl,
                                contentDescription = title,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (blurred) Modifier.blur(NuvioTokens.Space.s18) else Modifier),
                                contentScale = ContentScale.Crop,
                            )
                        } else if (!landscapeBrowsing) {
                            Text(
                                text = title,
                                modifier = Modifier.padding(NuvioTokens.Space.s14),
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.colors.textMuted,
                                textAlign = TextAlign.Center,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        NuvioPosterWatchedOverlay(
                            isWatched = isWatched,
                            modifier = Modifier.graphicsLayer {
                                val slot = slotBounds
                                if (slot != null && slot.width > 0f) {
                                    val scale = posterScale(
                                        anchor = anchor,
                                        slot = slot,
                                        progress = zoom.value,
                                    ).coerceAtLeast(0.001f)
                                    scaleX = 1f / scale
                                    scaleY = 1f / scale
                                    transformOrigin = TransformOrigin(1f, 0f)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PosterZoomPreviewTitle(
    title: String,
    subtitle: String?,
    modifier: Modifier,
    menuProgress: () -> Float,
) {
    val tokens = MaterialTheme.nuvio
    Column(
        modifier = modifier.graphicsLayer {
            val progress = menuProgress().coerceIn(0f, 1f)
            alpha = progress
            translationY = (1f - progress) * NuvioTokens.Space.s10.toPx()
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = tokens.colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = NuvioTokens.Space.s12),
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(NuvioTokens.Space.s4))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.textMuted,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = NuvioTokens.Space.s12),
            )
        }
    }
}

@Composable
private fun PosterZoomActionMenu(
    actions: List<PosterZoomOverlayAction>,
    enabled: Boolean,
    onSelected: (PosterZoomOverlayAction) -> Unit,
    menuProgress: () -> Float,
    modifier: Modifier,
    landscapeMaxHeight: Dp?,
) {
    val tokens = MaterialTheme.nuvio
    val landscape = landscapeMaxHeight != null
    val scrollModifier = if (landscapeMaxHeight != null) {
        Modifier.heightIn(max = landscapeMaxHeight).verticalScroll(rememberScrollState())
    } else {
        Modifier
    }
    Column(
        modifier = modifier
            .graphicsLayer {
                val progress = menuProgress()
                alpha = progress.coerceIn(0f, 1f)
                val scale = 0.62f + 0.38f * progress
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0.5f, if (landscape) 0.5f else 0f)
            }
            .graphicsLayer {
                shape = RoundedCornerShape(NuvioTokens.Space.s20.toPx())
                clip = true
            }
            .background(tokens.colors.surfaceElevated)
            .then(scrollModifier),
    ) {
        actions.forEachIndexed { index, action ->
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(NuvioTokens.Space.hairline)
                        .background(tokens.colors.textPrimary.copy(alpha = 0.08f)),
                )
            }
            PosterZoomMenuRow(
                action = action,
                enabled = enabled,
                onSelected = { onSelected(action) },
                landscape = landscape,
                modifier = Modifier.graphicsLayer {
                    val stagger = index * 0.07f
                    val progress = ((menuProgress().coerceIn(0f, 1f) - stagger) / (1f - stagger))
                        .coerceIn(0f, 1f)
                    alpha = progress
                    translationY = (1f - progress) * NuvioTokens.Space.s8.toPx()
                },
            )
        }
    }
}

@Composable
private fun PosterZoomMenuRow(
    action: PosterZoomOverlayAction,
    enabled: Boolean,
    onSelected: () -> Unit,
    landscape: Boolean,
    modifier: Modifier = Modifier,
) {
    val tokens = MaterialTheme.nuvio
    val contentColor = if (action.isDestructive) tokens.colors.danger else tokens.colors.textPrimary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onSelected)
            .then(if (landscape) Modifier.heightIn(min = NuvioTokens.Space.s48) else Modifier)
            .padding(
                horizontal = NuvioTokens.Space.s18,
                vertical = if (landscape) NuvioTokens.Space.s8 else NuvioTokens.Space.s16,
            ),
        horizontalArrangement = Arrangement.spacedBy(NuvioTokens.Space.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = action.label,
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
            fontWeight = FontWeight.Medium,
            maxLines = if (landscape) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = action.icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(NuvioTokens.Icon.md),
        )
    }
}

private fun lerp(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

private fun posterStartBounds(anchor: PosterZoomAnchor?, slot: Rect): Rect =
    anchor?.boundsInRoot ?: slot.scaleAboutCenter(0.85f)

private fun posterScale(anchor: PosterZoomAnchor?, slot: Rect, progress: Float): Float =
    lerp(posterStartBounds(anchor = anchor, slot = slot).width / slot.width, 1f, progress)

private fun Rect.scaleAboutCenter(factor: Float): Rect {
    val newWidth = width * factor
    val newHeight = height * factor
    return Rect(
        offset = Offset(center.x - newWidth / 2f, center.y - newHeight / 2f),
        size = androidx.compose.ui.geometry.Size(newWidth, newHeight),
    )
}

private fun androidx.compose.ui.unit.Density.posterCornerRadiusPx(
    anchor: PosterZoomAnchor?,
    clampedProgress: Float,
    scale: Float,
): Float {
    val finalRadius = PosterZoomFinalCornerRadius.toPx()
    val startRadius = anchor?.cornerRadius?.toPx() ?: finalRadius
    val apparent = lerp(startRadius, finalRadius, clampedProgress)
    return if (scale > 0f) apparent / scale else apparent
}

private val PosterZoomFinalCornerRadius = NuvioTokens.Space.s18
