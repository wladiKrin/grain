package io.github.wladikrin.grain.quicklog

import android.content.Context

/** Redraws everything that shows the quick-log state: notification, widgets and tile. */
object Surfaces {
    private val refreshers = mutableListOf<(Context) -> Unit>()

    fun refresh(context: Context) {
        val app = context.applicationContext
        refreshers.forEach { it(app) }
    }
}
