package app.dadsdiary.swim

import android.content.Context

/** Remembers how Dad last entered a swim, so the dialog opens the same way. */
class SwimPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("swim", Context.MODE_PRIVATE)

    var unit: SwimUnit
        get() = SwimUnit.entries.getOrElse(prefs.getInt("unit", 0)) { SwimUnit.Metres }
        set(value) = prefs.edit().putInt("unit", value.ordinal).apply()

    var poolMetres: Int
        get() = prefs.getInt("pool", 25)
        set(value) = prefs.edit().putInt("pool", value).apply()
}
