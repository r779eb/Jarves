package com.jarvis.app

import android.content.Context
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NotesManager {

    private const val PREFS = "jarvis_notes_prefs"
    private const val KEY_NOTES = "notes_json"

    fun addNote(context: Context, noteText: String): String {
        val clean = noteText.trim()
        if (clean.isEmpty()) return "Qanday qaydni saqlay?"

        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val entry = "$time — $clean"

        val arr = loadArray(context)
        arr.put(entry)
        saveArray(context, arr)
        return "Eslab qoldim: $clean"
    }

    fun readNotes(context: Context): String {
        val arr = loadArray(context)
        if (arr.length() == 0) {
            return "Saqlangan qaydlar yo'q"
        }
        val items = mutableListOf<String>()
        val start = if (arr.length() > 5) arr.length() - 5 else 0
        for (i in start until arr.length()) {
            items.add("${i - start + 1}. ${arr.optString(i)}")
        }
        return items.joinToString(". ")
    }

    fun clearNotes(context: Context): String {
        saveArray(context, JSONArray())
        return "Barcha qaydlar tozalandi"
    }

    private fun loadArray(context: Context): JSONArray {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_NOTES, "[]") ?: "[]"
        return try {
            JSONArray(raw)
        } catch (_: Throwable) {
            JSONArray()
        }
    }

    private fun saveArray(context: Context, arr: JSONArray) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NOTES, arr.toString())
            .apply()
    }
}
