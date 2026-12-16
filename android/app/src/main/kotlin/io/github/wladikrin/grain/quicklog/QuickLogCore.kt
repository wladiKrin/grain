package io.github.wladikrin.grain.quicklog

/** One value of a stepper scale: what it shows and its nominal value (f-number or seconds). */
data class Step(val label: String, val value: Double)

/** A lens the widget may cycle to, with its apertures at [focal]. */
data class LensScale(val id: String, val make: String, val name: String, val focal: Double, val apertures: List<Step>)

/** The settings the next quick-logged frame gets (lib/quicklog/next_settings.dart). */
data class Next(
    val aperture: Double?,
    val apertureLabel: String?,
    val shutter: String?,
    val seconds: Double?,
    val lensId: String?,
    val lensMake: String?,
    val lensName: String?,
    val focal: Double?,
)

data class RollInfo(
    val id: String,
    val number: Int,
    val film: String,
    val camera: String,
    val size: Int,
    val nextNumber: Int,
    val iso: Int,
    val lastFrameId: String?,
    /** Frames the app has in the roll. */
    val frameCount: Int = 0,
)

/** The app's view of the active roll (lib/quicklog/mirror.dart). */
data class Mirror(
    val roll: RollInfo?,
    val saveLocation: Boolean,
    val shooting: Boolean,
    val next: Next,
    val shutters: List<Step>,
    val lenses: List<LensScale>,
    /** The apertures without a known lens: the app's third-stop scale. */
    val apertures: List<Step> = emptyList(),
)

/** A queue entry for the app to apply (lib/quicklog/queue.dart). */
sealed interface Op { val id: String }

data class Add(
    override val id: String,
    val rollId: String,
    val takenAtMs: Long,
    val utcOffsetMinutes: Int,
    val iso: Int,
    val settings: Next,
) : Op

data class Fix(override val id: String, val lat: Double, val lon: Double, val accuracy: Float?) : Op

data class Remove(override val id: String) : Op

/** How a quick log gets its location. */
enum class Locate { NONE, DIRECT, SERVICE }

/** Widget stepper changes, valid while the roll's last frame is still [afterFrameId]. */
data class Override(val rollId: String, val afterFrameId: String?, val next: Next)

/** Quick-log rules without the Android framework (unit-tested). */
object QuickLogCore {
    /** The adds not undone later in [ops]. */
    fun pendingAdds(ops: List<Op>): List<Add> {
        val removed = ops.filterIsInstance<Remove>().map { it.id }.toSet()
        return ops.filterIsInstance<Add>().filter { it.id !in removed }
    }

    /**
     * The roll's adds the app has not saved yet. The app writes the mirror before it acks the
     * queue, so adds up to the mirror's last frame may still be queued: they are already counted.
     */
    private fun addsOf(m: Mirror, ops: List<Op>): List<Add> {
        val roll = m.roll ?: return emptyList()
        val adds = ops.filterIsInstance<Add>()
        val saved = adds.indexOfFirst { it.id == roll.lastFrameId }
        val unsaved = adds.drop(saved + 1).map { it.id }.toSet()
        return pendingAdds(ops).filter { it.rollId == roll.id && it.id in unsaved }
    }

    /** Whether [ops] undo the roll's last frame that the app already has. */
    private fun undidStored(m: Mirror, ops: List<Op>): Boolean {
        val last = m.roll?.lastFrameId ?: return false
        return ops.any { it is Remove && it.id == last }
    }

    /** For display: the app numbers frames when it applies the queue. */
    fun nextNumber(m: Mirror, ops: List<Op>): Int? {
        val roll = m.roll ?: return null
        return roll.nextNumber + addsOf(m, ops).size - if (undidStored(m, ops)) 1 else 0
    }

    /** Frames logged in the roll, the queued ones included. */
    fun loggedCount(m: Mirror, ops: List<Op>): Int? {
        val roll = m.roll ?: return null
        return roll.frameCount + addsOf(m, ops).size - if (undidStored(m, ops)) 1 else 0
    }

    /** Null when the last stored frame was undone (the one before it is unknown here). */
    fun lastFrameId(m: Mirror, ops: List<Op>): String? =
        addsOf(m, ops).lastOrNull()?.id ?: m.roll?.lastFrameId?.takeUnless { undidStored(m, ops) }

    /**
     * Location only with Save location on and a permission. Outside a visible Grain screen
     * (notification, widget, tile) Android refuses "while using the app" location, so it goes
     * through [FixService], a foreground service the tap starts.
     */
    fun locate(saveLocation: Boolean, granted: Boolean, visible: Boolean): Locate = when {
        !saveLocation || !granted -> Locate.NONE
        visible -> Locate.DIRECT
        else -> Locate.SERVICE
    }

    fun effectiveNext(m: Mirror, ops: List<Op>, o: Override?): Next {
        val roll = m.roll
        if (o != null && roll != null && o.rollId == roll.id && o.afterFrameId == lastFrameId(m, ops)) return o.next
        return addsOf(m, ops).lastOrNull()?.settings ?: m.next
    }

    fun canUndo(m: Mirror, ops: List<Op>, lastQuickId: String?): Boolean =
        lastQuickId != null && lastQuickId == lastFrameId(m, ops)

    fun stepAperture(m: Mirror, n: Next, dir: Int): Next {
        val steps = lensOf(m, n)?.apertures ?: m.apertures
        val s = step(steps, n.aperture, dir) ?: return n
        return n.copy(aperture = s.value, apertureLabel = s.label)
    }

    fun stepShutter(m: Mirror, n: Next, dir: Int): Next {
        val s = step(m.shutters, n.seconds, dir) ?: return n
        return n.copy(shutter = s.label, seconds = s.value)
    }

    /** The lens after the current one in the mirror's list, wrapping; the aperture snaps into its range. */
    fun cycleLens(m: Mirror, n: Next): Next {
        if (m.lenses.isEmpty()) return n
        val i = m.lenses.indexOfFirst { it.id == n.lensId }
        val l = m.lenses[(i + 1) % m.lenses.size]
        val a = n.aperture?.let { nearest(l.apertures, it) }
        return n.copy(
            lensId = l.id,
            lensMake = l.make,
            lensName = l.name,
            focal = l.focal,
            aperture = a?.value ?: n.aperture,
            apertureLabel = a?.label ?: n.apertureLabel,
        )
    }

    fun frameLabel(n: Int): String = if (n == -1) "00" else n.toString()

    private fun lensOf(m: Mirror, n: Next): LensScale? = m.lenses.firstOrNull { it.id == n.lensId }

    /** One step from [current] in [steps], clamped; an empty value lands on the middle. */
    private fun step(steps: List<Step>, current: Double?, dir: Int): Step? {
        if (steps.isEmpty()) return null
        if (current == null) return steps[steps.size / 2]
        val i = steps.indexOf(nearest(steps, current))
        return steps[(i + dir).coerceIn(0, steps.size - 1)]
    }

    private fun nearest(steps: List<Step>, v: Double): Step? =
        steps.minByOrNull { kotlin.math.abs(kotlin.math.ln(it.value / v)) }
}
