package com.numbernudge

import android.content.Context
import android.content.SharedPreferences
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

class Prefs(context: Context) {

    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("number_nudge", Context.MODE_PRIVATE)

    // ---- settings ----
    var enabled by bool("enabled", false)
    var startHour by int("start_hour", 9)
    var endHour by int("end_hour", 22)
    var intervalMin by int("interval_min", 60)
    var digits2 by bool("digits2", true)
    var digits3 by bool("digits3", true)
    var digits4 by bool("digits4", true)
    var allowAdd by bool("op_add", true)
    var allowSub by bool("op_sub", true)
    var maxTerms by int("max_terms", 3)
    var tolerancePct by int("tolerance_pct", 10)
    var nextAt by long("next_at", 0L)

    // ---- stats ----
    var answered by int("answered", 0)
    var correct by int("correct", 0)
    var exact by int("exact", 0)
    var skipped by int("skipped", 0)
    var streak by int("streak", 0)
    var bestStreak by int("best_streak", 0)
    var history by string("history", "")

    fun questionConfig() = QuestionConfig(
        digitSizes = buildList {
            if (digits2) add(2)
            if (digits3) add(3)
            if (digits4) add(4)
        },
        allowAdd = allowAdd,
        allowSub = allowSub,
        maxTerms = maxTerms,
    )

    fun addHistory(line: String) {
        history = (listOf(line) + history.lines().filter { it.isNotBlank() }).take(30).joinToString("\n")
    }

    fun resetStats() {
        sp.edit()
            .remove("answered").remove("correct").remove("exact").remove("skipped")
            .remove("streak").remove("best_streak").remove("history")
            .apply()
    }

    private fun bool(key: String, def: Boolean) = object : ReadWriteProperty<Any?, Boolean> {
        override fun getValue(thisRef: Any?, property: KProperty<*>) = sp.getBoolean(key, def)
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) =
            sp.edit().putBoolean(key, value).apply()
    }

    private fun int(key: String, def: Int) = object : ReadWriteProperty<Any?, Int> {
        override fun getValue(thisRef: Any?, property: KProperty<*>) = sp.getInt(key, def)
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) =
            sp.edit().putInt(key, value).apply()
    }

    private fun long(key: String, def: Long) = object : ReadWriteProperty<Any?, Long> {
        override fun getValue(thisRef: Any?, property: KProperty<*>) = sp.getLong(key, def)
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Long) =
            sp.edit().putLong(key, value).apply()
    }

    private fun string(key: String, def: String) = object : ReadWriteProperty<Any?, String> {
        override fun getValue(thisRef: Any?, property: KProperty<*>) = sp.getString(key, def) ?: def
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: String) =
            sp.edit().putString(key, value).apply()
    }
}
