package com.ryzer.os.room

/** Whether an Android app belongs with the games. [moved]: where you put it yourself, "game" or "app". */
fun isGame(markedByAndroid: Boolean, emulator: Boolean, moved: String?): Boolean = when (moved) { "game" -> true; "app" -> false; else -> markedByAndroid && !emulator }

/** Pages of icons on the phone or the tablet, and which one is chosen. */
class AppGrid(private var count: Int, val cols: Int, val rows: Int) {
    var index = 0; private set
    val size = cols * rows
    val page get() = index / size
    val pages get() = ((count + size - 1) / size).coerceAtLeast(1)

    /** Apps came or went. */
    fun update(count: Int) { this.count = count; index = index.coerceIn(0, (count - 1).coerceAtLeast(0)) }
    private var keys = emptyList<String>()
    /** The same, staying on the app that was chosen if it is still there. */
    fun update(keys: List<String>) {
        val was = this.keys.getOrNull(index); this.keys = keys
        update(keys.size); keys.indexOf(was).let { if (it >= 0) index = it }
    }
    fun select(i: Int) { if (i in 0 until count) index = i }

    /** Returns whether another icon is chosen now. */
    fun move(action: String): Boolean {
        val col = index % cols; val row = index % size / cols
        val to = when (action) {
            "left" -> if (col > 0) index - 1 else if (page > 0) (page - 1) * size + row * cols + cols - 1 else index
            "right" -> if (col < cols - 1) index + 1 else if (page < pages - 1) (page + 1) * size + row * cols else index
            "up" -> if (row > 0) index - cols else index
            "down" -> if (row < rows - 1) index + cols else index
            "l" -> if (page > 0) index - size else index
            "r" -> if (page < pages - 1) index + size else index
            else -> index
        }
        // A last page that isn't full: go to its last icon, but not when that is just another place in this row
        val there = if (to < count) to else if (to / size > page) count - 1 else index
        if (there == index) return false
        index = there
        return true
    }
}
