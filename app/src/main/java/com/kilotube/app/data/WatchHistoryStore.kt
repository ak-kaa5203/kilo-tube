package com.kilotube.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight local persistence for:
 * 1. Video resume playback positions (capped at 200 recent videos)
 * 2. Local search query history (capped at 20 recent queries)
 */
object WatchHistoryStore {
    private const val PREFS_NAME = "kilotube_history_prefs"
    private const val KEY_POSITIONS = "resume_positions_json"
    private const val KEY_SEARCHES = "search_history_json"
    private const val MAX_POSITIONS = 200
    private const val MAX_SEARCHES = 20

    private lateinit var appContext: Context
    private val positionMap = LinkedHashMap<String, Long>()
    private val _searchHistory = MutableStateFlow<List<String>>(emptyList())
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

    fun init(context: Context) {
        appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        runCatching {
            val rawPos = prefs.getString(KEY_POSITIONS, null)
            if (!rawPos.isNullOrBlank()) {
                val obj = JSONObject(rawPos)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optLong(k, 0L)
                    if (v > 0L) positionMap[k] = v
                }
            }
        }
        runCatching {
            val rawSearch = prefs.getString(KEY_SEARCHES, null)
            if (!rawSearch.isNullOrBlank()) {
                val arr = JSONArray(rawSearch)
                val list = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf { it.isNotBlank() }?.let { list.add(it) }
                }
                _searchHistory.value = list
            }
        }
    }

    @Synchronized
    fun getResumePositionMs(videoId: String?): Long {
        if (videoId.isNullOrBlank()) return 0L
        return positionMap[videoId] ?: 0L
    }

    @Synchronized
    fun savePosition(videoId: String?, positionMs: Long, durationMs: Long) {
        if (videoId.isNullOrBlank() || durationMs <= 0L) return
        val nearStart = positionMs < 5_000L
        val nearEnd = positionMs > (durationMs * 0.94).toLong()
        if (nearStart || nearEnd) {
            if (positionMap.remove(videoId) != null) persistPositions()
            return
        }
        positionMap.remove(videoId)
        positionMap[videoId] = positionMs
        while (positionMap.size > MAX_POSITIONS) {
            val firstKey = positionMap.keys.firstOrNull() ?: break
            positionMap.remove(firstKey)
        }
        persistPositions()
    }

    private fun persistPositions() {
        if (!::appContext.isInitialized) return
        val obj = JSONObject()
        positionMap.forEach { (k, v) -> obj.put(k, v) }
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_POSITIONS, obj.toString()).apply()
    }

    fun addSearchQuery(rawQuery: String) {
        val q = rawQuery.trim()
        if (q.isEmpty()) return
        val next = (listOf(q) + _searchHistory.value.filterNot { it.equals(q, ignoreCase = true) })
            .take(MAX_SEARCHES)
        _searchHistory.value = next
        persistSearches(next)
    }

    fun removeSearchQuery(query: String) {
        val next = _searchHistory.value.filterNot { it.equals(query, ignoreCase = true) }
        _searchHistory.value = next
        persistSearches(next)
    }

    fun clearSearchHistory() {
        _searchHistory.value = emptyList()
        persistSearches(emptyList())
    }

    private fun persistSearches(list: List<String>) {
        if (!::appContext.isInitialized) return
        val arr = JSONArray(list)
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_SEARCHES, arr.toString()).apply()
    }
}
