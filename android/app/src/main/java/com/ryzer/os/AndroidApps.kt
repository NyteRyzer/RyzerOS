package com.ryzer.os

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.os.Build
import android.util.LruCache
import com.ryzer.os.room.AppGrid
import com.ryzer.os.room.isGame
import java.util.concurrent.Executors
import kotlin.math.min

class AndroidApp(val pkg: String, val activity: String, val label: String, val marked: Boolean) { val key get() = "$pkg/$activity" }

/** The apps on this device, for the shelf's tablet (games) and phone (everything else). */
object AndroidApps {
    @Volatile var all = emptyList<AndroidApp>()
    /** Whether the list was read at least once. */
    @Volatile var loaded = false
    /** Counts up when the list, a place or an icon on a first page changed. */
    var turn = 0; private set
    val icons = LruCache<String, Bitmap>(120)
    private val asked = HashSet<String>()
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "android-apps").apply { priority = Thread.MIN_PRIORITY } }
    private val ui = android.os.Handler(android.os.Looper.getMainLooper())

    /** Reads the list again in the background. [changed] is told only if something is different. */
    fun load(app: Ryzer, changed: () -> Unit) = worker.execute {
        val pm = app.ctx.packageManager
        val now = runCatching {
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .filter { it.activityInfo.packageName != app.ctx.packageName }
                .map { AndroidApp(it.activityInfo.packageName, it.activityInfo.name, it.loadLabel(pm).toString(), marked(it.activityInfo.applicationInfo)) }
                .sortedBy { it.label.lowercase() }
        }.getOrDefault(all)
        if (loaded && now.map { it.key + it.label } == all.map { it.key + it.label }) return@execute
        ui.post { all = now; loaded = true; turn++; changed() }
    }

    @Suppress("DEPRECATION")
    private fun marked(i: ApplicationInfo?) = i != null && (Build.VERSION.SDK_INT >= 26 && i.category == ApplicationInfo.CATEGORY_GAME || i.flags and ApplicationInfo.FLAG_IS_GAME != 0)

    /** The games, or the other apps; without the ones you hid. */
    fun list(app: Ryzer, games: Boolean): List<AndroidApp> {
        val emulators = app.emulators.values.flatMap { e -> e.components.map { it.substringBefore('/') } }.toSet()
        val place = app.state.appPlace
        return all.filter { place[it.key] != "hidden" && isGame(it.marked, it.pkg in emulators, place[it.key]) == games }
    }

    fun hidden(app: Ryzer) = all.filter { app.state.appPlace[it.key] == "hidden" }

    fun put(app: Ryzer, a: AndroidApp, place: String?) {
        if (place == null) app.state.appPlace.remove(a.key) else app.state.appPlace[a.key] = place
        app.state.save(); turn++
    }

    /** The icon, or null until it was read. */
    fun icon(app: Ryzer, a: AndroidApp): Bitmap? {
        icons.get(a.key)?.let { return it }
        if (asked.add(a.key)) worker.execute {
            val b = runCatching {
                val d = app.ctx.packageManager.getActivityIcon(android.content.ComponentName(a.pkg, a.activity))
                Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888).also { d.setBounds(0, 0, 128, 128); d.draw(Canvas(it)) }
            }.getOrNull()
            ui.post { if (b != null) { icons.put(a.key, b); asked.remove(a.key); turn++; app.ctx.redraw() } }
        }
        return null
    }

    fun open(app: Ryzer, a: AndroidApp) {
        runCatching { app.ctx.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(a.pkg, a.activity)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)) }.onFailure { app.sounds.play("error"); app.notify("${a.label} can't be opened") }
    }

    private const val INK = 0xFFF4EFE8.toInt()

    /** Where each icon of a page is on a screen as big as [r]. */
    fun cells(r: RectF, g: AppGrid): List<RectF> {
        val head = r.height() * .1f; val foot = r.height() * .06f
        val cw = r.width() * .96f / g.cols; val ch = (r.height() - head - foot) / g.rows
        return List(g.size) { i -> val x = r.left + r.width() * .02f + i % g.cols * cw; val y = r.top + head + i / g.cols * ch; RectF(x, y, x + cw, y + ch) }
    }

    /** What the device shows. The same drawing is used for its picture on the shelf and, up close, on the flat layer. */
    fun drawScreen(c: Canvas, app: Ryzer, r: RectF, games: Boolean, apps: List<AndroidApp>, g: AppGrid, chosen: Boolean, accent: Int) {
        G.rect(c, r, if (games) 0xFF22344A.toInt() else 0xFF3A2B45.toInt(), r.height() * .012f)
        val u = min(r.width(), r.height())
        G.text(c, if (games) "Games" else "Apps", r.left + u * .04f, r.top + r.height() * .025f, r.height() * .06f, INK, isBold = true)
        if (g.pages > 1) for (p in 0 until g.pages.coerceAtMost(12))
            G.circle(c, r.centerX() + (p - (g.pages.coerceAtMost(12) - 1) / 2f) * u * .035f, r.bottom - r.height() * .03f, u * .009f, if (p == g.page) INK else withAlpha(INK, .35f))
        if (apps.isEmpty()) {
            val s = r.height() * .06f
            G.wrap(if (!loaded) "Looking for apps..." else if (games) "No Android games yet. Move an app here from the phone with START." else "No apps here.", s, r.width() * .84f)
                .forEachIndexed { i, l -> G.text(c, l, r.centerX(), r.centerY() - s + i * s * 1.2f, s, INK, align = 'c') }
            return
        }
        cells(r, g).forEachIndexed { n, cell ->
            val i = g.page * g.size + n; val a = apps.getOrNull(i) ?: return@forEachIndexed
            val on = chosen && i == g.index
            val names = games   // the phone's columns are too narrow for names; the chosen one's is above the shelf
            val side = min(cell.width() * .8f, cell.height() * (if (names) .6f else .84f)) * (if (on) 1.08f else 1f)
            val cy = cell.top + cell.height() * (if (names) .38f else .5f)
            val box = RectF(cell.centerX() - side / 2, cy - side / 2, cell.centerX() + side / 2, cy + side / 2)
            if (on) G.rect(c, RectF(box).apply { inset(-side * .07f, -side * .07f) }, accent, side * .24f)
            val pic = icon(app, a)
            if (pic != null) c.drawBitmap(pic, null, box, G.bitmapPaint)
            else { G.rect(c, box, withAlpha(INK, .25f), side * .2f); G.text(c, a.label.take(1).uppercase(), box.centerX(), box.top + side * .2f, side * .75f, INK, align = 'c', isBold = true) }
            if (names) G.text(c, a.label, cell.centerX(), cell.top + cell.height() * .77f, cell.height() * .17f, INK, align = 'c', maxW = cell.width() * .94f)
        }
    }
}
