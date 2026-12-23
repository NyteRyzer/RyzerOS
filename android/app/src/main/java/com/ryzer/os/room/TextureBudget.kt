package com.ryzer.os.room

/** Remembers what was used last and [drop]s the oldest once everything together is over [limit] bytes. */
class TextureBudget<K>(limit: Long, private val drop: (K) -> Unit) {
    private val sizes = LinkedHashMap<K, Long>(64, .75f, true)
    var used = 0L; private set
    var limit = limit
        set(v) { field = v; trim() }

    fun use(k: K) { sizes[k] }

    fun add(k: K, bytes: Long) {
        used += bytes - (sizes.put(k, bytes) ?: 0L)
        trim()
    }

    /** Everything is gone already (the graphics chip was reset): forget it without dropping. */
    fun forget() { sizes.clear(); used = 0 }

    private fun trim() {
        while (used > limit && sizes.size > 1) {
            val (k, b) = sizes.entries.first()
            sizes.remove(k); used -= b; drop(k)
        }
    }
}
