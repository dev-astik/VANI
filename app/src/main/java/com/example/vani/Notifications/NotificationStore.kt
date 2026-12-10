package com.example.vani.notifications
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject

/** Single source of truth. The UI observes it, and it is saved to disk. */
object NotificationStore {

    private const val PREFS = "vani_notifications"
    private const val KEY = "items"
    private const val MAX_ITEMS = 100

    private var prefs: SharedPreferences? = null
    private val _items = mutableStateListOf<AppNotification>()

    val items: List<AppNotification> get() = _items
    val unreadCount: Int get() = _items.count { !it.read }

    /** Safe to call many times. */
    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        load()
    }

    @Synchronized
    fun add(type: NotificationType, title: String, message: String): Long {
        var id = System.currentTimeMillis()
        while (_items.any { it.id == id }) id++

        _items.add(0, AppNotification(id, title, message, System.currentTimeMillis(), type))

        while (_items.size > MAX_ITEMS) _items.removeAt(_items.lastIndex)

        save()
        return id
    }

    @Synchronized
    fun markRead(id: Long) {
        val i = _items.indexOfFirst { it.id == id }
        if (i >= 0 && !_items[i].read) {
            _items[i] = _items[i].copy(read = true)
            save()
        }
    }

    @Synchronized
    fun markAllRead() {
        _items.indices.forEach { i ->
            if (!_items[i].read) _items[i] = _items[i].copy(read = true)
        }
        save()
    }

    @Synchronized
    fun clearAll() {
        _items.clear()
        save()
    }

    private fun save() {
        val array = JSONArray()
        _items.forEach {
            array.put(
                JSONObject()
                    .put("id", it.id)
                    .put("title", it.title)
                    .put("message", it.message)
                    .put("time", it.timestamp)
                    .put("type", it.type.name)
                    .put("read", it.read)
            )
        }
        prefs?.edit()?.putString(KEY, array.toString())?.apply()
    }

    private fun load() {
        val raw = prefs?.getString(KEY, null) ?: return
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                _items.add(
                    AppNotification(
                        id = o.getLong("id"),
                        title = o.getString("title"),
                        message = o.getString("message"),
                        timestamp = o.getLong("time"),
                        type = runCatching {
                            NotificationType.valueOf(o.getString("type"))
                        }.getOrDefault(NotificationType.Alert),
                        read = o.optBoolean("read")
                    )
                )
            }
        } catch (_: Exception) {
            // Corrupt data: start clean.
        }
    }
}