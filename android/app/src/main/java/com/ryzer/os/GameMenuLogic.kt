package com.ryzer.os

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

// Rules behind the menu that opens in every game, kept free of Android so they run in plain unit tests.

/**
 * Watches for the menu's button combination: exactly those buttons held together for [hold] ms. It only looks;
 * the game gets every button too. Call [key] for each button and, if it says so, [due] when the time is up.
 */
class ComboWatch(var combo: Set<Int>, var hold: Long = 500) {
    private val down = HashMap<Int, Long>()
    private var since = -1L         // when the combination was complete, or -1
    private var spent = false       // opened or spoilt: all of its buttons have to be let go first

    /** True when the combination has just been completed: ask [due] again after [hold] ms. */
    fun key(code: Int, down: Boolean, at: Long): Boolean {
        if (!down) {
            this.down.remove(code)
            if (code in combo) since = -1
            if (combo.none { it in this.down }) spent = false
            return false
        }
        if (this.down.putIfAbsent(code, at) != null) return false      // a repeat
        this.down.entries.removeAll { it.key !in combo && at - it.value > STALE }
        if (code !in combo) { if (since >= 0) spent = true; since = -1; return false }
        if (spent || this.down.keys != combo) return false
        since = at
        return true
    }

    fun due(at: Long): Boolean {
        if (spent || since < 0 || at - since < hold) return false
        spent = true; since = -1
        return true
    }

    fun reset() { down.clear(); since = -1; spent = false }

    private companion object { const val STALE = 10_000L }     // a let-go that never came (pad unplugged)
}

object Combos {
    /** Names for the settings file, with Android's key codes. */
    private val ALL = linkedMapOf("select+start" to setOf(109, 108), "l3+r3" to setOf(106, 107), "select+l1" to setOf(109, 102),
        "select+r1" to setOf(109, 103), "start+l1" to setOf(108, 102), "start+r1" to setOf(108, 103))
    val names get() = ALL.keys.toList()
    fun keys(name: String): Set<Int> = ALL[name] ?: ALL.getValue("select+start")
    fun label(name: String) = (if (name in ALL) name else "select+start").uppercase().replace("+", " + ")
}

/** What is known about the running game when the menu opens. [inFront]: right behind the menu; false after Home. */
data class MenuFacts(val emu: String?, val inFront: Boolean, val linked: Boolean = false, val service: Boolean = false, val sdk: Int = 30,
    val canSwap: Boolean = false, val others: Int = 0, val notes: Boolean = false)

object MenuRules {
    private val BACK_OPENS_MENU = setOf("ppsspp", "drastic", "azahar", "citra", "mandarine", "lime3ds", "dolphin", "duckstation", "nethersx2", "armsx2",
        "flycast", "eden", "m64plus_fz", "mupen64plus_ae", "melonds")

    /** A game started before the device was last switched on is over, whatever the notes say. */
    fun stillThere(startedAt: Long, bootedAt: Long) = startedAt >= bootedAt

    fun isRetro(emu: String?, pkg: String?) = emu != null && (emu.startsWith("ra:") || emu == "retroarch") || pkg?.startsWith("com.retroarch") == true

    fun backOpensMenu(emu: String?) = emu != null && (emu in BACK_OPENS_MENU || emu.substringBefore('_') in BACK_OPENS_MENU || emu == "azaharplus")

    /** The menu's items, top to bottom. What can't work in this game is left out. */
    fun items(f: MenuFacts): List<String> = buildList {
        add("resume"); add("ryzer")
        if (f.others > 0) add("switch")
        if (f.linked) { add("save"); add("load"); add("fast"); add("restart") }
        if (f.linked || f.inFront && f.service && backOpensMenu(f.emu)) add("options")
        if (f.inFront && f.service && f.sdk >= 28) add("shot")
        if (f.inFront && f.canSwap) add("swap")
        add("volume"); add("brightness")
        if (f.notes) add("notes")
        add("quit")
    }

    /** From Android 14 on, no app can close another one: only the emulator itself can, when [asked] and able to. */
    fun quitMessage(title: String, emulator: String, asked: Boolean, sdk: Int) = when {
        asked -> "Closed $title"
        sdk < 34 -> "Closed $title. If it still shows in Android's recent apps, swipe it away there."
        else -> "$title is over. $emulator itself stays in Android's recent apps; swipe it away there to free its memory."
    }
}

/** RetroArch's "Network Commands", on this device only. Never use it on the main thread. */
class RetroLink(private val port: Int = 55355) {
    private val here = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))

    private fun DatagramSocket.say(command: String) = command.toByteArray().let { send(DatagramPacket(it, it.size, here, this@RetroLink.port)) }

    /** RetroArch is there, takes commands, and is running rather than frozen. */
    fun alive(wait: Int = 300): Boolean = runCatching {
        DatagramSocket().use { s ->
            s.soTimeout = wait; s.say("VERSION")
            val p = DatagramPacket(ByteArray(64), 64); s.receive(p)
            Regex("""\d+\.\d+.*""").matches(String(p.data, 0, p.length).trim())
        }
    }.getOrDefault(false)

    fun send(command: String) { runCatching { DatagramSocket().use { it.say(command) } } }

    /**
     * Asks it to close: twice, as its "press quit twice" is on by default. Only when it is alive, or the command
     * would wait and close the next game instead.
     */
    fun quit(gap: Long = 150, wait: Int = 300): Boolean {
        if (!alive(wait)) return false
        send("QUIT"); Thread.sleep(gap); send("QUIT")
        return true
    }
}
