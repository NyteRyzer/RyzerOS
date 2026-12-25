package com.ryzer.os.room

/** One shelf of Home. [keys] are games (their file) or "tool:<kind>"; [letters] is each one's first letter. */
class ShelfRow(val id: String, val tab: Int, val name: String, val keys: List<String>, val letters: List<Char>, val faceOut: Boolean)

const val RECENT_MAX = 14

/** Recently played: the paused game, then your queue, then what you played last. */
fun recentKeys(paused: String?, upNext: List<String>, recent: List<String>): List<String> =
    (listOfNotNull(paused) + upNext + recent).distinct().take(RECENT_MAX)

/** The next place on a page of [n] things, [cols] in a row. The last row may be short. */
fun gridMove(at: Int, n: Int, cols: Int, action: String): Int = when (action) {
    "right" -> (at + 1).coerceAtMost(n - 1)
    "left" -> (at - 1).coerceAtLeast(0)
    "down" -> if (at / cols == (n - 1) / cols) at else (at + cols).coerceAtMost(n - 1)
    "up" -> if (at < cols) at else at - cols
    else -> at
}

/** Which shelf and which game is chosen, and how the buttons move that. */
class ShelfNav(rows: List<ShelfRow>) {
    var rows = rows; private set
    var row = 0; private set
    /** The chosen place on every shelf, by the shelf's id: each one remembers its game. */
    private val places = HashMap<String, Int>()
    /** The shelf each tab was left on. */
    private val lastRow = HashMap<Int, String>()

    private var heldAction = ""
    private var heldAt = 0L
    private var steps = 0
    private var jumpedAt = 0L

    private val now get() = rows[row]
    /** The chosen place on another shelf. */
    fun placeOn(row: Int) = places[rows[row].id] ?: 0
    val index get() = (places[now.id] ?: 0).coerceIn(0, (now.keys.size - 1).coerceAtLeast(0))
    val tab get() = now.tab
    val key: String? get() = now.keys.getOrNull(index)

    init { remember() }
    private fun remember() { lastRow[tab] = now.id }

    fun select(row: Int, index: Int) {
        if (row !in rows.indices) return
        this.row = row; places[now.id] = index.coerceIn(0, (now.keys.size - 1).coerceAtLeast(0)); remember()
    }

    fun showTab(tab: Int): Boolean {
        val there = rows.indices.filter { rows[it].tab == tab }
        if (there.isEmpty()) return false
        row = there.firstOrNull { rows[it].id == lastRow[tab] } ?: there[0]; remember()
        return true
    }

    /** Returns whether anything changed. [time] tells a held button from separate presses. */
    fun move(action: String, time: Long): Boolean {
        steps = if (action == heldAction && time - heldAt <= HELD_GAP) steps + 1 else 1
        heldAction = action; heldAt = time
        return when (action) {
            "left", "right" -> sideways(if (action == "right") 1 else -1, time)
            "up", "down" -> { val to = row + if (action == "down") 1 else -1; if (to in rows.indices) { row = to; remember(); true } else false }
            "l", "r" -> {
                val tabs = rows.map { it.tab }.distinct().sorted()
                tabs.size > 1 && showTab(tabs[(tabs.indexOf(tab) + (if (action == "r") 1 else -1) + tabs.size) % tabs.size])
            }
            else -> false
        }
    }

    private fun sideways(d: Int, time: Long): Boolean {
        val n = now.keys.size; val i = index
        val to = if (steps > HELD_STEPS && !now.faceOut && n >= LONG) {
            if (time - jumpedAt < JUMP_EVERY) return false
            jumpedAt = time
            letterJump(i, d)
        } else i + d
        if (to !in 0 until n || to == i) return false
        places[now.id] = to
        return true
    }

    private fun letterJump(i: Int, d: Int): Int {
        val l = now.letters
        if (d > 0) return (i + 1 until l.size).firstOrNull { l[it] != l[i] } ?: (l.size - 1)
        fun start(k: Int): Int { var j = k; while (j > 0 && l[j - 1] == l[k]) j--; return j }
        val first = start(i)
        return if (first < i || i == 0) first else start(i - 1)
    }

    /** The library changed: stay on the same game if it is still there, else as near as possible. */
    fun update(rows: List<ShelfRow>) {
        val old = this.rows; val was = old[row]; val chosen = old.associate { r -> r.id to r.keys.getOrNull(places[r.id] ?: 0) }
        this.rows = rows
        for (r in rows) chosen[r.id]?.let { k -> r.keys.indexOf(k).takeIf { it >= 0 }?.let { places[r.id] = it } }
        row = rows.indexOfFirst { it.id == was.id }.takeIf { it >= 0 } ?: rows.indexOfFirst { it.tab == was.tab }.coerceAtLeast(0)
        for (r in rows) places[r.id] = (places[r.id] ?: 0).coerceIn(0, (r.keys.size - 1).coerceAtLeast(0))
        remember()
    }

    private companion object {
        const val HELD_GAP = 110L; const val HELD_STEPS = 10; const val LONG = 40; const val JUMP_EVERY = 300L
    }
}

/** An analog trigger as a button: true once when it is pulled past half, and again only after it was let go. */
class Trigger {
    private var down = false
    fun pulled(v: Float): Boolean {
        if (down) { if (v < .25f) down = false; return false }
        down = v > .5f; return down
    }
}
