package com.ryzer.os

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import com.ryzer.os.room.*
import com.ryzer.os.room.Item
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min

/**
 * Makes the cases on the shelf from your games: which box, in which shape and colour, and the pictures on it.
 * Looking at covers is slow, so it happens in the background; until a game was looked at it stands in its
 * system's usual box.
 */
class ShelfArt(private val app: Ryzer) : Pictures {
    /** The longest side of a cover, in pixels. */
    @Volatile var most = 640; private set
    fun quality(t: Tier) { most = if (t == Tier.LOW) 384 else 640 }

    /** What is known about a game's cover ([path] empty: it has none). [turn] counts how often its picture changed. */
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
        val k = known[g.key]; val name = app.title(g); val marks = marks(g)
        made[g.key]?.let { if (it.known === k && it.title == name && it.game === g && it.item.marks == marks) return it.item }
        return make(g, k, name, marks).also { made[g.key] = Made(g, k, name, it) }
    }

    /** The same case as last time while nothing about the game changed: Home asks for all of them each time it is filled. */
    private class Made(val game: Game, val known: Known?, val title: String, val item: Item)
    private val made = HashMap<String, Made>()      // only used on the app's main thread

    /** Its stickers, see [Item.marks]. */
    private fun marks(g: Game): String {
        if (!app.cfg.shelfMarks) return ""
        val st = app.state; val done = st.status[g.key].let { it == "beaten" || it == "completed" }
        return (if (g.key in st.favorites) "f" else "") + (if (done) "b" else "") + if (app.cfg.newBadges && st.isNew(g.key)) "n" else ""
    }

    private fun make(g: Game, k: Known?, title: String, marks: String): Item {
        val c = k?.cover?.takeIf { it.usable }
        val plain = Cases.of(g.system.id); val spec = if (c != null) Cases.fitted(plain, c.w, c.h) else plain
        // A new id makes the picture load again: only when it really looks different
        val id = g.key + "|${k?.turn ?: 0}" + if (spec === plain) "" else "|${spec.w.toInt()}x${spec.h.toInt()}"
        val spineId = "$id|${c?.color ?: 0}|$title"
        Source(g, spec, title, c?.color).let { sources[id] = it; sources[spineId] = it }
        return Item(spec, title, id, c?.color, spineId, marks = marks)
    }

    /** A tool, standing on the desk as a thing. [news]: it has something new to show. */
    fun tool(kind: String, label: String, news: Boolean = false): Item {
        val id = "tool:$kind:$label"
        if (kind != "profile") return Item(Desk.SPEC, label, id, CARD, desk = if (news) "$kind:new" else kind)
        // Drawn here and now: the avatar belongs to this thread
        val now = id + ":" + listOf(app.cfg.avatar, app.cfg.userName, app.baseTheme.c("accent"), profilePicture(app)?.generationId).hashCode()
        if (portrait != now) {
            val b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888); val c = Canvas(b)
            c.drawColor(CARD); drawAvatar(c, app, app.baseTheme, 128f, 128f, 100f)
            boxes[now] = b; portrait?.let { boxes.remove(it) }; portrait = now
        }
        return Item(Desk.SPEC, label, now, CARD, desk = kind)
    }
    private var portrait: String? = null

    /** The name of a tool on its card. */
    private fun card(name: String): Bitmap {
        val b = Bitmap.createBitmap(512, 126, Bitmap.Config.RGB_565); val c = Canvas(b); c.drawColor(0xFFF1E8D4.toInt())
        val line = Paint().apply { color = 0xFF9C8B6C.toInt(); style = Paint.Style.STROKE; strokeWidth = 5f }; c.drawRect(8f, 8f, 504f, 118f, line)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; textSize = 88f; textAlign = Paint.Align.CENTER; typeface = android.graphics.Typeface.create("sans-serif-black", 0) }
        p.measureText(name).let { if (it > 470) p.textSize *= 470 / it }
        c.drawText(name, 256f, 63f + p.textSize * .355f, p)
        return b
    }

    /** A sticker, edge to edge: it is cut out round. */
    private fun mark(kind: String): Bitmap {
        val b = Bitmap.createBitmap(128, 128, Bitmap.Config.RGB_565); val c = Canvas(b); c.drawColor(0xFFFBF6EA.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = when (kind) { "f" -> 0xFFE3A417; "b" -> 0xFF2E8B57; else -> 0xFFD93A2F }.toInt() }
        c.drawCircle(64f, 64f, 55f, p); p.color = -1
        if (kind == "b") { p.style = Paint.Style.STROKE; p.strokeWidth = 15f; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
            c.drawPath(android.graphics.Path().apply { moveTo(38f, 66f); lineTo(57f, 85f); lineTo(91f, 46f) }, p); return b }
        val points = if (kind == "f") 5 else 4; val inner = if (kind == "f") 18f else 12f; val path = android.graphics.Path()
        for (i in 0 until points * 2) { val a = Math.PI * i / points - Math.PI / 2; val r = if (i % 2 == 0) 42f else inner
            val x = 64 + r * kotlin.math.cos(a).toFloat(); val y = 64 + r * kotlin.math.sin(a).toFloat(); if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }
        path.close(); c.drawPath(path, p); return b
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

    /** Looks at the covers of [rows], the one at [from] first. [changed] is told when some turn out to look different. */
    fun prepare(rows: List<List<Game>>, from: Int, changed: () -> Unit) {
        val mine = ++round
        worker.execute {
            var fresh = 0; var different = false; var told = SystemClock.uptimeMillis()
            for (i in rows.indices.sortedBy { kotlin.math.abs(it - from) }) {
                for (g in rows[i]) {
                    // Told even when a newer look takes over: that one won't find these different any more
                    if (round != mine) { if (different) ui.post(changed); return@execute }
                    if (look(g)) { different = true; fresh++ }
                    if (different && SystemClock.uptimeMillis() - told > 1000) { different = false; told = SystemClock.uptimeMillis(); ui.post(changed) }
                }
                if (different) { different = false; told = SystemClock.uptimeMillis(); ui.post(changed) }
                if (fresh > 200) { fresh = 0; save() }
            }
            if (fresh > 0) save()
        }
    }

    /** Returns whether the game looks different from what was known. */
    private fun look(g: Game): Boolean {
        val f = g.image(); val old = known[g.key]
        if (f == null) {
            if (old?.path == "") return false
            known[g.key] = Known("", 0, Cover(0, 0, 0), if (old == null) 0 else old.turn + 1)
            return old != null
        }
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

    // ----- the back of a box -----

    /** [own]: your picture of it. Otherwise it is printed from what is known. */
    private class Back(val source: Source, val own: File?, val pics: List<File>, val about: String)
    private val backs = ConcurrentHashMap<String, Back>()
    private val backIds = HashMap<String, String>()     // by game; only used on the app's main thread

    /** Pictures of the game that are already here: the downloaded one, then yours. */
    fun pictures(g: Game): List<File> = listOfNotNull(Scraper.extraFile(app, g, "snap").takeIf { it.isFile }) + ShotAlbum.forGame(g.key)

    /** Names the picture of the back of a game's box. */
    fun backId(g: Game): String = backIds[g.key]?.takeIf { backs[it]?.source === sources[item(g).id] } ?: refreshBack(g)

    /** The same after looking again at what there is to print. */
    fun refreshBack(g: Game): String {
        val it = item(g); val s = sources.getValue(it.id)
        val media = File(android.os.Environment.getExternalStorageDirectory(), "ES-DE/downloaded_media/${g.file.parentFile?.name}")
        val own = backFiles(g.image(), g.file, media).firstOrNull(); val pics = pictures(g).take(2); val about = Library.meta[g.key]?.desc.orEmpty()
        val id = "${it.spineId}|" + listOf(own?.path, own?.lastModified(), pics.map { p -> p.path to p.lastModified() }, about).hashCode()
        backs[id] = Back(s, own, pics, about)
        backIds.put(g.key, id)?.let { old -> if (old != id) backs.remove(old) }
        return id
    }

    private fun picture(f: File, longest: Int): Bitmap? {
        val o = size(f); if (o.outWidth <= 0) return null
        var n = 1; while (max(o.outWidth, o.outHeight) / (n * 2) >= longest) n *= 2
        return decode(f, o, n)
    }

    private fun back(b: Back): Bitmap {
        b.own?.let { picture(it, most) }?.let { return it }
        val s = b.source.spec; val k = most / max(s.w, s.h); val base = b.source.color ?: PALETTES[posterStyle(b.source.title).palette][0]
        val pics = b.pics.mapNotNull { picture(it, most / 2) }
        return BackArt.draw(b.source.title, b.about, pics, b.source.game.system.short, base, b.source.color != null, b.source.game.system.color, (s.w * k).toInt(), (s.h * k).toInt())
    }

    // ----- pictures, on the engine's loading thread -----

    override fun make(key: String): Bitmap? {
        if (':' !in key) return stored(key) { Decor.picture(key, 512) ?: Surfaces.plaster(512) }
        val id = key.substringAfter(':')
        if (key.startsWith("card:")) return card(id)
        if (key.startsWith("mark:")) return mark(id)
        if (key.startsWith("back:")) return backs[id]?.let { back(it) }
        boxes[id]?.let { return if (key.startsWith("front:")) it.copy(Bitmap.Config.RGB_565, false) else label(id.substringAfterLast(':')) }
        val s = sources[id] ?: return null
        return if (key.startsWith("front:")) front(s) else spine(s)
    }

    /** Working these out takes a slow device a while, so they are kept. */
    private fun stored(name: String, px: () -> IntArray): Bitmap {
        val f = File(app.ctx.cacheDir, "room-$name-1.png")
        if (f.isFile) runCatching { BitmapFactory.decodeFile(f.path) }.getOrNull()?.let { if (it.width == 512 && it.height == 512) return it else it.recycle() }
        val b = Bitmap.createBitmap(px(), 512, 512, Bitmap.Config.ARGB_8888)
        runCatching { val t = File(f.path + ".tmp"); t.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }; t.renameTo(f) }
        return b
    }
    private fun label(name: String) = Posters.spine(name, 64, 384, CARD, CARD, INK)

    private fun front(s: Source): Bitmap {
        val longest = max(s.spec.w, s.spec.h)
        return s.game.image()?.let { cover(it, s.spec) } ?: min(512, most).let { p -> Posters.front(s.title, (p * s.spec.w / longest).toInt(), (p * s.spec.h / longest).toInt()) }
    }

    /** The cover cut or framed to fit the case, at most [most] pixels long. */
    private fun cover(f: File, spec: CaseSpec): Bitmap? {
        val o = size(f); val w = o.outWidth; val h = o.outHeight
        if (w < 16 || h < 16 || w > h * 4 || h > w * 4) return null
        var sample = 1; while (max(w, h) / (sample * 2) >= most) sample *= 2
        val b = decode(f, o, sample) ?: return null
        val crop = Cases.crop(spec, w, h)
        val cw = (crop.u1 - crop.u0) * b.width; val ch = (crop.v1 - crop.v0) * b.height
        val k = (most / max(cw, ch)).coerceAtMost(1f)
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
                picture(own, 512)?.let { return it }
            }
        }
        val h = 512; val w = (h * s.spec.d / s.spec.h * 1.1f).toInt().coerceIn(40, 128)
        val base = s.color ?: return Posters.spine(s.title, w, h)
        return Posters.spine(s.title, w, h, base, s.game.system.color, ShelfInk.onAccent(base))
    }

    private companion object {
        const val CARD = 0xFFC9B08A.toInt()
        const val INK = 0xFF2B2119.toInt()
    }
}
