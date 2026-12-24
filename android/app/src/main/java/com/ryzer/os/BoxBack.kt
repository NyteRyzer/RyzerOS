package com.ryzer.os

import android.graphics.Canvas
import android.graphics.RectF
import com.ryzer.os.room.BESIDE
import com.ryzer.os.room.ShelfInk

/** The chosen game's box is turned around: its back on one side, everything you can do with the game on the other. */
class BoxBack(app: Ryzer, private val home: ShelfHome, private val game: Game, collection: String?) :
    Menu(app, app.title(game), gameItems(app, game, collection) { home.rebuild() }), RoomScreen {
    override val title get() = app.title(game)
    override val needsRedraw get() = false
    override val isNight get() = home.isNight
    private val art get() = app.ctx.room.art(app)
    private var pictures = emptyList<java.io.File>()

    private var state: RoomState? = null
    private var stateOf: List<Any?> = emptyList()

    override fun roomState(): RoomState {
        val base = home.roomState(); val back = art.backId(game); val of = listOf(base, back)
        state?.let { if (of == stateOf) return it }
        stateOf = of
        return base.with(turned = true, back = back).also { state = it }
    }

    init { look(); ShotAlbum.refresh(app) { look(); app.ctx.redraw() } }

    private fun look() { pictures = art.pictures(game); art.refreshBack(game) }

    override fun onResume() { if (gone()) app.pop() else look() }

    /** Hidden or deleted here: there is no box any more to look at. */
    private fun gone() = app.visible(listOf(game)).isEmpty() || Library.find(app.systems, game.key) == null

    override fun handle(a: String) {
        when (a) {
            "start" -> super.handle("b")
            "x" -> if (pictures.isNotEmpty()) { app.sounds.play("select"); app.push(PictureViewer(app, pictures, 0, title)) }
            else -> super.handle(a)
        }
        if (app.current === this && gone()) app.pop()
    }

    override fun onTurn(x: Float) = home.onTurn(x)
    override fun onTopDrag(dx: Float, phase: Int) = home.onTopDrag(dx, phase)
    override fun drawTop(c: Canvas, w: Float, h: Float) = home.drawTop(c, w, h)

    override fun hints() = listOfNotNull(if (pictures.isNotEmpty()) "X" to "Pictures" else null, "B" to "Turn back", "A" to "Select")

    override fun listLeft(w: Float) = if (w / app.logicalH >= BESIDE) w * .45f else 0f

    override fun drawHead(c: Canvas, w: Float): Float {
        val night = if (isNight) 1f else 0f; val x = listLeft(w); val top = if (x > 0) 0f else app.logicalH * .5f
        val ink = ShelfInk.text(1f); val dim = ShelfInk.dim(1f)
        G.rect(c, RectF(x, top, w, app.logicalH), withAlpha(ShelfInk.bar(night), .94f))
        val st = app.state; val time = st.playtime(game.key); val last = st.lastPlayed[game.key]
        Skin.text(c, title, x + 20, top + 10, if (x > 0) 32f else 26f, ink, maxW = w - x - 40)
        val line = if (last == null) "Not played yet" else "Played ${formatDuration(time)}  ·  Last played ${agoText(last)}"
        if (x == 0f) { G.text(c, line, 20f, top + 38, 18f, dim, maxW = w - 40); return top + 62 }
        G.text(c, line, x + 20, top + 49, 19f, dim, maxW = w - x - 40)
        val stars = st.ratings[game.key] ?: 0
        for (i in 0 until 5) G.rect(c, RectF(x + 20 + i * 34, 78f, x + 50 + i * 34, 85f), if (i < stars) ShelfInk.accent(th.c("accent"), 1f) else withAlpha(ink, .22f), 2f)
        G.text(c, if (stars == 0) "Not rated" else "$stars of 5", x + 196, 70f, 18f, dim)
        return top + 100
    }

    override fun draw(c: Canvas, w: Float, h: Float) { super.draw(c, w, h); home.drawHints(c, w, h, hints()) }
}
