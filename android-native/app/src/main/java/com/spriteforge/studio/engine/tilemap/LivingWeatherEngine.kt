package com.spriteforge.studio.engine.tilemap

/**
 * Engine #4: Living Interactive Turf & Weather Engine
 * Provides real-time pixel weather modes and wind-swaying / hero-reactive turf metadata.
 */
enum class LivingWeatherMode(val label: String) {
    NONE("Clear"),
    FIREFLIES("Fireflies"),
    RAIN_SPLASH("Rain"),
    SNOW_DRIFT("Snow"),
    EMBER_ASH("Embers")
}

object LivingWeatherEngine {
    /**
     * Returns true if a tile ID looks like grassy/foliage terrain that should sprout swaying blades
     * and bend physically when the player walks or slashes over it.
     */
    fun isFoliageTileId(tileId: String?): Boolean {
        if (tileId == null) return false
        val low = tileId.lowercase()
        return low.contains("grass") || low.contains("turf") || low.contains("moss") ||
            low.contains("forest") || low.contains("bush") || low.contains("leaf")
    }

    fun isWaterTileId(tileId: String?): Boolean {
        if (tileId == null) return false
        val low = tileId.lowercase()
        return low.contains("water") || low.contains("river") || low.contains("pond") || low.contains("lava")
    }
}
