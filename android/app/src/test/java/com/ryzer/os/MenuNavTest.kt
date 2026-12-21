package com.ryzer.os

import org.junit.Assert.assertEquals
import org.junit.Test

class MenuNavTest {
    private val rows = listOf(true, false, false, true, false)
    @Test fun skipsHeaders() = assertEquals(4, MenuNav.next(rows, 2, 1))
    @Test fun skipsHeadersUp() = assertEquals(2, MenuNav.next(rows, 4, -1))
    @Test fun wraps() = assertEquals(1, MenuNav.next(rows, 4, 1))
    @Test fun wrapsUp() = assertEquals(4, MenuNav.next(rows, 1, -1))
    @Test fun allHeadersStay() = assertEquals(2, MenuNav.next(listOf(true, true, true), 2, 1))
    @Test fun noHeadersPlainStep() = assertEquals(1, MenuNav.next(listOf(false, false), 0, 1))
    @Test fun firstSelectable() = assertEquals(1, MenuNav.first(rows))
}
