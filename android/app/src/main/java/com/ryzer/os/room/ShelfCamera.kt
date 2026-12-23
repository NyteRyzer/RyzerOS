package com.ryzer.os.room

import kotlin.math.abs
import kotlin.math.exp

/** Glides to where it is told to look. The same speed at any frame rate. */
class ShelfCamera {
    var x = 0f; private set
    var y = 0f; private set
    private var toX = 0f
    private var toY = 0f

    fun aim(x: Float, y: Float) { toX = x; toY = y }
    fun jump(x: Float, y: Float) { aim(x, y); this.x = x; this.y = y }

    /** Returns whether it is still moving. */
    fun step(dt: Float): Boolean {
        val k = 1 - exp(-10f * dt)
        x += (toX - x) * k; y += (toY - y) * k
        if (abs(toX - x) < .001f && abs(toY - y) < .001f) { x = toX; y = toY; return false }
        return true
    }

    fun view(): Mat4 = Mat4.lookAt(floatArrayOf(x, y + LIFT, DISTANCE), floatArrayOf(x, y, 0f))

    companion object { const val DISTANCE = 10.3f; const val LIFT = .87f }
}
