package com.ryzer.os

import org.junit.Assert.assertEquals
import org.junit.Test

class QuickToggleTest {
    @Test fun wifiDirectUpTo28() { assertEquals("direct", QuickToggleMode.wifi(28)); assertEquals("panel", QuickToggleMode.wifi(29)) }
    @Test fun bluetoothOld() = assertEquals("direct", QuickToggleMode.bluetooth(30, false))
    @Test fun bluetooth31WithPermission() = assertEquals("direct", QuickToggleMode.bluetooth(31, true))
    @Test fun bluetooth31Asks() = assertEquals("ask", QuickToggleMode.bluetooth(31, false))
    @Test fun bluetooth33Settings() { assertEquals("settings", QuickToggleMode.bluetooth(33, true)); assertEquals("settings", QuickToggleMode.bluetooth(33, false)) }
    @Test fun dnd() { assertEquals("direct", QuickToggleMode.dnd(true)); assertEquals("ask", QuickToggleMode.dnd(false)) }
}
