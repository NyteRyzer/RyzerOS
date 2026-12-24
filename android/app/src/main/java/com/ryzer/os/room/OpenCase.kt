package com.ryzer.os.room

/** The pieces of a case that opens. Those [onLid] turn with it. */
enum class OpenPart(val onLid: Boolean = false) { TRAY, INSIDE, SPINE, BACK, FACE, LID(true), FRONT(true), SPINE_LID(true), GLASS(true) }

/**
 * The same case as on the shelf, in two pieces. Plastic ones open on their left like a book; a cardboard box
 * opens its top flap.
 */
object OpenCase {
    /** Where a plastic case is split: this much of its depth stays, the rest is the lid. */
    const val HINGE = .6f
    private const val LIFT = .0015f
    private const val WALL = 1.6f       // millimetres
    private const val STRIP = 13f       // a CD case's hinge strip

    private fun split(s: CaseSpec) = -s.d / 2 + s.d * HINGE

    fun build(s: CaseSpec): Map<OpenPart, MeshData> {
        val w = s.w; val h = s.h; val d = s.d; val out = LinkedHashMap<OpenPart, MeshData>()
        val tray = Kit(); val inside = Kit(); val lid = Kit()
        if (s.kind == CaseKind.CARDBOARD) {
            val t = 1.2f; val y = h - t
            for (z in listOf(-1, 1)) tray.box(w, y, t, z = z * (d - t) / 2, r = .5f)
            for (x in listOf(-1, 1)) tray.box(t, y, d, x * (w - t) / 2, r = .5f)
            tray.box(w - 1, t, d - 1, r = .5f)
            inside.box(w - 3 * t, h * .8f, d - 3 * t, y = t, r = .5f)
            lid.box(w, t, d, y = y, r = .5f)
            out[OpenPart.FACE] = picture(-w / 200 + .006f, w / 200 - .006f, .006f, h / 100 - .006f, d / 200 + LIFT, 0f, 0f, 1f, 1f)
            out[OpenPart.SPINE] = side(w, h, .006f, -d / 2 + .5f, d / 2 - .5f, 0f, 1f)
        } else {
            val cut = split(s); val z0 = -d / 2; val back = cut - z0; val front = d / 2 - cut; val jewel = s.kind == CaseKind.JEWEL
            /** A shallow box without a cover: a plate and four walls, open towards the other half. */
            fun shell(k: Kit, zPlate: Float, z: Float, deep: Float, r: Float) {
                k.box(w, h, WALL, z = zPlate, r = .7f)
                for (y in listOf(0f, h - WALL)) k.box(w, WALL, deep, y = y, z = z, r = r)
                for (x in listOf(-1, 1)) k.box(WALL, h, deep, x * (w - WALL) / 2, z = z, r = r)
            }
            shell(tray, z0 + WALL / 2, z0 + back / 2, back, .7f)
            if (jewel) {
                tray.box(STRIP, h - 1, d * .88f, -w / 2 + STRIP / 2 + .4f, .5f, z0 + d * .44f, .8f)
                for (i in 0 until 16) tray.add(CaseMesh.ridge((-w / 2 + 3) / 100, (-w / 2 + 10) / 100, (5 + i * (h - 10) / 16) / 100, (h - 10) / 3200, (z0 + d * .88f) / 100))
                lid.box(w - STRIP - 3, h - 5, .8f, STRIP / 2 - 1, 2.5f, d * .4f - .5f, .2f)      // the booklet's back
                out[OpenPart.FRONT] = picture(-w / 200 + .13f, w / 200 - .025f, .025f, h / 100 - .025f, d / 100 * .4f + LIFT, 0f, 0f, 1f, 1f)
                val g = Kit(); g.box(w, h, 1.2f, z = d / 2 - .6f, r = .5f); for (y in listOf(0f, h - 1.2f)) g.box(w, 1.2f, front, y = y, z = cut + front / 2, r = .4f)
                out[OpenPart.GLASS] = CaseMesh.merge(g.parts)
            } else {
                shell(lid, d / 2 - WALL / 2, cut + front / 2, front, .7f)
                val e = if (s.kind == CaseKind.KEEP) .03f else .036f
                out[OpenPart.FRONT] = picture(-w / 200 + e * .7f, w / 200 - e, e, h / 100 - e, d / 200 + LIFT, 0f, 0f, 1f, 1f)
                for (y in listOf(.2f, .72f)) lid.box(w * .1f, 2.5f, 4f, w * .2f, h * y, cut + front - 3f, .8f)      // clips for the booklet
                out[OpenPart.SPINE_LID] = side(w, h, e, cut + .3f, d / 2 - e * 80, HINGE, 1f)
            }
            when (s.media) {
                Media.DISC, Media.MINI_DISC -> {
                    val r = if (s.media == Media.DISC) 61f else 41f; val up = Mat4.translate((if (jewel) STRIP / 2 else 0f) / 100, h / 200, (z0 + WALL) / 100) * Mat4.rotateX((Math.PI / 2).toFloat())
                    inside.add(CaseMesh.cylinder(r / 100, .012f, 48, r / 100 * .9f).moved(up)); inside.add(CaseMesh.cylinder(.07f, .034f, 20).moved(up))
                }
                else -> { val m = bed(s); val y = seatY(s, m)       // four corners that hold it
                    for (x in listOf(-1, 1)) { inside.box(3f, m.h * .5f, minOf(m.d, back - 3), x * (m.w / 2 + 2), y + m.h * .25f, z0 + WALL + minOf(m.d, back - 3) / 2, .8f) } }
            }
            out[OpenPart.SPINE] = side(w, h, .03f, z0 + if (jewel) 1f else 2.4f, if (jewel) d * .4f else cut - .3f, 0f, if (jewel) 1f else HINGE)
        }
        out[OpenPart.TRAY] = CaseMesh.merge(tray.parts); out[OpenPart.INSIDE] = CaseMesh.merge(inside.parts); out[OpenPart.LID] = CaseMesh.merge(lid.parts)
        out[OpenPart.BACK] = picture(-w / 200 + .03f, w / 200 - .03f, .03f, h / 100 - .03f, d / 200 + LIFT, 0f, 0f, 1f, 1f).moved(Mat4.rotateY(Math.PI.toFloat()))
        return out
    }

    /** Part of the left side, from [za] to [zb] millimetres, showing the spine's picture from [u0] to [u1]. */
    private fun side(w: Float, h: Float, e: Float, za: Float, zb: Float, u0: Float, u1: Float): MeshData {
        val x = -w / 200 - LIFT; val a = za / 100; val b = zb / 100; val y1 = h / 100 - e
        return MeshData(floatArrayOf(x, e, a, -1f, 0f, 0f, u0, 1f, x, e, b, -1f, 0f, 0f, u1, 1f, x, y1, b, -1f, 0f, 0f, u1, 0f, x, y1, a, -1f, 0f, 0f, u0, 0f), shortArrayOf(0, 1, 2, 0, 2, 3))
    }

    /** What a plastic case was made for, for the shape of its bed. */
    private fun bed(s: CaseSpec) = when (s.media) {
        Media.UMD -> Consoles.media("psp", ""); Media.CARTRIDGE -> Consoles.media("genesis", "")
        else -> Consoles.media(if (s.h > 160) "switch" else "nds", "")
    }

    private fun seatY(s: CaseSpec, m: MediaSpec) = when {
        s.kind == CaseKind.CARDBOARD -> s.h - m.h - 4f
        else -> (s.h - m.h) / 2
    }.coerceAtLeast(1.3f)

    /** Turns the lid: 0 shut, 1 open. */
    fun lid(s: CaseSpec, open: Float): Mat4 {
        val a = Math.toRadians((if (s.kind == CaseKind.CARDBOARD) -200.0 else -115.0) * open).toFloat()
        val x = if (s.kind == CaseKind.CARDBOARD) 0f else -s.w / 200; val y = if (s.kind == CaseKind.CARDBOARD) s.h / 100 else 0f
        val z = if (s.kind == CaseKind.CARDBOARD) -s.d / 200 else split(s) / 100
        return Mat4.translate(x, y, z) * (if (s.kind == CaseKind.CARDBOARD) Mat4.rotateX(a) else Mat4.rotateY(a)) * Mat4.translate(-x, -y, -z)
    }

    /** Where the game is: 0 in its case, 1 clear of it, upwards out of cardboard and towards you out of plastic. */
    fun seat(s: CaseSpec, m: MediaSpec, out: Float): Mat4 {
        val y = seatY(s, m); val x = if (s.kind == CaseKind.JEWEL) STRIP / 2 - 2f else 0f
        if (s.kind == CaseKind.CARDBOARD) return Mat4.translate(0f, (y + (s.h + 6 - y) * out) / 100, 0f)
        val z = -s.d / 2 + WALL + .3f + m.d / 2
        return Mat4.translate(x / 100, y / 100, (z + (s.d / 2 + m.d / 2 + 12 - z) * out) / 100)
    }
}

/** A case standing open, with its game somewhere between in and [out] of it; without [media] it is empty. */
fun openCase(item: Item, media: MediaSpec?, open: Float, out: Float, at: Mat4): List<Solid> {
    val s = item.spec; val card = s.kind == CaseKind.CARDBOARD; val jewel = s.kind == CaseKind.JEWEL; val turned = at * OpenCase.lid(s, open)
    val printed = if (card) Paint(color = item.base, rough = .55f, coat = .1f) else Paint(color = item.base, rough = .34f, coat = .55f)
    fun shows(tex: String) = Paint(tex, color = item.base, rough = printed.rough, coat = printed.coat)
    val shell = Paint(color = if (card) item.base else s.plastic, rough = if (card) .6f else .36f, coat = if (card) 0f else .2f)
    val id = "open:${s.kind}:${s.media}:${s.w}:${s.h}:${s.d}"; val parts = kept(id) { OpenCase.build(s) }
    val solids = parts.map { (p, m) ->
        val key = "$id:$p" + if (p == OpenPart.TRAY || p == OpenPart.LID) ":BODY" else ""
        val paint = when (p) {
            OpenPart.TRAY -> shell
            OpenPart.LID -> if (jewel) Paint(color = 0xFFF2EFE8.toInt(), rough = .7f) else shell
            OpenPart.INSIDE -> if (card) Paint(color = 0xFFC9BDA6.toInt(), rough = .85f) else Paint(color = s.plastic, rough = .5f)
            OpenPart.FRONT, OpenPart.FACE -> shows("front:${item.id}")
            OpenPart.SPINE, OpenPart.SPINE_LID -> shows("spine:${item.spineId}")
            OpenPart.BACK -> printed
            OpenPart.GLASS -> Paint(coat = 1f, rough = .05f)
        }
        Solid(key, { m }, paint, if (p.onLid) turned else at, if (p == OpenPart.GLASS) Kind.GLASS else Kind.SOLID)
    }
    return if (media == null) solids else solids + mediaSolids(media, item, at * OpenCase.seat(s, media, out))
}
