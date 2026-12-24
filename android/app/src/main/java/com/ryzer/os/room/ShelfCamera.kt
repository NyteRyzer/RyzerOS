package com.ryzer.os.room

import kotlin.math.abs
import kotlin.math.exp

/** Glides to where it is told to look. The same speed at any frame rate. */
class ShelfCamera {
    var x = 0f; private set
    var y = 0f; private set
    var distance = DISTANCE; private set
    /** How far above what it looks at the camera hangs. */
    var lift = LIFT; private set
    private var toLift = LIFT
    private var toX = 0f
    private var toY = 0f
    private var toDistance = DISTANCE

    fun aim(x: Float, y: Float, distance: Float = toDistance, lift: Float = LIFT) { toX = x; toY = y; toDistance = distance; toLift = lift }
    fun jump(x: Float, y: Float, distance: Float = toDistance) { aim(x, y, distance); settle() }
    /** Goes straight to where it is aimed. */
    fun settle() { x = toX; y = toY; distance = toDistance; lift = toLift }

    /** Keeps the way that [old] still had to go. */
    fun goOnFrom(old: ShelfCamera) { x = toX + old.x - old.toX; y = toY + old.y - old.toY; distance = toDistance + old.distance - old.toDistance; lift = toLift + old.lift - old.toLift }

    /** Returns whether it is still moving. */
    fun step(dt: Float): Boolean {
        val k = 1 - exp(-10f * dt)
        x += (toX - x) * k; y += (toY - y) * k; distance += (toDistance - distance) * k; lift += (toLift - lift) * k
        if (abs(toX - x) < .001f && abs(toY - y) < .001f && abs(toDistance - distance) < .001f && abs(toLift - lift) < .001f) { settle(); return false }
        return true
    }

    companion object { const val DISTANCE = 10.3f; const val LIFT = .87f }
}
