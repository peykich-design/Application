package com.peykich.himitsu.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RingLogTest {
    @Test
    fun keepsOnlyLatestEntries() {
        var t = 0L
        val log = RingLog(capacity = 3, clock = { t++ })
        repeat(5) { log.add('I', "m$it") }
        assertEquals(listOf("m2", "m3", "m4"), log.entries().map { it.message })
    }

    @Test
    fun capacity500ByDefault() {
        val log = RingLog()
        repeat(600) { log.add('I', "m$it") }
        assertEquals(500, log.entries().size)
        assertEquals("m100", log.entries().first().message)
    }

    @Test
    fun dumpFormatsEachLine() {
        val log = RingLog(capacity = 10, clock = { 42L })
        log.add('W', "注意")
        log.add('E', "失敗")
        assertEquals("42 W 注意\n42 E 失敗", log.dump { it.toString() })
    }

    @Test
    fun clearEmpties() {
        val log = RingLog()
        log.add('I', "x")
        log.clear()
        assertTrue(log.entries().isEmpty())
    }
}
