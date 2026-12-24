package com.ryzer.os.room

/** What a cover looks like. [w] 0: the file can't be used. */
class Cover(val w: Int, val h: Int, val color: Int) { val usable get() = w > 0 }

/** Remembers every cover's shape and main colour, so a big library is only looked through once. */
class CoverIndex {
    private class Entry(val modified: Long, val cover: Cover)
    private val all = object : LinkedHashMap<String, Entry>(256, .75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Entry>) = size > MOST
    }
    val size @Synchronized get() = all.size

    @Synchronized fun get(path: String, modified: Long): Cover? = all[path]?.takeIf { it.modified == modified }?.cover
    @Synchronized fun put(path: String, modified: Long, c: Cover) { all[path] = Entry(modified, c) }

    /** One line a cover: path, time, width, height, colour. */
    @Synchronized fun write(): String = buildString {
        for ((p, e) in all) append(p.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n")).append('\t').append(e.modified).append('\t')
            .append(e.cover.w).append('\t').append(e.cover.h).append('\t').append(e.cover.color).append('\n')
    }

    companion object {
        private const val MOST = 20000
        private val ESCAPED = Regex("\\\\(.)")

        fun read(text: String) = CoverIndex().apply {
            for (line in text.split('\n')) {
                val f = line.split('\t')
                if (f.size != 5 || f[0].isEmpty()) continue
                val path = ESCAPED.replace(f[0]) { m -> when (m.groupValues[1]) { "t" -> "\t"; "n" -> "\n"; else -> "\\" } }
                put(path, f[1].toLongOrNull() ?: continue, Cover(f[2].toIntOrNull() ?: continue, f[3].toIntOrNull() ?: continue, f[4].toIntOrNull() ?: continue))
            }
        }
    }
}
