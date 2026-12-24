package com.ryzer.os

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.ryzer.os.room.*
import com.ryzer.os.room.Item
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.max

/**
 * Makes the cases on the shelf from your games: which box, in which shape and colour, and the pictures on it.
 * Looking at covers is slow, so it happens in the background; until a game was looked at it stands in its
 * system's usual box.
 */
class ShelfArt(private val app: Ryzer) : Pictures {
    /** What is known about a game's cover. [turn] counts how often its picture changed. */
    private class Known(val path: String, val modified: Long, val cover: Cover, val turn: Int)
    private class Source(val game: Game, val spec: CaseSpec, val title: String, val color: Int?)

    private val file = File(app.ctx.cacheDir, "covers.idx")
    private val index by lazy { runCatching { CoverIndex.read(file.readText()) }.getOrDefault(CoverIndex()) }
    private val known = ConcurrentHashMap<String, Known>()
    private val sources = ConcurrentHashMap<String, Source>()
    private val boxes = ConcurrentHashMap<String, Bitmap>()
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "room-covers").apply { priority = Thread.MIN_PRIORITY } }
    private val ui = android.os.Handler(android.os.Looper.getMainLooper())
    @Volatile private var round = 0

    /** The case a game stands in. Doesn't touch the storage, so it is quick for thousands. */
    fun item(g: Game): Item {
        val k = known[g.key]; val c = k?.cover?.takeIf { it.usable }
        val plain = Cases.of(g.system.id); val spec = if (c != null) Cases.fitted(plain, c.w, c.h) else plain
        val title = app.title(g)
        // A new id makes the picture load again: only when it really looks different
        val id = g.key + "|${k?.turn ?: 0}" + if (spec === plain) "" else "|${spec.w.toInt()}x${spec.h.toInt()}"
        val spineId = "$id|${c?.color ?: 0}|$title"
        Source(g, spec, title, c?.color).let { sources[id] = it; sources[spineId] = it }
        return Item(spec, title, id, c?.color, spineId)
    }

    /** A plain labelled box for something that isn't a game. Drawn here and now: [drawIcon] belongs to this thread. */
    fun tool(kind: String, label: String): Item {
        val id = "tool:$kind:$label"
        boxes.getOrPut(id) {
            val s = 384; val b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); val c = Canvas(b)
            c.drawColor(CARD)
            drawIcon(c, if (kind in GLYPHS) GLYPHS.getValue(kind) else kind, s / 2f, s * .42f, s * .19f, INK)
            G.text(c, label, s / 2f, s * .74f, 62f, INK, align = 'c', maxW = s * .86f, isBold = true)
            b
        }
        return Item(TOOL_BOX, label, id, CARD)
    }

    private val screens = HashMap<Boolean, String>()

    /** The Android tablet or phone, with its first page of apps on the screen. [turn] changes when that looks different. */
    fun device(games: Boolean, turn: Int, label: String): Item {
        val spec = if (games) Cases.TABLET else Cases.PHONE; val id = "device:$games:$turn"
        if (screens[games] != id) {
            val k = 720f / max(spec.w, spec.h); val w = ((spec.w - 2 * Cases.BEZEL) * k).toInt(); val h = ((spec.h - 2 * Cases.BEZEL) * k).toInt()
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val apps = AndroidApps.list(app, games)
            b.eraseColor(0xFF17181B.toInt()); AndroidApps.drawScreen(Canvas(b), app, RectF(0f, 0f, w.toFloat(), h.toFloat()), games, apps, deviceGrid(games, apps.size), false, 0)
            boxes[id] = b; screens.put(games, id)?.let { boxes.remove(it) }
        }
        return Item(spec, label, id, spec.plastic)
    }
    fun deviceGrid(games: Boolean, count: Int) = if (games) AppGrid(count, 5, 3) else AppGrid(count, 3, 5)

    /** Looks at the covers of [rows], the one at [from] first. [changed] is told each time a row turns out to look different. */
    fun prepare(rows: List<List<Game>>, from: Int, changed: () -> Unit) {
        val mine = ++round
        worker.execute {
            var fresh = 0
            for (i in rows.indices.sortedBy { kotlin.math.abs(it - from) }) {
                var different = false
                for (g in rows[i]) {
                    if (round != mine) return@execute
                    if (look(g)) { different = true; fresh++ }
                }
                if (different && round == mine) ui.post { if (round == mine) changed() }
                if (fresh > 200) { fresh = 0; save() }
            }
            if (fresh > 0) save()
        }
    }

    /** Returns whether the game looks different from what was known. */
    private fun look(g: Game): Boolean {
        val f = g.image(); val old = known[g.key]
        if (f == null) return if (old != null) { known.remove(g.key); true } else false
        val at = f.lastModified()
        if (old != null && old.path == f.path && old.modified == at) return false
        val c = index.get(f.path, at) ?: inspect(f).also { index.put(f.path, at, it) }
        known[g.key] = Known(f.path, at, c, if (old == null) 0 else old.turn + 1)
        return true
    }

    private fun size(f: File) = BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeFile(f.path, it) }
    private fun decode(f: File, o: BitmapFactory.Options, sample: Int): Bitmap? =
        runCatching { BitmapFactory.decodeFile(f.path, o.apply { inJustDecodeBounds = false; inSampleSize = sample }) }.getOrNull()

    private fun inspect(f: File): Cover {
        val o = size(f); val w = o.outWidth; val h = o.outHeight
        if (w < 16 || h < 16 || w > h * 4 || h > w * 4) return Cover(0, 0, 0)
        var s = 1; while (max(w, h) / (s * 2) >= 48) s *= 2
        val b = decode(f, o, s) ?: return Cover(0, 0, 0)
        val color = (Palette.from(b).firstOrNull() ?: Palette.swatches(b).firstOrNull()?.color ?: 0xFF6B5D50.toInt())
        b.recycle()
        return Cover(w, h, color)
    }

    fun save() { runCatching { val t = File(file.path + ".tmp"); t.writeText(index.write()); t.renameTo(file) } }
    fun quit() { round++; worker.shutdown() }

    // ----- pictures, on the engine's loading thread -----

    override fun make(key: String): Bitmap? {
        when (key) {
            "oak" -> return plain(Surfaces.wood(512, false))
            "walnut" -> return plain(Surfaces.wood(512, true))
            "plaster" -> return plain(Surfaces.plaster(512))
        }
        val id = key.substringAfter(':')
        boxes[id]?.let { return if (key.startsWith("front:")) it.copy(Bitmap.Config.RGB_565, false) else label(id.substringAfterLast(':')) }
        val s = sources[id] ?: return null
        return if (key.startsWith("front:")) front(s) else spine(s)
    }

    private fun plain(px: IntArray) = Bitmap.createBitmap(px, 512, 512, Bitmap.Config.ARGB_8888)
    private fun label(name: String) = Posters.spine(name, 64, 384, CARD, CARD, INK)

    private fun front(s: Source): Bitmap {
        val longest = max(s.spec.w, s.spec.h)
        return s.game.image()?.let { cover(it, s.spec) } ?: Posters.front(s.title, (512 * s.spec.w / longest).toInt(), (512 * s.spec.h / longest).toInt())
    }

    /** The cover cut or framed to fit the case, at most [MOST] pixels long. */
    private fun cover(f: File, spec: CaseSpec): Bitmap? {
        val o = size(f); val w = o.outWidth; val h = o.outHeight
        if (w < 16 || h < 16 || w > h * 4 || h > w * 4) return null
        var sample = 1; while (max(w, h) / (sample * 2) >= MOST) sample *= 2
        val b = decode(f, o, sample) ?: return null
        val crop = Cases.crop(spec, w, h)
        val cw = (crop.u1 - crop.u0) * b.width; val ch = (crop.v1 - crop.v0) * b.height
        val k = (MOST / max(cw, ch)).coerceAtMost(1f)
        val out = Bitmap.createBitmap((cw * k).toInt().coerceAtLeast(1), (ch * k).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(if (crop.border) Palette.swatches(b).firstOrNull()?.color ?: CARD else CARD)   // also behind see-through covers
        val x = -crop.u0 * b.width * k; val y = -crop.v0 * b.height * k
        c.drawBitmap(b, Rect(0, 0, b.width, b.height), RectF(x, y, x + b.width * k, y + b.height * k), Paint(Paint.FILTER_BITMAP_FLAG))
        b.recycle()
        return out
    }

    /** Your own `<name>-spine` picture next to the cover, else one made from the cover's colour and the title. */
    private fun spine(s: Source): Bitmap {
        s.game.image()?.let { f ->
            for (e in listOf("png", "jpg", "webp")) File(f.parentFile, "${f.nameWithoutExtension}-spine.$e").takeIf { it.isFile }?.let { own ->
                val o = size(own); var n = 1; while (max(o.outWidth, o.outHeight) / (n * 2) >= 512) n *= 2
                if (o.outWidth > 0) decode(own, o, n)?.let { return it }
            }
        }
        val h = 512; val w = (h * s.spec.d / s.spec.h * 1.1f).toInt().coerceIn(40, 128)
        val base = s.color ?: return Posters.spine(s.title, w, h)
        return Posters.spine(s.title, w, h, base, s.game.system.color, ShelfInk.onAccent(base))
    }

    private companion object {
        const val MOST = 768
        const val CARD = 0xFFC9B08A.toInt()
        const val INK = 0xFF2B2119.toInt()
        val TOOL_BOX = CaseSpec(CaseKind.CARDBOARD, 125f, 125f, 25f, CARD, Media.CARTRIDGE)
        val GLYPHS = mapOf("notifications" to "bell", "wrapped" to "star", "profile" to "person")
    }
}
