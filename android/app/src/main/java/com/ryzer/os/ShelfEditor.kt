package com.ryzer.os

import android.graphics.Canvas
import android.graphics.RectF
import com.ryzer.os.room.BESIDE
import com.ryzer.os.room.Decor
import com.ryzer.os.room.ORDERS
import com.ryzer.os.room.ShelfInk

private fun <T> List<T>.step(from: Int, d: Int) = this[(from.coerceAtLeast(0) + d + size) % size]

private fun shelfItems(app: Ryzer, changed: () -> Unit): List<Item> {
    val cfg = app.cfg
    fun decor() = Decor(cfg.shelfWood, cfg.shelfWall)
    fun put(d: Decor) { cfg.shelfWood = d.wood; cfg.shelfWall = d.wall; cfg.save() }
    fun onOff(name: String, help: String, what: kotlin.reflect.KMutableProperty0<Boolean>) = Item(name, help, value = { if (what.get()) "On" else "Off" }, change = { what.set(!what.get()); cfg.save(); changed() })
    return listOf(
        Item("Room", "Changes the shelf and the wall together.", value = { Decor.roomName(decor()) },
            change = { d -> val i = Decor.ROOMS.indexOfFirst { it.decor == decor() }; put(if (i < 0) Decor.ROOMS[if (d > 0) 0 else Decor.ROOMS.size - 1].decor else Decor.ROOMS.step(i, d).decor) }),
        Item("Shelf", "Woods and painted wood.", value = { Decor.WOODS.firstOrNull { it.id == cfg.shelfWood }?.let { if (it.id == "auto") "Oak & walnut" else it.name } ?: "Oak & walnut" },
            change = { d -> put(decor().copy(wood = Decor.WOODS.step(Decor.WOODS.indexOfFirst { it.id == cfg.shelfWood }, d).id)) }),
        Item("Wall", "Plaster in a colour, or wood panels.", value = { Decor.WALLS.firstOrNull { it.id == cfg.shelfWall }?.let { if (it.id == "auto") "Cream & walnut" else it.name } ?: "Cream & walnut" },
            change = { d -> put(decor().copy(wall = Decor.WALLS.step(Decor.WALLS.indexOfFirst { it.id == cfg.shelfWall }, d).id)) }),
        Item("Light", "Automatic: lamps from 7 in the evening to 7 in the morning.", value = { if (cfg.shelfLight == "auto") "Automatic" else cfg.shelfLight.replaceFirstChar { it.uppercase() } },
            change = { d -> val l = listOf("auto", "day", "night"); cfg.shelfLight = l.step(l.indexOf(cfg.shelfLight), d); cfg.save(); changed() }),
        Item("Arrange by", "How each system's games stand on the shelf.", value = { ORDERS[cfg.shelfOrder] ?: "Name" },
            change = { d -> val l = ORDERS.keys.toList(); cfg.shelfOrder = l.step(l.indexOf(cfg.shelfOrder), d); cfg.save(); changed() }),
        onOff("Stickers", "A star for favorites, a tick for games you beat and a red spark for new ones, on their cases.", cfg::shelfMarks),
        onOff("Consoles", "Each system's console stands beside its games.", cfg::shelfConsoles),
        onOff("Name cards", "The name of each shelf hangs on its edge.", cfg::shelfLabels),
        Item("Menus", "Settings and lists in the colours of your room, or in your theme.", value = { if (cfg.roomMenus) "Like the room" else "Your theme" }, change = { cfg.roomMenus = !cfg.roomMenus; cfg.save() }))
}

/** My shelf: the room changes behind the list while you choose. */
class ShelfEditor(app: Ryzer) : Menu(app, "My shelf", shelfItems(app) { (app.stack.firstOrNull() as? ShelfHome)?.onResume() }), RoomScreen {
    private val home = app.stack.first() as ShelfHome
    override val needsRedraw get() = false
    override val isNight get() = home.isNight
    private var state: RoomState? = null
    private var stateOf: RoomState? = null
    override fun roomState(): RoomState {
        val base = home.roomState()
        state?.let { if (stateOf === base) return it }
        stateOf = base
        return base.with(aside = true).also { state = it }
    }
    override fun hints() = listOf("B" to "Done", "A" to "Change")
    override fun listLeft(w: Float) = if (w / app.logicalH >= BESIDE) w * .45f else 0f
    override fun drawTop(c: Canvas, w: Float, h: Float) = home.drawTop(c, w, h)
    override fun update(dt: Float) = home.update(dt)

    override fun drawHead(c: Canvas, w: Float): Float {
        val x = listLeft(w); val top = if (x > 0) 0f else app.logicalH * .4f
        G.rect(c, RectF(x, top, w, app.logicalH), withAlpha(ShelfInk.bar(if (isNight) 1f else 0f), .94f))
        Skin.text(c, title, x + 20, top + 10, 32f, ShelfInk.text(1f), maxW = w - x - 40)
        return top + 58
    }

    override fun draw(c: Canvas, w: Float, h: Float) { super.draw(c, w, h); home.drawHints(c, w, h, hints()) }
}
