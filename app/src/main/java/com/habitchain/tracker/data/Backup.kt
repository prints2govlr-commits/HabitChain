package com.habitchain.tracker.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime

/**
 * Full backup of every habit and every day, as one readable JSON file.
 * The same file restores everything after a reinstall or on a new phone.
 */
object Backup {

    private const val FORMAT = "habitchain-backup"
    private const val VERSION = 1

    data class Contents(
        val habits: List<Habit>,
        val entries: List<Entry>,
        val exportedAt: String,
    )

    fun toJson(habits: List<Habit>, entries: List<Entry>): String {
        val hs = JSONArray()
        habits.forEach { h ->
            hs.put(JSONObject().apply {
                put("id", h.id)
                put("name", h.name)
                put("color", h.color)
                put("goalType", h.goalType)
                put("targetDays", h.targetDays)
                putOpt("personName", h.personName)
                put("startEpochDay", h.startEpochDay)
                putOpt("reflectionPrompt", h.reflectionPrompt)
                putOpt("stage1Label", h.stage1Label)
                putOpt("stage2Label", h.stage2Label)
                putOpt("stage3Label", h.stage3Label)
                put("reminderEnabled", h.reminderEnabled)
                put("reminderMinutes", h.reminderMinutes)
                put("archived", h.archived)
                put("sortOrder", h.sortOrder)
            })
        }
        val es = JSONArray()
        entries.forEach { e ->
            es.put(JSONObject().apply {
                put("habitId", e.habitId)
                put("day", e.epochDay)
                put("stage", e.stage)
                putOpt("note", e.note)
            })
        }
        return JSONObject().apply {
            put("format", FORMAT)
            put("version", VERSION)
            put("exportedAt", LocalDateTime.now().withNano(0).toString())
            put("habits", hs)
            put("entries", es)
        }.toString(2)
    }

    private fun JSONObject.str(key: String): String? =
        if (has(key) && !isNull(key)) getString(key).takeIf { it.isNotBlank() } else null

    /** Reads a backup file. Throws IllegalArgumentException with a readable message if it isn't one. */
    fun parse(text: String): Contents {
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw IllegalArgumentException("This file isn't a HabitChain backup.")
        }
        require(root.optString("format") == FORMAT) { "This file isn't a HabitChain backup." }
        require(root.optInt("version", 0) <= VERSION) {
            "This backup was made by a newer version of HabitChain. Update the app first."
        }

        val habits = mutableListOf<Habit>()
        val hs = root.optJSONArray("habits") ?: JSONArray()
        for (i in 0 until hs.length()) {
            val o = hs.getJSONObject(i)
            habits += Habit(
                id = o.getLong("id"),
                name = o.optString("name", "Habit").take(80),
                color = o.optInt("color", 0xFF4169E1.toInt()),
                goalType = o.str("goalType")?.takeIf { g -> GoalType.entries.any { it.name == g } }
                    ?: GoalType.CONTINUOUS.name,
                targetDays = o.optInt("targetDays", 0).coerceIn(0, 3650),
                personName = o.str("personName"),
                startEpochDay = o.getLong("startEpochDay"),
                reflectionPrompt = o.str("reflectionPrompt"),
                stage1Label = o.str("stage1Label"),
                stage2Label = o.str("stage2Label"),
                stage3Label = o.str("stage3Label"),
                reminderEnabled = o.optBoolean("reminderEnabled", false),
                reminderMinutes = o.optInt("reminderMinutes", 20 * 60).coerceIn(0, 24 * 60 - 1),
                archived = o.optBoolean("archived", false),
                sortOrder = o.optInt("sortOrder", i),
            )
        }
        val ids = habits.map { it.id }.toSet()
        require(ids.size == habits.size) { "This backup file is damaged (duplicate habits)." }

        val entries = mutableListOf<Entry>()
        val es = root.optJSONArray("entries") ?: JSONArray()
        for (i in 0 until es.length()) {
            val o = es.getJSONObject(i)
            val habitId = o.getLong("habitId")
            if (habitId !in ids) continue
            entries += Entry(
                habitId = habitId,
                epochDay = o.getLong("day"),
                stage = o.optInt("stage", 0).coerceIn(0, 3),
                note = o.str("note"),
            )
        }
        return Contents(habits, entries, root.optString("exportedAt", ""))
    }
}
