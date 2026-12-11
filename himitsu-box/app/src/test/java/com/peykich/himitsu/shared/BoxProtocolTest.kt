package com.peykich.himitsu.shared

import com.peykich.himitsu.shared.BoxProtocol.Command
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoxProtocolTest {
    @Test
    fun parsesEveryCommandByName() {
        Command.entries.forEach { assertEquals(it, Command.parse(it.name)) }
    }

    @Test
    fun unknownCommandIsNull() {
        assertNull(Command.parse("WIPE_EVERYTHING"))
        assertNull(Command.parse(null))
        assertNull(Command.parse("ping"))
    }
}
