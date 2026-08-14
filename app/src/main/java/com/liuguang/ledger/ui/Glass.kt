package com.liuguang.ledger.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RenderEffect as PlatformRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.liuguang.ledger.data.AppState
import com.liuguang.ledger.ui.theme.LocalDarkTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * GPU strips are captured at half resolution (one captured pixel equals two
 * screen pixels), blurred on the GPU, and upscaled back by the bar. The
 * software fallback below uses a coarser quarter-resolution grid.
 */
private const val GPU_STRIP_SCALE = 0.5f
private const val CPU_STRIP_SCALE = 0.25f

/** Blur radius for a captured strip, in strip pixels (4 screen px each). */
private const val LIVE_BLUR_RADIUS = 7

/** GPU blur radius in strip pixels (two screen px each at 0.5 scale). */
private const val GPU_BLUR_RADIUS_PX = 16f

/**
 * Android 12+ can blur the captured page layer directly on the GPU with the
 * platform [PlatformRenderEffect]. This removes the per-frame software
 * readback completely, which is the only way the bars can follow a 120Hz
 * display without stalling the UI thread. Older devices keep the software
 * readback + box blur pipeline below (their displays are 60Hz, so the
 * readback fits comfortably inside a frame).
 */
private val gpuBlurAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * One low-resolution strip of the page content, sampled by ONE glass bar.
 * All strips live inside ONE shared tiled layer: the bars are stacked
 * vertically in the same bitmap, so the whole frame needs a single GPU
 * readback instead of one readback per bar.
 */
class StripRegion(
    val layer: GraphicsLayer?,
    val scale: Float
) {
    var bounds by mutableStateOf(Rect.Zero)
    // Vertical position of this bar's region inside the shared tiled bitmap.
    @Volatile var tileOffsetY = 0
    @Volatile var snapshot: Bitmap? = null
    // Compose state so the bars recompose the moment a new snapshot arrives.
    var version by mutableStateOf(0)
}

class BackdropState(
    val tiledLayer: GraphicsLayer,
    val scale: Float,
    val gpuBlur: Boolean
) {
    val strips = mutableStateListOf<StripRegion>()
    // Bumped by the scrolling pages. Reading this inside drawWithContent makes
    // Compose re-record the strip layers even though a child list scroll does
    // not redraw the parent draw modifier on its own.
    internal val changeTick = mutableStateOf(0L)

    fun notifyContentChanged() {
        changeTick.value++
    }
}

val LocalBackdrop = staticCompositionLocalOf<BackdropState?> { null }

@Composable
fun LiquidBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
    overlay: @Composable BoxScope.() -> Unit = {}
) {
    val dark = LocalDarkTheme.current
    val glassEnabled = AppState.liquidGlass.value
    val tiledLayer = rememberGraphicsLayer()
    val backdropState = remember {
        BackdropState(
            tiledLayer = tiledLayer,
            scale = if (gpuBlurAvailable) GPU_STRIP_SCALE else CPU_STRIP_SCALE,
            gpuBlur = gpuBlurAvailable
        )
    }
    // Software fallback for Android 8-11: one readback per frame from the
    // shared tiled layer, aligned to the display frame clock. These devices
    // are 60Hz, so the readback fits inside the frame budget. On Android 12+
    // this whole loop is skipped: the bars draw the GPU-blurred layers
    // directly and there is no readback at all.
    if (glassEnabled && !backdropState.gpuBlur) {
        LaunchedEffect(backdropState) {
            var lastDirty = -1L
            snapshotFlow { backdropState.changeTick.value }.collect { dirty ->
                if (dirty == lastDirty) return@collect
                lastDirty = dirty
                // Wait for the next display frame so the tiled layer recorded
                // by this frame's draw pass is ready, then read it back ONCE.
                withFrameNanos { }
                val ordered = backdropState.strips
                    .asSequence()
                    .filter { !it.bounds.isEmpty }
                    .sortedBy { it.bounds.top }
                    .toList()
                if (ordered.isNotEmpty()) {
                    try {
                        val raw = backdropState.tiledLayer.toImageBitmap().asAndroidBitmap()
                        val soft = if (raw.config == Bitmap.Config.HARDWARE) {
                            val copy = raw.copy(Bitmap.Config.ARGB_8888, true)
                            raw.recycle()
                            copy
                        } else if (!raw.isMutable) {
                            raw.copy(Bitmap.Config.ARGB_8888, true)
                        } else {
                            raw
                        }
                        // Never recycle `soft` here: a bar may be blurring the
                        // previous snapshot on a background thread right now.
                        // Software bitmaps are collected normally by the GC.
                        for (strip in ordered) {
                            val w = (strip.bounds.width * strip.scale).toInt().coerceAtLeast(1)
                            val h = (strip.bounds.height * strip.scale).toInt().coerceAtLeast(1)
                            val crop = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            Canvas(crop).drawBitmap(soft, 0f, -strip.tileOffsetY.toFloat(), null)
                            strip.snapshot = crop
                            strip.version++
                        }
                    } catch (t: Throwable) {
                        // Keep the static texture look instead of crashing.
                        for (strip in ordered) strip.snapshot = null
                    }
                }
            }
        }
    }
    CompositionLocalProvider(
        LocalBackdrop provides backdropState
    ) {
        Box(
            modifier = modifier.fillMaxSize()
        ) {
            // Record ONLY the background + page content into the shared tiled
            // layer. The glass bars are drawn in the overlay slot above, so
            // they never end up inside the layer (which would make each bar
            // blur its own previous frame instead of the content scrolling
            // beneath).
            Box(
                Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        // Draw the page normally, then record a scaled-down
                        // copy of each bar region into that bar's strip layer.
                        // The DrawScope extension overload of record() is the
                        // one that retargets THIS scope to the layer canvas.
                        drawContent()
                        // Reading the tick inside the draw phase registers a
                        // snapshot dependency so every scroll frame re-records
                        // the strips even though the scrolling list redraws on
                        // its own.
                        @Suppress("UNUSED_EXPRESSION")
                        backdropState.changeTick.value
                        if (glassEnabled) {
                            if (backdropState.gpuBlur) {
                                // GPU path: record each bar's own
                                // half-resolution layer. The blur effect is
                                // attached to the layer itself and applied
                                // when the bar draws it, so nothing is read
                                // back to the CPU.
                                for (strip in backdropState.strips) {
                                    val layer = strip.layer ?: continue
                                    if (strip.bounds.isEmpty) continue
                                    val w = (strip.bounds.width * strip.scale).toInt().coerceAtLeast(1)
                                    val h = (strip.bounds.height * strip.scale).toInt().coerceAtLeast(1)
                                    layer.record(size = IntSize(w, h)) {
                                        withTransform({
                                            translate(
                                                -strip.bounds.left * strip.scale,
                                                -strip.bounds.top * strip.scale
                                            )
                                            scale(strip.scale, strip.scale, pivot = Offset.Zero)
                                        }) {
                                            this@drawWithContent.drawContent()
                                        }
                                    }
                                }
                            } else {
                                // Software path: stack both bar regions in
                                // one tiled layer so the fallback needs a
                                // single readback per frame.
                                val ordered = backdropState.strips
                                    .asSequence()
                                    .filter { !it.bounds.isEmpty }
                                    .sortedBy { it.bounds.top }
                                    .toList()
                                var tiledW = 1
                                var tiledH = 0
                                for (strip in ordered) {
                                    strip.tileOffsetY = tiledH
                                    val w = (strip.bounds.width * strip.scale).toInt().coerceAtLeast(1)
                                    val h = (strip.bounds.height * strip.scale).toInt().coerceAtLeast(1)
                                    tiledW = maxOf(tiledW, w)
                                    tiledH += h
                                }
                                if (ordered.isEmpty()) return@drawWithContent
                                backdropState.tiledLayer.record(size = IntSize(tiledW, tiledH)) {
                                    for (strip in ordered) {
                                        withTransform({
                                            translate(
                                                -strip.bounds.left * strip.scale,
                                                -strip.bounds.top * strip.scale + strip.tileOffsetY
                                            )
                                            scale(strip.scale, strip.scale, pivot = Offset.Zero)
                                        }) {
                                            this@drawWithContent.drawContent()
                                        }
                                    }
                                }
                            }
                        }
                    }
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(if (dark) Color(0xFF202020) else Color(0xFFF3F3F3))
                }
                content()
            }
            overlay()
        }
    }
}

/**
 * A self-contained liquid-glass bar. Its lower layer is a colorful texture
 * blurred by our own CPU Gaussian blur (see [LiquidTexture]) — so the heavy
 * frosted blur is real and renders identically on every device, with no
 * dependency on backdrop-blur / RenderEffect APIs.
 */
@Composable
fun LiquidGlassBar(
    shape: Shape,
    modifier: Modifier = Modifier,
    blurLevel: Int = 9,
    frostTint: Brush? = null,
    edgeColor: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val dark = LocalDarkTheme.current
    val density = LocalDensity.current
    val backdropState = LocalBackdrop.current
    val stripLayer = rememberGraphicsLayer()
    val strip = remember(backdropState) {
        backdropState?.let {
            StripRegion(
                layer = if (it.gpuBlur) stripLayer else null,
                scale = it.scale
            )
        }
    }
    DisposableEffect(backdropState, strip) {
        val state = backdropState
        val region = strip
        if (state != null && region != null) {
            if (state.gpuBlur) {
                region.layer?.renderEffect = PlatformRenderEffect
                    .createBlurEffect(
                        GPU_BLUR_RADIUS_PX,
                        GPU_BLUR_RADIUS_PX,
                        Shader.TileMode.CLAMP
                    )
                    .asComposeRenderEffect()
            }
            state.strips.add(region)
        }
        onDispose {
            if (state != null && region != null) {
                state.strips.remove(region)
            }
        }
    }
    var liveBackdrop by remember { mutableStateOf<ImageBitmap?>(null) }
    val gpuBlur = backdropState?.gpuBlur == true
    val glassEnabled = AppState.liquidGlass.value
    val frost = frostTint ?: if (dark) {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.04f), Color.White.copy(alpha = 0.01f))
        )
    } else {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.04f))
        )
    }
    val rim = edgeColor ?: if (dark) {
        Color.White.copy(alpha = 0.38f)
    } else {
        Color.White.copy(alpha = 0.9f)
    }
    // GPU path: draw this bar's blurred page layer directly beneath the
    // frost/texture layers. The platform blur was already attached to the
    // layer, so this draw costs no CPU readback and follows every display
    // frame. The layer is drawn at 1/scale so the half-resolution capture
    // fills the bar 1:1, clipped to the bar's shape.
    val liveBlurModifier = if (gpuBlur && glassEnabled) {
        Modifier.drawBehind {
            val region = strip
            val layer = region?.layer
            if (region != null && layer != null && !region.bounds.isEmpty) {
                val outline = shape.createOutline(size, layoutDirection, this)
                val path = Path().apply { addOutline(outline) }
                clipPath(path) {
                    withTransform({
                        scale(1f / region.scale, 1f / region.scale, pivot = Offset.Zero)
                    }) {
                        drawLayer(layer)
                    }
                }
            }
        }
    } else {
        Modifier
    }
    BoxWithConstraints(
        modifier = modifier
            .then(liveBlurModifier)
            .onGloballyPositioned {
            strip?.bounds = Rect(it.positionInRoot(), it.size.toSize())
        }
    ) {
        val widthPx = with(density) { maxWidth.toPx() }.toInt().coerceAtLeast(1)
        val heightPx = with(density) { maxHeight.toPx() }.toInt().coerceAtLeast(1)
        val texture = remember(widthPx, heightPx, dark, blurLevel, glassEnabled) {
            if (glassEnabled) {
                LiquidTexture.generate(widthPx, heightPx, dark, blurLevel)
            } else {
                null
            }
        }
        // Software fallback for Android 8-11 only: the captured strip is
        // already the exact bar-sized low-res region, so it only needs a
        // blur before display. ONE long-lived worker per bar processes the
        // newest snapshot and skips stale frames; launching a fresh blur
        // task for every frame let the backlog pile up, which is what made
        // the backdrop lag and jump. Scratch buffers are reused so the blur
        // allocates nothing per frame.
        if (!gpuBlur && glassEnabled) {
            LaunchedEffect(strip) {
                val region = strip ?: return@LaunchedEffect
                var handled = -1
                var pixels: IntArray? = null
                var tmp: IntArray? = null
                snapshotFlow { region.version }.collect { version ->
                    if (version == handled) return@collect
                    val snap = region.snapshot ?: return@collect
                    val n = snap.width * snap.height
                    if (pixels == null || pixels!!.size < n) {
                        pixels = IntArray(n)
                        tmp = IntArray(n)
                    }
                    val p = pixels!!
                    val t = tmp!!
                    try {
                        val blurred = withContext(Dispatchers.Default) {
                            LiquidTexture.boxBlur(snap, LIVE_BLUR_RADIUS, p, t)
                        }
                        liveBackdrop = blurred.asImageBitmap()
                        handled = version
                    } catch (cancelled: CancellationException) {
                        // The worker itself was cancelled (for example the
                        // bar left the composition). Keep the backdrop.
                        throw cancelled
                    } catch (error: Throwable) {
                        // Keep the static texture look instead of crashing.
                        liveBackdrop = null
                    }
                }
            }
        }
        if (!gpuBlur && glassEnabled) {
            liveBackdrop?.let { backdrop ->
                Image(
                    bitmap = backdrop,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    filterQuality = FilterQuality.Medium,
                    modifier = Modifier
                        .matchParentSize()
                        .clip(shape)
                )
            }
        }
        if (glassEnabled) {
            Box(
                Modifier
                    .matchParentSize()
                    .clip(shape)
                    .background(frost)
            )
            texture?.let { bitmap ->
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    filterQuality = FilterQuality.Medium,
                    alpha = 0.48f,
                    modifier = Modifier
                        .matchParentSize()
                        .clip(shape)
                )
            }
            // Refraction band hugging the lit edge + bright glass rim.
            Box(
                Modifier
                    .matchParentSize()
                    .clip(shape)
                    .drawBehind {
                        val band = 12.dp.toPx()
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (dark) 0.30f else 0.55f),
                                    Color.Transparent
                                ),
                                start = Offset.Zero,
                                end = Offset(0f, band)
                            ),
                            topLeft = Offset.Zero,
                            size = Size(size.width, band)
                        )
                        val glow = 9.dp.toPx()
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (dark) 0.12f else 0.22f)
                                ),
                                start = Offset(0f, size.height - glow),
                                end = Offset(0f, size.height)
                            ),
                            topLeft = Offset(0f, size.height - glow),
                            size = Size(size.width, glow)
                        )
                    }
                    .border(1.2.dp, rim, shape)
            )
        } else {
            // Liquid glass disabled: a plain solid bar. Pure white in light
            // mode; a matching solid dark surface in dark mode so the bar
            // does not glare against the dark theme.
            Box(
                Modifier
                    .matchParentSize()
                    .clip(shape)
                    .background(if (dark) Color(0xFF202020) else Color.White)
            )
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    corner: Dp = 18.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val dark = LocalDarkTheme.current
    val shape = RoundedCornerShape(corner)
    val tint = if (dark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.66f)
    val stroke = if (dark) Color.White.copy(alpha = 0.10f) else Color(0x268C8C8C)

    var base = Modifier
        .clip(shape)
        .background(tint)
        .border(width = 1.dp, color = stroke, shape = shape)
    if (onClick != null) {
        base = base.clickable(onClick = onClick)
    }
    Column(
        modifier = base.then(modifier).padding(contentPadding),
        content = content
    )
}

@Composable
fun GlassChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false
) {
    val dark = LocalDarkTheme.current
    val shape = RoundedCornerShape(50)
    val bg = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        if (dark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.55f)
    }
    val stroke = if (selected) Color.Transparent
    else if (dark) Color.White.copy(alpha = 0.10f) else Color(0x268C8C8C)
    val fg = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(width = 1.dp, color = stroke, shape = shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
fun AccentButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val dark = LocalDarkTheme.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (enabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    if (dark) Color.White.copy(alpha = 0.10f) else Color(0x338C8C8C)
                }
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun EmojiBadge(emoji: String, modifier: Modifier = Modifier) {
    val dark = LocalDarkTheme.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (dark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.8f))
            .border(
                width = 1.dp,
                color = if (dark) Color.White.copy(alpha = 0.10f) else Color(0x268C8C8C),
                shape = RoundedCornerShape(12.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(text = emoji, fontSize = 20.sp)
    }
}

@Composable
fun StatusBarHeight(): Dp =
    WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

@Composable
fun TopBarHeight(): Dp = StatusBarHeight() + 62.dp

@Composable
fun FrostedTopBand(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val dark = LocalDarkTheme.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(TopBarHeight())
            .shadow(
                elevation = 10.dp,
                shape = RectangleShape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (dark) 0.45f else 0.10f),
                spotColor = Color.Black.copy(alpha = if (dark) 0.45f else 0.14f)
            )
    ) {
        LiquidGlassBar(
            shape = RectangleShape,
            modifier = Modifier.fillMaxSize(),
            blurLevel = 8,
            frostTint = if (dark) {
                Brush.verticalGradient(
                    listOf(Color(0x2E282828), Color(0x0F202020))
                )
            } else {
                Brush.verticalGradient(
                    listOf(Color(0x38FFFFFF), Color(0x12FFFFFF))
                )
            }
        ) {
            content()
        }
    }
}
