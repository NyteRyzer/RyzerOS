package com.ryzer.os

// Rules behind the 3.3 "Console update" features, kept free of Android so they run in plain unit tests.

/** When Home shows the game you left open as a paused card. */
object Suspend {
    private const val KEEP_MS = 12 * 3600_000L

    /** A paused game is shown while it's still in your library and you left it less than 12 hours ago. */
    fun shows(suspendedKey: String?, suspendedAt: Long, now: Long, libraryHasKey: Boolean): Boolean =
        suspendedKey != null && libraryHasKey && now - suspendedAt in 0..KEEP_MS

    fun label(suspendedAt: Long, now: Long): String {
        val min = (now - suspendedAt) / 60_000
        return when {
            min < 1 -> "Paused · just now"
            min < 60 -> "Paused · $min min ago"
            else -> "Paused · ${min / 60} h ago"
        }
    }
}

/** The two-screen launch: one picture of the box art across the top and bottom screens. */
object SplitArt {
    /**
     * Source rectangles (left, top, right, bottom in the art's pixels) for the top and bottom screen. The art is
     * scaled to cover both screens stacked (the wider screen's width, both heights), cropped evenly, and each screen
     * takes the slice that sits over it, centred on its own width.
     */
    fun halves(artW: Int, artH: Int, topW: Float, topH: Float, botW: Float, botH: Float): Pair<FloatArray, FloatArray> {
        val w = maxOf(topW, botW); val h = topH + botH
        val scale = maxOf(w / artW, h / artH)
        val visH = h / scale
        val y0 = (artH - visH) / 2
        val ySplit = y0 + topH / scale
        fun slice(screenW: Float, t: Float, b: Float): FloatArray {
            val visW = screenW / scale
            val x0 = (artW - visW) / 2
            return floatArrayOf(x0, t, x0 + visW, b)
        }
        return slice(topW, y0, ySplit) to slice(botW, ySplit, y0 + visH)
    }
}
