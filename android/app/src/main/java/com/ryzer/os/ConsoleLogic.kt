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

/** One game's play history for the Activity tab. */
object Activity {
    /** Minutes played per day for [key] over the last [days] days, oldest first; a session counts on the day it started. */
    fun daily(sessions: List<Triple<String, Long, Long>>, key: String, now: Long, days: Int): IntArray {
        val tz = java.util.TimeZone.getDefault()
        fun dayOf(ms: Long) = (ms + tz.getOffset(ms)).floorDiv(86_400_000L)   // Kotlin's, not java.lang.Math (Android 7+ only)
        val today = dayOf(now)
        val out = IntArray(days)
        for ((k, start, secs) in sessions) {
            if (k != key) continue
            val i = (days - 1) - (today - dayOf(start)).toInt()
            if (i in 0 until days) out[i] += (secs / 60).toInt()
        }
        return out
    }
}

/** Which game a screenshot belongs to: the one you were playing when it was saved. */
object ShotMatch {
    private const val GRACE_MS = 60_000L   // emulators often save a moment after you leave the game

    fun gameFor(shotTime: Long, sessions: List<Triple<String, Long, Long>>): String? =
        sessions.filter { (_, start, secs) -> shotTime >= start && shotTime <= start + secs * 1000 + GRACE_MS }
            .maxByOrNull { it.second }?.first
}

/** The top screen's widget dashboard: when it shows, and which widgets have something to say. */
object TopScreenMode {
    const val IDLE_MS = 10_000L

    /** "widgets" always, "hero" never, "auto" after 10 s without a button press or touch. */
    fun showWidgets(mode: String, idleMs: Long): Boolean = when (mode) {
        "widgets" -> true
        "hero" -> false
        else -> idleMs >= IDLE_MS
    }

    /** [wanted] in order, minus widgets that would only be empty cards right now. */
    fun usefulWidgets(wanted: List<String>, hasGames: Boolean, hasPlayed: Boolean, weatherSet: Boolean,
                      hasPicture: Boolean, goalOn: Boolean): List<String> = wanted.filter {
        when (it) {
            "last" -> hasPlayed
            "random" -> hasGames
            "picture" -> hasPicture
            "today" -> hasPlayed || goalOn
            "weather" -> weatherSet
            else -> true   // clock, challenge
        }
    }
}

/** Where each cover sits in Cover Flow: [slot] of (item index − eased scroll) on a screen [w] wide. */
object CoverFlowMath {
    data class Slot(val dx: Float, val angle: Float, val scale: Float, val z: Int)

    fun slot(offset: Float, w: Float): Slot {
        val a = kotlin.math.abs(offset)
        val sign = if (offset < 0) -1f else 1f
        val near = a.coerceAtMost(1f)
        val dx = if (a <= 1f) sign * near * 0.22f * w else sign * (0.22f * w + (a - 1f) * 0.12f * w)
        return Slot(dx, -sign * 55f * near, 1f - 0.2f * near, 1000 - (a * 100).toInt())
    }
}

/** The games ticked in a list's select mode, in the order they were ticked. */
class BulkSelection {
    private val ticked = LinkedHashSet<String>()
    val keys: Set<String> get() = ticked

    fun toggle(key: String) { if (!ticked.remove(key)) ticked += key }
    /** Ticks every one of [keys]; if they were all ticked already, clears instead. */
    fun all(keys: List<String>) { if (keys.isNotEmpty() && ticked.containsAll(keys)) ticked.clear() else ticked += keys }
    fun clear() = ticked.clear()
    /** The ticked keys whose files may be deleted: never the paused game's. */
    fun deletable(paused: String?): List<String> = ticked.filter { it != paused }
}

/** Who sees the first-start setup wizard: anyone who hasn't finished it. Configs from before 3.3 load as done. */
object SetupRules {
    fun needsWizard(configExisted: Boolean, setupDone: Boolean): Boolean = !setupDone   // configExisted decides the loaded default (see Config)
}

/** How each quick toggle can work on this Android version: switch it directly, open the system panel, or ask first. */
object QuickToggleMode {
    fun wifi(sdk: Int): String = if (sdk <= 28) "direct" else "panel"
    fun bluetooth(sdk: Int, hasConnectPermission: Boolean): String = when {
        sdk >= 33 -> "settings"            // Android 13 no longer lets apps switch Bluetooth
        sdk >= 31 -> if (hasConnectPermission) "direct" else "ask"
        else -> "direct"
    }
    fun dnd(hasPolicyAccess: Boolean): String = if (hasPolicyAccess) "direct" else "ask"
}

/** Mix-and-match themes (3.3): each part can come from a different theme; a deleted source falls back to the current one. */
object ThemeMix {
    val PARTS = listOf("colors", "background", "wallpaper", "sounds", "icons")
    fun source(part: String, mix: Map<String, String>, current: String, available: Set<String>): String =
        mix[part]?.takeIf { it in available } ?: current
}

/** Up/down in menus with section headers (3.3): headers are skipped, and the list wraps round. */
object MenuNav {
    fun next(isHeader: List<Boolean>, from: Int, dir: Int): Int {
        val n = isHeader.size
        if (n == 0) return from
        var i = from
        repeat(n) {
            i = ((i + dir) % n + n) % n
            if (!isHeader[i]) return i
        }
        return from
    }
    fun first(isHeader: List<Boolean>): Int = isHeader.indexOfFirst { !it }.coerceAtLeast(0)
}
