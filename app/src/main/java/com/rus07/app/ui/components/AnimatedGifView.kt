package com.rus07.app.ui.components

import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Renders a bundled animated GIF (or animated WebP) from `assets/` using Android 13+'s
 * built-in [ImageDecoder] and [AnimatedImageDrawable] with zero external dependencies.
 *
 * Pass [animate] = false in dense scrolling lists to keep a calm static frame, and true
 * on active/playing cards, lesson headers, and flashcards.
 */
@Composable
fun AnimatedGifView(
    assetPath: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    animate: Boolean = true
) {
    val context = LocalContext.current
    val drawable: Drawable? = remember(assetPath) {
        runCatching {
            val source = ImageDecoder.createSource(context.assets, assetPath)
            ImageDecoder.decodeDrawable(source)
        }.getOrNull()
    }

    DisposableEffect(drawable, animate) {
        val anim = drawable as? AnimatedImageDrawable
        if (anim != null) {
            if (animate) anim.start() else anim.stop()
        }
        onDispose {
            anim?.stop()
        }
    }

    if (drawable != null) {
        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    this.contentDescription = contentDescription
                    setImageDrawable(drawable)
                }
            },
            update = { view ->
                view.contentDescription = contentDescription
                if (view.drawable !== drawable) {
                    view.setImageDrawable(drawable)
                }
                val anim = drawable as? AnimatedImageDrawable
                if (anim != null) {
                    if (animate && !anim.isRunning) anim.start()
                    if (!animate && anim.isRunning) anim.stop()
                }
            }
        )
    }
}
