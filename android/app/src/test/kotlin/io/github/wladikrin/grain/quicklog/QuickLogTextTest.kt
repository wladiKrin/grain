package io.github.wladikrin.grain.quicklog

import org.junit.Assert.assertEquals
import org.junit.Test

class QuickLogTextTest {
    private val next = Next(8.0, "f/8", "1/125", 0.008, "l", "Pentax", "SMC 105mm f/2.4", 105.0)
    private val roll = RollInfo("r", 3, "Velvia 50", "Pentax 67", 10, 7, 50, "f6")

    @Test fun settingsLine() {
        assertEquals("f/8 · 1/125 · 105mm", QuickLogText.settings(next))
        assertEquals("f/8 · 1/125 · 45.5mm", QuickLogText.settings(next.copy(focal = 45.5)))
        assertEquals("1/125", QuickLogText.settings(next.copy(aperture = null, apertureLabel = null, focal = null)))
        assertEquals("No settings yet", QuickLogText.settings(Next(null, null, null, null, null, null, null, null)))
    }

    @Test fun beforeALog() {
        assertEquals("Roll 3 · next 7/10", QuickLogText.title(roll, "7", null))
        assertEquals("f/8 · 1/125 · 105mm", QuickLogText.text(roll, "7", next, null))
    }

    @Test fun afterALog() {
        val last = QuickLogStore.Last("q", "7", 0L)
        assertEquals("Frame 7 logged 14:32", QuickLogText.title(roll, "8", last to "14:32"))
        assertEquals("Next 8/10 · f/8 · 1/125 · 105mm", QuickLogText.text(roll, "8", next, last to "14:32"))
    }

    @Test fun overrunKeepsCounting() {
        assertEquals("Roll 3 · next 13/10", QuickLogText.title(roll, "13", null))
    }

    @Test fun privateDetails() {
        assertEquals("Velvia 50 · Pentax 67", QuickLogText.details(roll))
    }

    @Test fun widgetStatus() {
        val last = QuickLogStore.Last("q", "7", 0L)
        assertEquals("Frame 7 logged 14:32", QuickLogText.status(roll, last to "14:32"))
        assertEquals("Same as the last frame", QuickLogText.status(roll, null))
        assertEquals("First frame of the roll", QuickLogText.status(roll.copy(lastFrameId = null), null))
    }

    @Test fun widgetHeader() {
        assertEquals("Roll 3 · Velvia 50", QuickLogText.rollTitle(roll))
        assertEquals("Log frame 7", QuickLogText.logButton("7"))
        assertEquals("Log 7", QuickLogText.tinyLog("7"))
        assertEquals("6/10", QuickLogText.loggedCount(roll, 6))
        assertEquals("Roll 3 · next 7", QuickLogText.compactTitle(roll, "7"))
    }

    @Test fun tallWidgetInfo() {
        assertEquals("ISO 50 · 4 left", QuickLogText.info(roll, 6))
        assertEquals("ISO 50 · roll full", QuickLogText.info(roll, 10))
        assertEquals("ISO 50 · roll full", QuickLogText.info(roll, 12))
    }

    @Test fun smallWidgetLine() {
        assertEquals("next 7/10 · f/8 · 1/125 · 105mm", QuickLogText.nextLine(roll, "7", next))
    }
}
