package io.github.wladikrin.grain.quicklog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickLogJsonTest {
    /** What lib/quicklog/mirror.dart writes (test/quicklog/mirror_test.dart). */
    private val sample = """
        {"v":1,
         "roll":{"id":"r","number":3,"film":"Velvia 50","camera":"Pentax 67","size":10,
                 "nextNumber":7,"iso":50,"lastFrameId":"f6","frameCount":6},
         "saveLocation":true,"shooting":false,
         "next":{"aperture":8.0,"shutter":"1/125","exposureTime":0.008,"lensId":"l105",
                 "lensMake":"Pentax","lensName":"SMC 105mm f/2.4","focal":105.0},
         "apertures":[{"label":"f/8","value":8.0}],
         "shutters":[{"label":"1/60","seconds":0.016666666666666666},{"label":"1/125","seconds":0.008}],
         "lenses":[{"id":"l105","make":"Pentax","name":"SMC 105mm f/2.4","focal":105.0,
                    "apertures":[{"label":"f/2.4","value":2.4},{"label":"f/8","value":8.0}]}]}
    """.trimIndent()

    @Test fun parsesTheDartMirror() {
        val m = QuickLogJson.mirror(sample)!!
        assertEquals(RollInfo("r", 3, "Velvia 50", "Pentax 67", 10, 7, 50, "f6", 6), m.roll)
        assertEquals(true, m.saveLocation)
        assertEquals(false, m.shooting)
        assertEquals(Next(8.0, "f/8", "1/125", 0.008, "l105", "Pentax", "SMC 105mm f/2.4", 105.0), m.next)
        assertEquals(listOf(Step("1/60", 1 / 60.0), Step("1/125", 0.008)), m.shutters)
        assertEquals(listOf(Step("f/8", 8.0)), m.apertures)
        assertEquals("l105", m.lenses.single().id)
        assertEquals(Step("f/2.4", 2.4), m.lenses.single().apertures.first())
    }

    @Test fun noRollAndNulls() {
        val m = QuickLogJson.mirror(
            """{"v":1,"roll":null,"saveLocation":false,"shooting":false,
               "next":{"aperture":null,"shutter":null,"exposureTime":null,"lensId":null,"lensMake":null,
               "lensName":null,"focal":null},"shutters":[],"lenses":[]}""",
        )!!
        assertNull(m.roll)
        assertEquals(emptyList<Step>(), m.apertures)
        assertEquals(Next(null, null, null, null, null, null, null, null), m.next)
    }

    @Test fun apertureLabelWithoutAMatchingStep() {
        val m = QuickLogJson.mirror(sample.replace("\"aperture\":8.0", "\"aperture\":5.6"))!!
        assertEquals("f/5.6", m.next.apertureLabel)
    }

    @Test fun badMirrorsAreNull() {
        assertNull(QuickLogJson.mirror("{}"))
        assertNull(QuickLogJson.mirror("not json"))
        assertNull(QuickLogJson.mirror(sample.replace("\"v\":1", "\"v\":2")))
    }

    @Test fun opsRoundTrip() {
        val n = Next(8.0, "f/8", "1/125", 0.008, null, null, null, null)
        val ops = listOf(
            Add("a", "r", 1_767_225_600_000L, 60, 50, n),
            Fix("a", 38.7, -9.1, 12.5f),
            Fix("b", 1.0, 2.0, null),
            Remove("a"),
        )
        for (op in ops) assertEquals(op, QuickLogJson.op(QuickLogJson.line(op)))
    }

    @Test fun addLineHasTheDartKeys() {
        val line = QuickLogJson.line(Add("a", "r", 5L, 60, 50, Next(8.0, "f/8", null, null, null, null, null, null)))
        for (k in listOf("\"op\":\"add\"", "\"takenAtMs\":5", "\"utcOffsetMinutes\":60", "\"iso\":50", "\"exposureTime\"", "\"aperture\":8")) {
            assert(line.contains(k)) { "$k missing in $line" }
        }
        assert(!line.contains("apertureLabel"))
    }

    @Test fun badOpIsNull() {
        assertNull(QuickLogJson.op("{\"op\":\"x\",\"id\":\"a\"}"))
        assertNull(QuickLogJson.op("garbage"))
    }

    @Test fun overrideRoundTrip() {
        val o = Override("r", null, Next(4.0, "f/4", "1/60", 1 / 60.0, "l", "M", "N", 50.0))
        assertEquals(o, QuickLogJson.override(QuickLogJson.override(o)))
        assertNull(QuickLogJson.override("{}"))
    }
}
