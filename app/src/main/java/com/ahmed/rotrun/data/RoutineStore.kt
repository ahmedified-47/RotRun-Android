package com.ahmed.rotrun.data

import android.content.Context
import com.ahmed.rotrun.logic.RotRoutine
import com.ahmed.rotrun.logic.RotRoutineRepeat
import org.json.JSONArray
import org.json.JSONObject

object RoutineStore {
    private const val PREFS = "rotrun.routines"
    private const val KEY = "routines"

    fun load(context: Context): List<RotRoutine> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val row = array.optJSONObject(index) ?: continue
                val id = row.optString("id")
                if (id.isBlank()) continue
                val days = row.optJSONArray("weekdays")
                add(
                    RotRoutine(
                        id = id,
                        title = row.optString("title"),
                        message = row.optString("message"),
                        hour = row.optInt("hour", 20),
                        minute = row.optInt("minute", 0),
                        repeatKind = RotRoutineRepeat.fromWire(row.optString("repeat")),
                        weekdays = buildList {
                            if (days != null) for (i in 0 until days.length()) add(days.optInt(i))
                        },
                        onceDay = row.optString("onceDay").ifBlank { null },
                        enabled = row.optBoolean("enabled", true),
                    ),
                )
            }
        }
    }

    fun save(context: Context, routines: List<RotRoutine>) {
        val array = JSONArray()
        routines.forEach { routine ->
            array.put(
                JSONObject()
                    .put("id", routine.id)
                    .put("title", routine.title)
                    .put("message", routine.message)
                    .put("hour", routine.hour)
                    .put("minute", routine.minute)
                    .put("repeat", routine.repeatKind.wire)
                    .put("weekdays", JSONArray(routine.weekdays))
                    .put("onceDay", routine.onceDay ?: "")
                    .put("enabled", routine.enabled),
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, array.toString()).apply()
    }

    fun upsert(context: Context, routine: RotRoutine) {
        val next = load(context).filterNot { it.id == routine.id } + routine
        save(context, next)
    }

    fun delete(context: Context, id: String) {
        save(context, load(context).filterNot { it.id == id })
    }
}
