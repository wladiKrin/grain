package io.github.wladikrin.grain.quicklog

/** The words the notification, widgets and tile show (no Android framework; unit-tested). */
object QuickLogText {
    /** "f/8 · 1/125 · 105mm"; the parts that are set. */
    fun settings(n: Next): String {
        val parts = listOfNotNull(n.apertureLabel, n.shutter, n.focal?.let { "${num(it)}mm" })
        return if (parts.isEmpty()) "No settings yet" else parts.joinToString(" · ")
    }

    /** [last]: the last quick-logged frame and its time of day, while it can be undone. */
    fun title(roll: RollInfo, next: String, last: Pair<QuickLogStore.Last, String>?): String =
        if (last != null) {
            "Frame ${last.first.label} logged ${last.second}"
        } else {
            "Roll ${roll.number} · next ${count(roll, next)}"
        }

    fun text(roll: RollInfo, next: String, n: Next, last: Pair<QuickLogStore.Last, String>?): String =
        if (last != null) "Next ${count(roll, next)} · ${settings(n)}" else settings(n)

    /** Film and camera: kept off the lock screen. */
    fun details(roll: RollInfo): String = "${roll.film} · ${roll.camera}"

    fun count(roll: RollInfo, next: String): String = "$next/${roll.size}"

    fun rollTitle(roll: RollInfo): String = "Roll ${roll.number} · ${roll.film}"

    /** The large widget's count: frames logged so far. */
    fun loggedCount(roll: RollInfo, logged: Int): String = "$logged/${roll.size}"

    /** The tall widget's extra line: the ISO the roll is exposed at and the frames left. */
    fun info(roll: RollInfo, logged: Int): String {
        val left = roll.size - logged
        return "ISO ${roll.iso} · " + if (left > 0) "$left left" else "roll full"
    }

    /** The tile's subtitle. */
    fun compactTitle(roll: RollInfo, next: String): String = "Roll ${roll.number} · next $next"

    /** The small widget's second line. */
    fun nextLine(roll: RollInfo, next: String, n: Next): String = "next ${count(roll, next)} · ${settings(n)}"

    fun logButton(next: String): String = "Log frame $next"

    /** The one-cell widget: Log and the next frame. */
    fun tinyLog(next: String): String = "Log $next"

    /** The widget's line under Log: the last quick log, or where the settings come from. */
    fun status(roll: RollInfo, last: Pair<QuickLogStore.Last, String>?): String = when {
        last != null -> "Frame ${last.first.label} logged ${last.second}"
        roll.lastFrameId != null -> "Same as the last frame"
        else -> "First frame of the roll"
    }

    private fun num(v: Double): String = if (v == Math.rint(v)) v.toLong().toString() else v.toString()
}
