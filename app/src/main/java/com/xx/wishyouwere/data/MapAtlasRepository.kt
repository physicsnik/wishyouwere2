package com.xx.wishyouwere.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class AtlasCountryLabel(
    val name: String,
    val lat: Double,
    val lon: Double,
    val minZoom: Float,
)

@Serializable
data class AtlasCityMarker(
    val name: String,
    val lat: Double,
    val lon: Double,
    val cap: Boolean = false,
    val tier: Int = 2,
)

@Serializable
data class MapAtlasData(
    val countries: List<AtlasCountryLabel> = emptyList(),
    val cities: List<AtlasCityMarker> = emptyList(),
)

/**
 * Loads and caches Natural Earth country labels and major world city coordinates
 * from assets/map_atlas_features.json for crisp scale-aware vector rendering on WorldMapCanvas.
 */
object MapAtlasRepository {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cached: MapAtlasData? = null

    fun load(context: Context): MapAtlasData {
        cached?.let { return it }
        val loaded = runCatching {
            val raw = context.assets.open("map_atlas_features.json").bufferedReader().use { it.readText() }
            json.decodeFromString(MapAtlasData.serializer(), raw)
        }.getOrDefault(MapAtlasData())
        cached = loaded
        return loaded
    }

    /**
     * Returns the city markers eligible to render at the given effective globe zoom
     * (`drawWidth / viewportWidth`).
     */
    fun visibleCitiesForZoom(
        cities: List<AtlasCityMarker>,
        effectiveZoom: Float,
    ): List<AtlasCityMarker> {
        val maxTier = when {
            effectiveZoom >= 5.2f -> 3
            effectiveZoom >= 3.0f -> 2
            effectiveZoom >= 1.75f -> 1
            else -> 0
        }
        if (maxTier == 0) return emptyList()
        return cities.filter { it.tier <= maxTier }
    }

    /**
     * Returns country labels eligible to render at the given effective globe zoom.
     */
    fun visibleCountriesForZoom(
        countries: List<AtlasCountryLabel>,
        effectiveZoom: Float,
    ): List<AtlasCountryLabel> {
        if (effectiveZoom < 1.15f) return emptyList()
        return countries.filter { it.minZoom <= effectiveZoom }
    }
}
