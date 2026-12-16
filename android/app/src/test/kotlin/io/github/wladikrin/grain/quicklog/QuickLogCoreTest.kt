package io.github.wladikrin.grain.quicklog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickLogCoreTest {
    private val f50 = LensScale(
        "l50", "Canon", "FD 50mm f/1.8", 50.0,
        listOf(Step("f/1.8", 1.8), Step("f/2.8", 2.8), Step("f/4", 4.0), Step("f/8", 8.0), Step("f/16", 16.0)),
    )
    private val f135 = LensScale(
        "l135", "Canon", "FD 135mm f/3.5", 135.0,
        listOf(Step("f/3.5", 3.5), Step("f/4", 4.0), Step("f/8", 8.0), Step("f/22", 22.0)),
    )
    private val shutters = listOf(Step("1/60", 1 / 60.0), Step("1/125", 1 / 125.0), Step("1/250", 1 / 250.0))
    private val next = Next(8.0, "f/8", "1/125", 1 / 125.0, "l50", "Canon", "FD 50mm f/1.8", 50.0)
    private val blank = Next(null, null, null, null, null, null, null, null)
    private val roll = RollInfo("r", 3, "Velvia 50", "Pentax 67", 10, 7, 50, "f6", frameCount = 6)
    private val mirror = Mirror(roll, true, true, next, shutters, listOf(f50, f135))

    private fun add(id: String, rollId: String = "r", n: Next = next) = Add(id, rollId, 0L, 60, 50, n)

    @Test fun nextNumberFromMirrorOnly() {
        assertEquals(7, QuickLogCore.nextNumber(mirror, emptyList()))
        assertNull(QuickLogCore.nextNumber(mirror.copy(roll = null), emptyList()))
    }

    @Test fun nextNumberCountsPendingAddsOfThisRoll() {
        val ops = listOf(add("a"), add("b"), add("x", rollId = "other"))
        assertEquals(9, QuickLogCore.nextNumber(mirror, ops))
    }

    @Test fun addThenRemoveDoesNotCount() {
        assertEquals(7, QuickLogCore.nextNumber(mirror, listOf(add("a"), Remove("a"))))
        assertEquals(listOf<Add>(), QuickLogCore.pendingAdds(listOf(add("a"), Fix("a", 1.0, 2.0, null), Remove("a"))))
    }

    @Test fun lastFrameIdPrefersPendingAdd() {
        assertEquals("f6", QuickLogCore.lastFrameId(mirror, emptyList()))
        assertEquals("b", QuickLogCore.lastFrameId(mirror, listOf(add("a"), add("b"))))
    }

    @Test fun effectiveNextUsesMatchingOverride() {
        val o = Override("r", "f6", next.copy(aperture = 4.0, apertureLabel = "f/4"))
        assertEquals(o.next, QuickLogCore.effectiveNext(mirror, emptyList(), o))
    }

    @Test fun staleOverrideIsIgnored() {
        val o = Override("r", "older", next.copy(aperture = 4.0))
        assertEquals(next, QuickLogCore.effectiveNext(mirror, emptyList(), o))
        val otherRoll = Override("q", "f6", next.copy(aperture = 4.0))
        assertEquals(next, QuickLogCore.effectiveNext(mirror, emptyList(), otherRoll))
    }

    @Test fun lastAddSettingsWinOverMirror() {
        val n2 = next.copy(shutter = "1/250", seconds = 1 / 250.0)
        assertEquals(n2, QuickLogCore.effectiveNext(mirror, listOf(add("a", n = n2)), null))
    }

    @Test fun canUndoOnlyTheLast() {
        assertTrue(QuickLogCore.canUndo(mirror, listOf(add("a")), "a"))
        assertFalse(QuickLogCore.canUndo(mirror, listOf(add("a"), add("b")), "a"))
        assertFalse(QuickLogCore.canUndo(mirror, emptyList(), null))
        assertTrue(QuickLogCore.canUndo(mirror, emptyList(), "f6"))
    }

    @Test fun stepApertureClampsAtBothEnds() {
        val wide = next.copy(aperture = 1.8, apertureLabel = "f/1.8")
        assertEquals(1.8, QuickLogCore.stepAperture(mirror, wide, -1).aperture!!, 0.0)
        assertEquals(2.8, QuickLogCore.stepAperture(mirror, wide, 1).aperture!!, 0.0)
        assertEquals("f/2.8", QuickLogCore.stepAperture(mirror, wide, 1).apertureLabel)
        val shut = next.copy(aperture = 16.0, apertureLabel = "f/16")
        assertEquals(16.0, QuickLogCore.stepAperture(mirror, shut, 1).aperture!!, 0.0)
    }

    @Test fun stepShutterClampsAndSetsSeconds() {
        val s = QuickLogCore.stepShutter(mirror, next, 1)
        assertEquals("1/250", s.shutter)
        assertEquals(1 / 250.0, s.seconds!!, 1e-12)
        assertEquals("1/250", QuickLogCore.stepShutter(mirror, s, 1).shutter)
        assertEquals("1/60", QuickLogCore.stepShutter(mirror, next.copy(shutter = "1/60"), -1).shutter)
    }

    @Test fun steppersStartMidFromEmpty() {
        val empty = blank.copy(lensId = "l50", focal = 50.0)
        // An empty value lands on the middle of the scale, whichever way.
        assertEquals(4.0, QuickLogCore.stepAperture(mirror, empty, 1).aperture!!, 0.0)
        assertEquals(4.0, QuickLogCore.stepAperture(mirror, empty, -1).aperture!!, 0.0)
        assertEquals("1/125", QuickLogCore.stepShutter(mirror, empty, 1).shutter)
    }

    @Test fun cycleLensWrapsAndClamps() {
        val wide = next.copy(aperture = 1.8, apertureLabel = "f/1.8")
        val n = QuickLogCore.cycleLens(mirror, wide)
        assertEquals("l135", n.lensId)
        assertEquals("FD 135mm f/3.5", n.lensName)
        assertEquals(135.0, n.focal!!, 0.0)
        assertEquals(3.5, n.aperture!!, 0.0)
        assertEquals("f/3.5", n.apertureLabel)
        assertEquals("l50", QuickLogCore.cycleLens(mirror, n).lensId)
    }

    @Test fun cycleLensKeepsAMatchingAperture() {
        assertEquals(8.0, QuickLogCore.cycleLens(mirror, next).aperture!!, 0.0)
    }

    @Test fun cycleLensFromNoLensTakesTheFirst() {
        assertEquals("l50", QuickLogCore.cycleLens(mirror, blank).lensId)
    }

    @Test fun frameLabels() {
        assertEquals("00", QuickLogCore.frameLabel(-1))
        assertEquals("0", QuickLogCore.frameLabel(0))
        assertEquals("12", QuickLogCore.frameLabel(12))
    }

    @Test fun undoOfADrainedFrameCountsBack() {
        // f6 is already in the app's database; Undo queues its Remove.
        val ops = listOf<Op>(Remove("f6"))
        assertEquals(6, QuickLogCore.nextNumber(mirror, ops))
        assertFalse(QuickLogCore.canUndo(mirror, ops, "f6"))
    }

    @Test fun apertureWithoutALensStepsTheMirrorScale() {
        val noLens = mirror.copy(apertures = listOf(Step("f/5.6", 5.6), Step("f/8", 8.0), Step("f/11", 11.0)))
        val n = next.copy(lensId = null, aperture = 8.0, apertureLabel = "f/8")
        assertEquals(11.0, QuickLogCore.stepAperture(noLens, n, 1).aperture)
        assertEquals("f/5.6", QuickLogCore.stepAperture(noLens, n, -1).apertureLabel)
    }

    @Test fun loggedCountFollowsAddsAndUndos() {
        assertEquals(6, QuickLogCore.loggedCount(mirror, emptyList()))
        assertEquals(8, QuickLogCore.loggedCount(mirror, listOf(add("a"), add("b"))))
        assertEquals(7, QuickLogCore.loggedCount(mirror, listOf(add("a"), add("b"), Remove("b"))))
        assertEquals(5, QuickLogCore.loggedCount(mirror, listOf(Remove("f6"))))
        val ahead = mirror.copy(roll = roll.copy(nextNumber = 8, lastFrameId = "f7", frameCount = 7))
        assertEquals(7, QuickLogCore.loggedCount(ahead, listOf(add("f7"))))
        assertNull(QuickLogCore.loggedCount(mirror.copy(roll = null), emptyList()))
    }

    @Test fun anAddTheAppAlreadySavedIsNotCountedTwice() {
        // The app saved f7 and wrote the mirror (next 8, last f7) before acking the queue.
        val ahead = mirror.copy(roll = roll.copy(nextNumber = 8, lastFrameId = "f7"))
        val ops = listOf<Op>(add("f7"))
        assertEquals(8, QuickLogCore.nextNumber(ahead, ops))
        assertEquals(9, QuickLogCore.nextNumber(ahead, ops + add("f8")))
        assertEquals("f7", QuickLogCore.lastFrameId(ahead, ops))
    }

    @Test fun undoOfAnAddTheAppAlreadySavedCountsBack() {
        val ahead = mirror.copy(roll = roll.copy(nextNumber = 8, lastFrameId = "f7"))
        assertEquals(7, QuickLogCore.nextNumber(ahead, listOf(add("f7"), Remove("f7"))))
    }

    @Test fun locationOnlyWhenAllowed() {
        assertEquals(Locate.NONE, QuickLogCore.locate(saveLocation = false, granted = true, visible = true))
        assertEquals(Locate.NONE, QuickLogCore.locate(saveLocation = true, granted = false, visible = false))
    }

    @Test fun outsideTheAppLocationGoesThroughTheService() {
        // A notification, widget or tile tap runs in the background, where "while using the app"
        // location is refused; a foreground service started by the tap gets it.
        assertEquals(Locate.SERVICE, QuickLogCore.locate(saveLocation = true, granted = true, visible = false))
        assertEquals(Locate.DIRECT, QuickLogCore.locate(saveLocation = true, granted = true, visible = true))
    }
}
