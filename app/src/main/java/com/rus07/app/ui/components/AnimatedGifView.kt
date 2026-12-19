package com.rus07.app.ui.components

import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.provider.Settings
import android.widget.ImageView
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap

private object GifAssetByteCache {
    private val cache = ConcurrentHashMap<String, ByteArray>()

    fun readBytes(context: android.content.Context, assetPath: String): ByteArray {
        return cache.getOrPut(assetPath) {
            context.assets.open(assetPath).use { it.readBytes() }
        }
    }
}

/**
 * Renders a bundled animated GIF (or animated WebP) from `assets/` using Android 13+'s
 * built-in [ImageDecoder] and [AnimatedImageDrawable] with zero external dependencies.
 *
 * Asset bytes are cached in memory and decoded on [Dispatchers.IO] to avoid UI-thread jank.
 * Respects Android's system "Remove animations" accessibility setting.
 */
@Composable
fun AnimatedGifView(
    assetPath: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    animate: Boolean = true
) {
    val context = LocalContext.current
    val animationsEnabled = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) != 0f
        }.getOrDefault(true)
    }
    val effectiveAnimate = animate && animationsEnabled

    val drawable: Drawable? by produceState<Drawable?>(initialValue = null, key1 = assetPath) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = GifAssetByteCache.readBytes(context.applicationContext, assetPath)
                val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
                ImageDecoder.decodeDrawable(source)
            }.getOrNull()
        }
    }

    DisposableEffect(drawable, effectiveAnimate) {
        val anim = drawable as? AnimatedImageDrawable
        if (anim != null) {
            if (effectiveAnimate) anim.start() else anim.stop()
        }
        onDispose {
            anim?.stop()
        }
    }

    val loaded = drawable
    if (loaded != null) {
        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    this.contentDescription = contentDescription
                    setImageDrawable(loaded)
                }
            },
            update = { view ->
                view.contentDescription = contentDescription
                if (view.drawable !== loaded) {
                    view.setImageDrawable(loaded)
                }
                val anim = loaded as? AnimatedImageDrawable
                if (anim != null) {
                    if (effectiveAnimate && !anim.isRunning) anim.start()
                    if (!effectiveAnimate && anim.isRunning) anim.stop()
                }
            }
        )
    } else {
        Box(modifier = modifier)
    }
}
