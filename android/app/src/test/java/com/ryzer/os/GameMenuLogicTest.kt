package com.ryzer.os

import org.junit.Assert.*
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlin.concurrent.thread

class ComboWatchTest {
    private val select = 109; private val start = 108; private val l1 = 102
    private fun watch() = ComboWatch(setOf(select, start), 500)

    @Test fun `both held long enough opens the menu, whichever came first`() {
        for ((a, b) in listOf(select to start, start to select)) {
            val w = watch(); assertFalse(w.key(a, true, 0)); assertTrue("armed", w.key(b, true, 100))
            assertFalse(w.due(599)); assertTrue(w.due(600)); assertFalse("only once", w.due(700))
        }
    }

    @Test fun `letting go early is nothing`() {
        val w = watch(); w.key(select, true, 0); w.key(start, true, 0); w.key(start, false, 300); assertFalse(w.due(600))
        assertTrue("a new try counts from its own start", w.key(start, true, 700)); assertFalse(w.due(1000)); assertTrue(w.due(1200))
    }

    @Test fun `needs a full let-go before it opens again`() {
        val w = watch(); w.key(select, true, 0); w.key(start, true, 0); assertTrue(w.due(500))
        w.key(start, false, 600); assertFalse(w.key(start, true, 700)); assertFalse(w.due(1500))
        w.key(start, false, 1600); w.key(select, false, 1600); w.key(select, true, 1700); w.key(start, true, 1700); assertTrue(w.due(2200))
    }

    @Test fun `another button makes it somebody else's combination`() {
        val before = watch(); before.key(l1, true, 0); before.key(select, true, 10); assertFalse(before.key(start, true, 20)); assertFalse(before.due(900))
        val during = watch(); during.key(select, true, 0); during.key(start, true, 0); during.key(l1, true, 200); during.key(l1, false, 250); assertFalse(during.due(900))
    }

    @Test fun `a button whose let-go was never seen does not block for ever`() {
        val w = watch(); w.key(l1, true, 0); w.key(select, true, 11_000); assertTrue(w.key(start, true, 11_000)); assertTrue(w.due(11_500))
    }

    @Test fun `repeats of a held button do not start the time again`() {
        val w = watch(); w.key(select, true, 0); w.key(start, true, 0); assertFalse(w.key(start, true, 400)); assertTrue(w.due(500))
    }

    @Test fun `a long hold of one button still counts`() {
        val w = watch(); w.key(select, true, 0); w.key(start, true, 20_000); assertTrue(w.due(20_500))
    }

    @Test fun `forgetting everything`() { val w = watch(); w.key(select, true, 0); w.key(start, true, 0); w.reset(); assertFalse(w.due(900)) }

    @Test fun `choices are known by name`() {
        assertEquals(setOf(select, start), Combos.keys("select+start")); assertEquals(setOf(106, 107), Combos.keys("l3+r3"))
        assertEquals("an unknown name is the usual one", Combos.keys("select+start"), Combos.keys("?")); assertEquals("SELECT + START", Combos.label("select+start"))
    }
}

class MenuRulesTest {
    private val plain = MenuFacts("snes9x", inFront = true)

    @Test fun `every game has the same core, quit last`() {
        assertEquals(listOf("resume", "ryzer", "volume", "brightness", "quit"), MenuRules.items(plain))
        assertEquals(listOf("resume", "ryzer", "switch", "volume", "brightness", "notes", "quit"), MenuRules.items(plain.copy(others = 2, notes = true)))
    }

    @Test fun `retroarch's items only once it answered`() {
        val f = plain.copy(emu = "ra:snes9x"); assertFalse("save" in MenuRules.items(f))
        assertEquals(listOf("resume", "ryzer", "save", "load", "fast", "restart", "options", "volume", "brightness", "quit"), MenuRules.items(f.copy(linked = true)))
    }

    @Test fun `emulator options need the service and an emulator that opens its menu with Back`() {
        assertFalse("options" in MenuRules.items(plain.copy(emu = "ppsspp"))); assertTrue("options" in MenuRules.items(plain.copy(emu = "ppsspp", service = true)))
        assertFalse("options" in MenuRules.items(plain.copy(emu = "snes9x", service = true)))
        assertTrue("options" in MenuRules.items(plain.copy(emu = "dolphin_mmjr2", service = true)))
        assertFalse("options" in MenuRules.items(plain.copy(emu = "ra:snes9x", service = true)))
    }

    @Test fun `screenshot from Android 9 with the service`() {
        assertFalse("shot" in MenuRules.items(plain.copy(service = true, sdk = 27))); assertTrue("shot" in MenuRules.items(plain.copy(service = true, sdk = 28)))
        assertFalse("shot" in MenuRules.items(plain.copy(sdk = 34)))
    }

    @Test fun `after Home the game is behind Ryzer, what needs it in front is left out`() {
        val f = MenuFacts("ppsspp", inFront = false, service = true, sdk = 34, canSwap = true)
        assertEquals(listOf("resume", "ryzer", "volume", "brightness", "quit"), MenuRules.items(f)); assertTrue("swap" in MenuRules.items(f.copy(inFront = true)))
    }

    @Test fun `retroarch is known by its id or its app`() {
        assertTrue(MenuRules.isRetro("ra:mgba", null)); assertTrue(MenuRules.isRetro("retroarch", null)); assertTrue(MenuRules.isRetro("pkg:x", "com.retroarch.aarch64"))
        assertFalse(MenuRules.isRetro("ppsspp", "org.ppsspp.ppsspp")); assertFalse(MenuRules.isRetro(null, null))
    }

    @Test fun `quit says what really happened`() {
        assertEquals("Closed Mario", MenuRules.quitMessage("Mario", "RetroArch", asked = true, sdk = 34))
        assertEquals("Closed Mario. If it still shows in Android's recent apps, swipe it away there.", MenuRules.quitMessage("Mario", "PPSSPP", asked = false, sdk = 33))
        assertEquals("Mario is over. PPSSPP itself stays in Android's recent apps; swipe it away there to free its memory.", MenuRules.quitMessage("Mario", "PPSSPP", asked = false, sdk = 34))
    }
}

class GameAliveTest {
    @Test fun `a game from before the device started is not running any more`() {
        assertTrue(MenuRules.stillThere(startedAt = 5000, bootedAt = 1000)); assertFalse(MenuRules.stillThere(startedAt = 500, bootedAt = 1000))
    }
}

class RetroLinkTest {
    private fun server(answer: String?, got: MutableList<String>): DatagramSocket = DatagramSocket(0, InetAddress.getLoopbackAddress()).also { s ->
        thread(isDaemon = true) { runCatching { while (true) { val p = DatagramPacket(ByteArray(256), 256); s.receive(p); val m = String(p.data, 0, p.length); synchronized(got) { got += m }
            if (answer != null && m == "VERSION") answer.toByteArray().let { s.send(DatagramPacket(it, it.size, p.socketAddress)) } } } } }

    @Test fun `alive when it answers with a version`() { val got = ArrayList<String>(); server("1.19.1\n", got).use { assertTrue(RetroLink(it.localPort).alive(1000)); assertEquals(listOf("VERSION"), got) } }
    @Test fun `something else on that port is not retroarch`() { server("hello", ArrayList()).use { assertFalse(RetroLink(it.localPort).alive(1000)) } }
    @Test fun `silence or nobody there`() {
        server(null, ArrayList()).use { assertFalse(RetroLink(it.localPort).alive(100)) }
        val free = DatagramSocket(0).use { it.localPort }; assertFalse(RetroLink(free).alive(100))
    }
    @Test fun `quit is asked for twice, and only while it answers`() {
        val got = ArrayList<String>(); server("1.9", got).use { assertTrue(RetroLink(it.localPort).quit(50)); Thread.sleep(100); assertEquals(listOf("VERSION", "QUIT", "QUIT"), got) }
        val quiet = ArrayList<String>(); server(null, quiet).use { assertFalse(RetroLink(it.localPort).quit(50, 100)); Thread.sleep(100); assertEquals(listOf("VERSION"), quiet) }
    }
}
