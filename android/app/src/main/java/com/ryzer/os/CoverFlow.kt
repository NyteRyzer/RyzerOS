package com.ryzer.os

import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.RectF
import kotlin.math.abs

/**
 * Cover Flow (3.3): items on a 3D shelf, the selected one flat in the middle and the rest turned towards it,
 * with a soft reflection underneath. Used by the Cover Flow Home layout and the Cover Flow game list view.
 */
object CoverFlow {
    private val camera = Camera()
    private val matrix = Matrix()

    /**
     * Draws [count] items centred on [cx] with the eased [scroll]. Each cover is [size] (w, h) at full scale with its
     * bottom on [baseY]. [item] draws one item into the rect it's given; [tap] gets the index of a tapped cover.
     */
    fun row(c: Canvas, app: Ryzer, cx: Float, baseY: Float, w: Float, cw: Float, ch: Float, count: Int, scroll: Float, sel: Int,
            reflect: Boolean, item: (Canvas, Int, RectF, Boolean) -> Unit, tap: (Int) -> Unit) {
        if (count == 0) return
        val first = (scroll - 6).toInt().coerceAtLeast(0)
        val last = (scroll + 6).toInt().coerceAtMost(count - 1)
        val order = (first..last).sortedBy { CoverFlowMath.slot(it - scroll, w).z }
        for (i in order) {
            val s = CoverFlowMath.slot(i - scroll, w)
            val x = cx + s.dx
            val bw = cw * s.scale; val bh = ch * s.scale
            if (x + bw < 0 || x - bw > w) continue
            val r = RectF(x - bw / 2, baseY - bh, x + bw / 2, baseY)
            draw3d(c, r, s.angle) { item(c, i, r, i == sel) }
            if (reflect && abs(i - scroll) < 3) {
                val refl = RectF(r.left, r.bottom + 4, r.right, r.bottom + 4 + bh)
                val layer = c.saveLayerAlpha(refl.left - bw, refl.top, refl.right + bw, refl.top + bh * 0.25f, 64)
                c.save(); c.scale(1f, -1f, 0f, r.bottom + 2)
                draw3d(c, r, s.angle) { item(c, i, r, false) }
                c.restore()
                c.restoreToCount(layer)
            }
            app.hit(r) { tap(i) }
        }
    }

    private inline fun draw3d(c: Canvas, r: RectF, angle: Float, body: () -> Unit) {
        if (abs(angle) < 0.5f) { body(); return }
        camera.save(); camera.rotateY(angle); camera.getMatrix(matrix); camera.restore()
        matrix.preTranslate(-r.centerX(), -r.centerY()); matrix.postTranslate(r.centerX(), r.centerY())
        c.save(); c.concat(matrix); body(); c.restore()
    }
}
