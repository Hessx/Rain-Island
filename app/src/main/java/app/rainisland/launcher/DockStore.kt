package app.rainisland.launcher

import android.content.Context

/**
 * Remembers the dock on this phone only. Five short keys do not need a
 * database. The file stays in app-private storage and is never committed.
 */
class DockStore(context: Context) {
    private val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    fun read(): List<String> {
        return prefs.getString(KEY_PINS, "").orEmpty()
            .split(SEPARATOR)
            .filter { it.isNotBlank() }
    }

    fun write(keys: List<String>) {
        prefs.edit().putString(KEY_PINS, keys.joinToString(SEPARATOR)).apply()
    }

    private companion object {
        const val FILE_NAME = "dock"
        const val KEY_PINS = "pins"
        const val SEPARATOR = "\n"
    }
}
