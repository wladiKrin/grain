package io.github.wladikrin.grain.quicklog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class QuickLogStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun store() = QuickLogStore(tmp.root)

    @Test fun ackDropsOnlyTheLinesRead() {
        val s = store()
        s.append(Remove("a"))
        s.append(Remove("b"))
        val read = s.readQueue()
        s.append(Remove("c"))
        s.ackQueue(read.size)
        assertEquals(listOf(Remove("c")), s.ops())
    }

    @Test fun unackedLinesStay() {
        val s = store()
        s.append(Remove("a"))
        s.readQueue()
        assertEquals(listOf(Remove("a")), s.ops())
    }

    @Test fun takeShootingOffClearsTheFlag() {
        val s = store()
        s.setShootingOff()
        assertTrue(s.takeShootingOff())
        assertFalse(s.takeShootingOff())
        assertFalse(s.shootingOff())
    }
}
