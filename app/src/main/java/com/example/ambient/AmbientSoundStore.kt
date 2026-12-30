package com.example.ambient

import android.content.Context

class AmbientSoundStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AmbientStudioConfig {
        return AmbientStudioCodec.decode(prefs.getString(KEY_CONFIG_JSON, null))
    }

    fun save(config: AmbientStudioConfig) {
        prefs.edit()
            .putString(KEY_CONFIG_JSON, AmbientStudioCodec.encode(config))
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "autodeck_ambient_sound_prefs"
        private const val KEY_CONFIG_JSON = "ambient_sound_config_json"
    }
}
