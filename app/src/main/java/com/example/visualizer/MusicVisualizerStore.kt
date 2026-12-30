package com.example.visualizer

import android.content.Context

/**
 * Local SharedPreferences store persisting AutoDeck Music Visualizer Studio settings.
 */
class MusicVisualizerStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadConfig(): MusicVisualizerConfig {
        return MusicVisualizerCodec.decode(prefs.getString(KEY_CONFIG_JSON, null))
    }

    fun saveConfig(config: MusicVisualizerConfig) {
        prefs.edit()
            .putString(KEY_CONFIG_JSON, MusicVisualizerCodec.encode(config))
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "autodeck_music_visualizer_prefs"
        private const val KEY_CONFIG_JSON = "visualizer_config_json"
    }
}
