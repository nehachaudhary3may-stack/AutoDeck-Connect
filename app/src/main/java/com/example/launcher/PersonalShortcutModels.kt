package com.example.launcher

import org.json.JSONArray
import org.json.JSONObject

enum class ShortcutIconKey(val key: String, val label: String) {
    DEFAULT_APP("default_app", "App Icon"),
    NAVIGATION("navigation", "Navigation"),
    MUSIC("music", "Music"),
    PHONE("phone", "Phone"),
    CAR("car", "Vehicle"),
    VIDEO("video", "Video"),
    STAR("star", "Star"),
    BOLT("bolt", "Quick"),
    WORK("work", "Work"),
    SHOPPING("shopping", "Media"),
    SETTINGS("settings", "Tools"),
    SPARK("spark", "Voice");

    companion object {
        fun fromKey(key: String?): ShortcutIconKey =
            entries.firstOrNull { it.key == key } ?: DEFAULT_APP
    }
}

data class PersonalAppShortcut(
    val packageName: String,
    val customName: String = "",
    val iconKey: ShortcutIconKey = ShortcutIconKey.DEFAULT_APP
) {
    fun resolvedLabel(defaultAppLabel: String): String =
        customName.trim().ifBlank { defaultAppLabel }
}

object PersonalShortcutStorageCodec {

    fun encodeShortcuts(shortcuts: List<PersonalAppShortcut>): String {
        val arr = JSONArray()
        shortcuts.forEach { shortcut ->
            if (shortcut.packageName.isNotBlank()) {
                val obj = JSONObject()
                obj.put("pkg", shortcut.packageName)
                obj.put("name", shortcut.customName.trim().take(40))
                obj.put("icon", shortcut.iconKey.key)
                arr.put(obj)
            }
        }
        return arr.toString()
    }

    fun decodeShortcuts(rawJson: String?): List<PersonalAppShortcut> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                val seen = HashSet<String>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val pkg = obj.optString("pkg").trim()
                    if (pkg.isNotEmpty() && seen.add(pkg)) {
                        add(
                            PersonalAppShortcut(
                                packageName = pkg,
                                customName = obj.optString("name").trim().take(40),
                                iconKey = ShortcutIconKey.fromKey(obj.optString("icon"))
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeLaunchCounts(counts: Map<String, Int>): String {
        val obj = JSONObject()
        counts.entries
            .sortedByDescending { it.value }
            .take(60)
            .forEach { (pkg, count) ->
                if (pkg.isNotBlank() && count > 0) {
                    obj.put(pkg, count)
                }
            }
        return obj.toString()
    }

    fun decodeLaunchCounts(rawJson: String?): Map<String, Int> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(rawJson)
            val result = LinkedHashMap<String, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val pkg = keys.next()
                val count = obj.optInt(pkg, 0)
                if (pkg.isNotBlank() && count > 0) {
                    result[pkg] = count
                }
            }
            result
        }.getOrDefault(emptyMap())
    }
}
