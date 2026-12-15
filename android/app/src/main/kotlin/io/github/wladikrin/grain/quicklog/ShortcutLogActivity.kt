package io.github.wladikrin.grain.quicklog

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import io.github.wladikrin.grain.MainActivity
import io.github.wladikrin.grain.R

/** The "Log frame" app shortcut: logs, says so in a toast and closes, without showing the app. */
class ShortcutLogActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val label = QuickLogger.log(this, locked = false)
        if (label == null) {
            Toast.makeText(this, R.string.ql_no_roll, Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } else {
            Toast.makeText(this, "Frame $label logged", Toast.LENGTH_SHORT).show()
        }
        finish()
    }
}
