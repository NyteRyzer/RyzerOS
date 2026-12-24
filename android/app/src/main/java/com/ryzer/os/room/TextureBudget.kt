package com.ryzer.os.room

/**
 * Whether another picture may go to the graphics chip in this frame: [done] went already and took [spent] ms. Two always
 * may; more while that is a small part of the time a frame takes ([frameMs], the last one), so it never makes one late.
 */
fun mayUpload(done: Int, spent: Float, frameMs: Float) = done < 2 || spent < (frameMs / 4).coerceIn(3f, 50f)

/**
 * Remembers what was used last and [drop]s the oldest once everything together is over [limit] bytes. What the last
 * two frames used always stays, even over the limit: dropping it would only load it again for the next frame.
 */
class TextureBudget<K>(limit: Long, private val drop: (K) -> Unit) {
    private class Entry(val bytes: Long, var frame: Long)
    private val all = LinkedHashMap<K, Entry>(64, .75f, true)
    private var frame = 0L
    var used = 0L; private set
    var limit = limit
        set(v) { field = v; trim() }

    fun newFrame() { frame++; trim() }
    fun use(k: K) { all[k]?.frame = frame }

    fun add(k: K, bytes: Long) {
        used += bytes - (all.put(k, Entry(bytes, frame))?.bytes ?: 0L)
        trim()
    }

    /** Everything is gone already (the graphics chip was reset): forget it without dropping. */
    fun forget() { all.clear(); used = 0 }

    private fun trim() {
        while (used > limit && all.size > 1) {
            val (k, e) = all.entries.first()
            if (e.frame >= frame - 1) return
            all.remove(k); used -= e.bytes; drop(k)
        }
    }
}
