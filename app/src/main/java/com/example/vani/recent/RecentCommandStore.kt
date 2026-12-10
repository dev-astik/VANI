package com.example.vani.recent

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import org.json.JSONArray
import org.json.JSONObject

/** One spoken command, saved so the Home screen can show it under "Recent Commands". */
data class RecentEntry(
    val text: String,
    val timestamp: Long,
)

/**
 * Keeps the last few spoken commands on the phone.
 * Call init() once in MainActivity, then add() whenever a command finishes.
 * The list is Compose state, so the Home screen updates by itself.
 */
object RecentCommandStore {

    private const val PREFS = "vani_recent_commands"
    private const val KEY = "items"
    private const val MAX_ITEMS = 10

    private var appContext: Context? = null

    val items: SnapshotStateList<RecentEntry> = mutableStateListOf()

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        items.clear()
        items.addAll(load())
    }

    fun add(context: Context, text: String) {
        if (appContext == null) init(context)
        val clean = text.trim().replaceFirstChar { it.uppercase() }
        if (clean.isBlank()) return

        // Move a repeated command to the top instead of listing it twice
        items.removeAll { it.text.equals(clean, ignoreCase = true) }
        items.add(0, RecentEntry(clean, System.currentTimeMillis()))
        while (items.size > MAX_ITEMS) items.removeAt(items.lastIndex)
        save()
    }

    fun clear() {
        items.clear()
        save()
    }

    private fun load(): List<RecentEntry> {
        val raw = appContext
            ?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            ?.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { i ->
                val obj = array.getJSONObject(i)
                RecentEntry(obj.getString("text"), obj.getLong("time"))
            }
        }.getOrDefault(emptyList())
    }

    private fun save() {
        val array = JSONArray()
        items.forEach { array.put(JSONObject().put("text", it.text).put("time", it.timestamp)) }
        appContext
            ?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY, array.toString())
            ?.apply()
    }
}