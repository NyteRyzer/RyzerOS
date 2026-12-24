package com.ryzer.os.room

import kotlin.math.abs
import kotlin.math.max

/*
 * The case every system's games were sold in. Sizes are millimetres: width x height x depth.
 * "published" = found in a source (see the 4.0 design); "estimated" = to be checked before 4.0 ships.
 */

enum class CaseKind { KEEP, CLAMSHELL, JEWEL, CARDBOARD, MARQUEE, DEVICE }

/** What comes out of the case. */
enum class Media { CARTRIDGE, CARD, UMD, DISC, MINI_DISC, FLOPPY, COIN }

class CaseSpec(val kind: CaseKind, val w: Float, val h: Float, val d: Float, val plastic: Int, val media: Media)

/** Which part of a cover is printed. Values outside 0..1 mean a plain [border] around the whole cover. */
class Crop(val u0: Float, val v0: Float, val u1: Float, val v1: Float, val border: Boolean)

object Cases {
    /** The Android shelf's tablet and phone: made up, no real model. */
    val TABLET = CaseSpec(CaseKind.DEVICE, 200f, 135f, 9f, 0xFF2A2C31.toInt(), Media.CARD)
    val PHONE = CaseSpec(CaseKind.DEVICE, 74f, 150f, 9f, 0xFF2A2C31.toInt(), Media.CARD)
    /** Millimetres from a device's edge to its picture. */
    const val BEZEL = 5f

    private const val CARD_BROWN = 0xFF8A7B66.toInt()
    private const val TOLERANCE = 0.08f

    private fun keep(w: Int, h: Int, d: Int, rgb: Int, m: Media) = CaseSpec(CaseKind.KEEP, w.toFloat(), h.toFloat(), d.toFloat(), rgb or (0xFF shl 24), m)
    private fun jewel(w: Int, h: Int, d: Int, rgb: Int, m: Media) = CaseSpec(CaseKind.JEWEL, w.toFloat(), h.toFloat(), d.toFloat(), rgb or (0xFF shl 24), m)
    private fun clam(rgb: Int) = CaseSpec(CaseKind.CLAMSHELL, 127f, 178f, 27f, rgb or (0xFF shl 24), Media.CARTRIDGE)
    private fun card(w: Int, h: Int, d: Int, m: Media = Media.CARTRIDGE) = CaseSpec(CaseKind.CARDBOARD, w.toFloat(), h.toFloat(), d.toFloat(), CARD_BROWN, m)

    private val table: Map<String, CaseSpec> = mapOf(
        "ps2" to keep(135, 190, 15, 0x141518, Media.DISC),          // published (w, h)
        "gc" to keep(135, 190, 15, 0x17171B, Media.MINI_DISC),      // published (w, h)
        "wii" to keep(135, 190, 15, 0xF1F1EF, Media.DISC),          // published (w, h)
        "wiiu" to keep(135, 190, 15, 0x2F6FB0, Media.DISC),         // published (w, h)
        "nds" to keep(135, 122, 15, 0x1B1C1F, Media.CARD),          // published
        "3ds" to keep(135, 122, 14, 0xEFEFED, Media.CARD),          // published
        "psp" to keep(104, 171, 14, 0xD9DCDE, Media.UMD),           // estimated
        "psvita" to keep(105, 135, 13, 0x2456A8, Media.CARD),       // estimated
        "switch" to keep(105, 170, 10, 0xDFE2E4, Media.CARD),       // estimated
        "psx" to jewel(142, 125, 10, 0x1A1A1C, Media.DISC),         // estimated
        "dreamcast" to jewel(142, 125, 10, 0xE9E9EA, Media.DISC),   // estimated
        "pce" to jewel(142, 125, 10, 0x1A1A1C, Media.CARD),         // estimated
        "saturn" to jewel(140, 213, 14, 0x1A1A1C, Media.DISC),      // estimated
        "segacd" to jewel(140, 213, 14, 0x1A1A1C, Media.DISC),      // estimated
        "genesis" to clam(0x141416),                                // estimated
        "mastersystem" to clam(0x1D1D20),                           // estimated
        "nes" to card(127, 178, 22),                                // estimated
        "snes" to card(178, 127, 30),                               // estimated
        "n64" to card(184, 130, 30),                                // estimated
        "gb" to card(125, 125, 25),                                 // estimated
        "gbc" to card(125, 125, 25),                                // estimated
        "gba" to card(125, 125, 22),                                // estimated
        "gamegear" to card(125, 150, 25),                           // estimated
        "atari2600" to card(135, 180, 28),                          // estimated
        "ngpc" to card(100, 125, 22),                               // estimated
        "dos" to card(200, 240, 35, Media.FLOPPY),                  // estimated
        "arcade" to CaseSpec(CaseKind.MARQUEE, 200f, 75f, 12f, 0xFF17171B.toInt(), Media.COIN),   // our own design
    )
    private val plain = card(127, 178, 25)   // systems you added yourself

    fun known(id: String) = id in table
    fun of(system: String): CaseSpec = table[system] ?: plain

    /** Width over height of the part that is printed: a CD case's hinge strip is not. */
    private fun printed(spec: CaseSpec) = if (spec.kind == CaseKind.JEWEL) (spec.w - 15.5f) / (spec.h - 5) else spec.w / spec.h

    /** How far the cover's shape is from the case's: 0 = the same. */
    private fun off(spec: CaseSpec, coverW: Int, coverH: Int) = (coverW.toFloat() / coverH) / printed(spec) - 1

    /** A cardboard box takes the shape of its cover (a Japanese SNES box stands, a US one lies). Plastic never changes. */
    fun fitted(spec: CaseSpec, coverW: Int, coverH: Int): CaseSpec {
        if (spec.kind != CaseKind.CARDBOARD || coverW <= 0 || coverH <= 0 || abs(off(spec, coverW, coverH)) <= TOLERANCE) return spec
        val ratio = (coverW.toFloat() / coverH).coerceIn(0.5f, 2f)
        val long = max(spec.w, spec.h)
        fun step(v: Float) = Math.round(v / 3) * 3f   // to 3 mm: a big library then shares a few shapes
        return if (ratio >= 1f) CaseSpec(spec.kind, long, step(long / ratio), spec.d, spec.plastic, spec.media)
        else CaseSpec(spec.kind, step(long * ratio), long, spec.d, spec.plastic, spec.media)
    }

    fun crop(spec: CaseSpec, coverW: Int, coverH: Int): Crop {
        if (coverW <= 0 || coverH <= 0) return Crop(0f, 0f, 1f, 1f, false)
        val k = off(spec, coverW, coverH) + 1            // > 1: the cover is wider than the case
        val fits = abs(k - 1) <= TOLERANCE
        // A crop trims the direction that is too long; a border adds to the one that is too short
        val across = if (fits) k > 1 else k < 1
        val span = if (across) 1 / k else k
        val a = (1 - span) / 2
        return if (across) Crop(a, 0f, 1 - a, 1f, !fits) else Crop(0f, a, 1f, 1 - a, !fits)
    }
}
