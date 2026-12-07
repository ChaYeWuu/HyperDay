package com.chayewuu.hypermatter.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.view.Window
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Rect
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.ceil
import kotlin.math.floor

internal fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.takeUnless { it === this }?.findActivity()
    else -> null
}

internal suspend fun View.awaitCommittedFrame() {
    // Let Compose apply chrome visibility before requesting a committed frame.
    withFrameNanos { }
    withFrameNanos { }
    if (Build.VERSION.SDK_INT >= 29 && isHardwareAccelerated) {
        suspendCancellableCoroutine<Unit> { continuation ->
            val observer = viewTreeObserver
            val callback = Runnable {
                if (continuation.isActive) continuation.resume(Unit)
            }
            observer.registerFrameCommitCallback(callback)
            continuation.invokeOnCancellation {
                if (observer.isAlive) observer.unregisterFrameCommitCallback(callback)
            }
            invalidate()
        }
    } else {
        // Frame-commit callbacks are API 29+. Readback runs after the next
        // traversal on API 26-28, without changing the backdrop render tree.
        suspendCancellableCoroutine<Unit> { continuation ->
            val callback = Runnable {
                if (continuation.isActive) continuation.resume(Unit)
            }
            postOnAnimation { post(callback) }
            continuation.invokeOnCancellation { removeCallbacks(callback) }
            invalidate()
        }
    }
}

internal suspend fun copyWindowBitmap(window: Window, bounds: Rect): Bitmap {
    val decor = window.decorView
    val insets = ViewCompat.getRootWindowInsets(decor)
        ?.getInsets(WindowInsetsCompat.Type.systemBars())
    // The app background is edge-to-edge, but system-owned icons must not be
    // exported. Preserve the same crop within the remaining viewport.
    val rect = android.graphics.Rect(
        maxOf(floor(bounds.left).toInt(), insets?.left ?: 0),
        maxOf(floor(bounds.top).toInt(), insets?.top ?: 0),
        minOf(ceil(bounds.right).toInt(), decor.width - (insets?.right ?: 0)),
        minOf(ceil(bounds.bottom).toInt(), decor.height - (insets?.bottom ?: 0)),
    )
    check(rect.width() > 0 && rect.height() > 0) { "当前窗口尺寸不可用" }
    if (Build.VERSION.SDK_INT < 26) {
        // API 24-25 cannot use Window PixelCopy, but also do not support the
        // RenderEffect glass paths. View.draw is sufficient for that fallback.
        val bitmap = Bitmap.createBitmap(rect.width(), rect.height(), Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        canvas.translate(-rect.left.toFloat(), -rect.top.toFloat())
        decor.draw(canvas)
        return bitmap
    }
    return suspendCancellableCoroutine { continuation ->
        val bitmap = Bitmap.createBitmap(rect.width(), rect.height(), Bitmap.Config.ARGB_8888)
        try {
            PixelCopy.request(window, rect, bitmap, { result ->
                // The destination must stay alive until PixelCopy finishes,
                // including when the page coroutine has already been cancelled.
                if (!continuation.isActive) {
                    bitmap.recycle()
                } else if (result == PixelCopy.SUCCESS) {
                    continuation.resume(bitmap) { _, value, _ -> value.recycle() }
                } else {
                    bitmap.recycle()
                    continuation.resumeWithException(IllegalStateException("窗口截图失败（$result）"))
                }
            }, Handler(Looper.getMainLooper()))
        } catch (error: Exception) {
            bitmap.recycle()
            if (continuation.isActive) continuation.resumeWithException(error)
        }
    }
}
