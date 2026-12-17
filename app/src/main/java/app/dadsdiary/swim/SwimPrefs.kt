package app.dadsdiary.swim

import androidx.core.content.edit
import android.content.Context

/** Remembers how Dad last entered a swim, so the dialog opens the same way. */
class SwimPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("swim", Context.MODE_PRIVATE)

    var unit: SwimUnit
        get() = SwimUnit.entries.getOrElse(prefs.getInt("unit", 0)) { SwimUnit.Metres }
        set(value) = prefs.edit { putInt("unit", value.ordinal) }

    var poolMetres: Int
        get() = prefs.getInt("pool", 25)
        set(value) = prefs.edit { putInt("pool", value) }

    /** Swim goals in metres; 0 is stored for "no goal". */
    var goals: SwimGoals
        get() = SwimGoals(
            week = prefs.getInt("goal_week", 0).takeIf { it > 0 },
            month = prefs.getInt("goal_month", 0).takeIf { it > 0 },
            year = prefs.getInt("goal_year", 0).takeIf { it > 0 },
        )
        set(value) = prefs.edit {
            putInt("goal_week", value.week ?: 0).putInt("goal_month", value.month ?: 0).putInt("goal_year", value.year ?: 0)
        }
}
