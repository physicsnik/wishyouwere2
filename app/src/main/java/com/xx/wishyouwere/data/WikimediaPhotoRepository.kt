package com.xx.wishyouwere.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.media.FaceDetector
import android.text.Html
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

sealed class PhotoLoadResult {
    data class Success(
        val bitmap: Bitmap,
        val meta: WikimediaPhotoMeta,
    ) : PhotoLoadResult()

    data class Failure(
        val message: String,
    ) : PhotoLoadResult()
}

private data class CommonsCandidate(
    val fileTitle: String,
    val imageUrl: String,
    val sourcePageUrl: String,
    val artist: String,
    val license: String,
    val width: Int,
    val height: Int,
    val aspectScore: Float,
    val scenicMatchCount: Int,
    val titleDestinationMatchCount: Int,
    val metadataDestinationMatchCount: Int,
    val countryMatch: Boolean,
    val fromGeoSearch: Boolean,
)

/**
 * Pure, deterministic Wikimedia Commons metadata filter ensuring real photos strictly depict
 * buildings, landmarks, cityscapes, or natural landscapes directly tied to the destination —
 * never people, portraits, crowds, or unrelated everyday objects, signs, animals, or artifacts.
 */
object WikimediaPhotoFilter {

    data class DestinationContext(
        val destinationTokens: Set<String> = emptySet(),
        val countryTokens: Set<String> = emptySet(),
        val allowedCardTokens: Set<String> = emptySet(),
    )

    // Always rejected regardless of card query: people, portraits, crowds, events, maps, graphics, food, plaques
    private val HARD_NON_SCENIC_TOKENS = setOf(
        // Maps, graphics, documents, plaques, signage
        "map", "maps", "locator", "logo", "logos", "flag", "flags", "diagram", "diagrams",
        "chart", "charts", "graph", "plan", "plans", "stamp", "stamps", "seal", "seals",
        "icon", "icons", "signature", "plaque", "plaques", "poster", "posters",
        "banner", "banners", "engraving", "engravings", "manuscript", "manuscripts",
        "screenshot", "screenshots", "blueprint", "postcard", "postcards",
        "coin", "coins", "banknote", "banknotes", "currency", "medal", "medals",
        "ticket", "tickets", "route", "subway", "metro", "wikimedia", "wikipedia",
        "pdf", "drawing", "drawings", "sketch", "sketches", "painting", "paintings",
        "emblem", "crest", "blazon", "signpost", "signposts", "signage", "billboard",
        "billboards", "advertisement", "advert", "tombstone", "headstone", "gravestone",
        "graffiti", "lithograph", "etching", "woodcut", "watercolor", "watercolour",
        "cartoon", "comic", "certificate", "diploma", "newspaper", "magazine",
        // People, portraits, crowds, events, human subjects
        "people", "person", "persons", "portrait", "portraits", "selfie", "selfies",
        "crowd", "crowds", "tourist", "tourists", "visitor", "visitors",
        "pedestrian", "pedestrians", "man", "men", "woman", "women",
        "girl", "girls", "boy", "boys", "child", "children", "kid", "kids",
        "baby", "babies", "toddler", "family", "families", "couple", "couples",
        "bride", "groom", "wedding", "weddings", "politician", "politicians",
        "president", "minister", "mayor", "governor", "ambassador", "senator",
        "actor", "actress", "singer", "singers", "musician", "musicians",
        "dancer", "dancers", "athlete", "athletes", "footballer", "player", "players",
        "soldier", "soldiers", "police", "officer", "officers", "monk", "monks",
        "priest", "priests", "bishop", "pope", "nun", "nuns",
        "protest", "protests", "protester", "protesters", "demonstration", "demonstrations",
        "rally", "parade", "parades", "carnival", "concert", "concerts",
        "ceremony", "conference", "meeting", "speech", "interview", "press",
        "audience", "spectators", "runner", "runners", "marathon",
        "cyclist", "cyclists", "swimmer", "swimmers", "surfer", "surfers",
        "skier", "skiers", "hiker", "hikers", "climber", "climbers",
        "worker", "workers", "vendor", "vendors", "waiter", "chef", "farmer", "farmers",
        "headshot", "smiling", "posing", "human", "humans", "face", "faces",
        "locals", "residents", "student", "students", "graduates", "graduation",
        "passengers", "commuters", "shoppers", "costume", "cosplay", "fashion",
        "funeral", "mugshot", "caricature", "premiere", "selfportrait",
        // Food & drink
        "food", "foods", "dish", "dishes", "meal", "meals", "cuisine", "menu", "menus",
        "espresso", "cappuccino", "dessert", "cake", "pizza", "burger", "sandwich",
        "pasta", "sushi", "ramen", "noodles", "salad", "soup", "cocktail", "beverage",
        "beer", "wine", "bread", "pastry", "chocolate",
    )

    // Unrelated objects, indoor artifacts, vehicles, wildlife, flora close-ups, street furniture & exhibits.
    // Rejected unless the card's own destination name/query explicitly requests that iconic feature
    // (e.g., "tram" for Lisbon/San Francisco, "lion" for Sigiriya Lion Rock, "tomb" for Humayun's Tomb).
    private val UNRELATED_OBJECT_TOKENS = setOf(
        // Museum items, artifacts, indoor exhibits, artworks & small objects
        "artifact", "artifacts", "artefact", "artefacts", "relic", "relics",
        "exhibit", "exhibits", "exhibition", "showcase", "vitrine", "diorama",
        "pottery", "ceramic", "ceramics", "vase", "vases", "bowl", "bowls",
        "urn", "amphora", "sword", "swords", "dagger", "spear", "weapon", "weapons",
        "armor", "armour", "helmet", "helmets", "shield", "shields", "cannon", "gun", "rifle",
        "fossil", "fossils", "skeleton", "skeletons", "skull", "skulls", "mummy", "sarcophagus",
        "sculpture", "sculptures", "statue", "statues", "statuette", "figurine", "bust", "busts",
        "fresco", "frescoes", "tapestry", "mosaic", "mosaics", "altar", "altarpiece", "pulpit",
        "chandelier", "codex", "scroll", "book", "books", "letter", "document", "inscription",
        "inscriptions", "epigraphy", "tablet", "stele", "jewelry", "jewellery", "necklace",
        "bracelet", "earring", "brooch", "gem", "gemstone", "watch", "watches",
        "violin", "piano", "guitar", "drum", "instrument", "instruments",
        "mask", "masks", "doll", "dolls", "toy", "toys", "souvenir", "souvenirs",
        "merchandise", "product", "packaging", "bottle", "bottles", "mug", "mugs", "cup", "cups",
        "furniture", "chair", "chairs", "sofa", "table", "wardrobe", "bench", "benches",
        "doorknob", "knocker", "keyhole", "mailbox", "postbox", "hydrant", "manhole",
        "trash", "vending", "atm", "sign", "signs", "miniature", "miniatures", "replica",
        "tomb", "tombs", "grave", "graves", "cemetery", "coffin", "artwork",
        // Close-up, macro & indoor shots
        "closeup", "macro", "interior", "interiors", "indoor", "indoors", "fragment",
        // Generic vehicles & machinery
        "car", "cars", "automobile", "automobiles", "sedan", "suv", "truck", "trucks", "lorry",
        "van", "vans", "bus", "buses", "taxi", "taxis", "cab", "motorcycle", "motorbike",
        "scooter", "bicycle", "bicycles", "bike", "bikes", "aircraft", "airplane", "aeroplane",
        "plane", "jet", "airliner", "helicopter", "cockpit", "fuselage", "locomotive",
        "wagon", "carriage", "tram", "tramway", "streetcar", "trolley", "train", "trains",
        "ferry", "yacht", "sailboat", "ship", "ships", "boat", "boats", "container",
        "crane", "tractor", "excavator", "ambulance", "firetruck", "machinery",
        "engine", "engines", "tire", "tyre", "wheel", "wheels", "dashboard",
        // Animals, birds, insects & close-up flora/botanical specimens
        "animal", "animals", "wildlife", "fauna", "flora", "zoo", "aquarium",
        "specimen", "specimens", "herbarium", "botanical", "taxonomy", "species", "genus",
        "bird", "birds", "pigeon", "pigeons", "seagull", "seagulls", "duck", "ducks",
        "swan", "eagle", "owl", "parrot", "penguin", "penguins", "flamingo",
        "cat", "cats", "dog", "dogs", "horse", "horses", "cow", "cows", "sheep", "goat",
        "deer", "bear", "lion", "tiger", "elephant", "monkey", "squirrel", "fox", "wolf",
        "giraffe", "kangaroo", "fish", "shark", "whale", "dolphin", "turtle", "frog",
        "lizard", "snake", "insect", "insects", "butterfly", "butterflies", "moth",
        "bee", "wasp", "ant", "beetle", "dragonfly", "spider", "snail", "shell", "shells",
        "flower", "flowers", "wildflower", "wildflowers", "rose", "roses", "tulip", "tulips",
        "orchid", "lily", "sunflower", "daisy", "petal", "petals", "bouquet",
        "leaf", "leaves", "mushroom", "mushrooms", "fungus", "fungi", "lichen", "moss",
        "plant", "plants", "cactus",
    )

    private val HARD_NON_SCENIC_PHRASES = listOf(
        "coat of arms",
        "bus line",
        "road sign",
        "street sign",
        "traffic sign",
        "directional sign",
        "information board",
        "info board",
        "notice board",
        "license plate",
        "number plate",
        "registration plate",
        "manhole cover",
        "drain cover",
        "commemorative plaque",
        "memorial plaque",
        "historical marker",
        "blue plaque",
        "plaque for",
        "plaque at",
        "plaque in",
        "group photo",
        "portrait of",
        "portraits of",
        "self portrait",
        "people of",
        "people in",
        "people at",
        "people on",
        "unidentified people",
        "unidentified men",
        "unidentified women",
        "unidentified person",
        "men of",
        "women of",
        "children of",
        "tourists in",
        "tourists at",
        "human faces",
        "award ceremony",
        "red carpet",
        "press conference",
        "football match",
        "soccer match",
        "sporting events",
        "events in",
        "protests in",
        "festivals in",
        "politicians of",
        "food of",
        "dishes of",
        "cuisine of",
        "drinks of",
        "map of",
        "flag of",
        "logo of",
        "seal of",
        "stamp of",
        "coin of",
        "medal of",
        "painting of",
        "drawing of",
        "engraving of",
        "illustration of",
        "oil painting",
    )

    private val UNRELATED_OBJECT_PHRASES = listOf(
        "close up",
        "detail of",
        "details of",
        "interior of",
        "inside of",
        "inside the",
        "on display",
        "museum collection",
        "objects in",
        "collections of",
        "artifacts in",
        "artefacts in",
        "artifacts from",
        "artefacts from",
        "exhibits in",
        "specimens of",
        "stained glass",
        "shop window",
        "storefront",
        "window of",
        "door of",
        "scale model",
        "model of",
        "pipe organ",
        "flora of",
        "fauna of",
        "birds of",
        "insects of",
        "flowers of",
        "plants of",
        "animals of",
        "cars in",
        "buses in",
        "aircraft at",
        "statue of",
        "bust of",
        "sculpture of",
        "tomb of",
        "grave of",
    )

    // Exterior architectural & natural landscape signals ("museum" intentionally omitted so indoor exhibits don't score as scenic)
    private val BUILDING_AND_LANDSCAPE_TOKENS = setOf(
        // Buildings, monuments, urban architecture
        "architecture", "architectural", "building", "buildings", "cathedral", "church",
        "basilica", "chapel", "temple", "mosque", "pagoda", "palace", "castle",
        "fortress", "fort", "citadel", "tower", "towers", "bridge", "monument",
        "abbey", "monastery", "chateau", "plaza", "square", "street",
        "harbor", "harbour", "port", "lighthouse", "opera", "library",
        "university", "ruins", "amphitheatre", "amphitheater", "colosseum", "acropolis",
        "dome", "domes", "spire", "spires", "facade", "courtyard", "exterior",
        "pavilion", "shrine", "sanctuary", "villa", "mansion", "skyscraper", "skyscrapers",
        "skyline", "cityscape", "townscape", "waterfront", "canal", "canals",
        "promenade", "quay", "pier", "arch", "gate", "ramparts", "bazaar",
        "medina", "kasbah", "souk", "minaret", "belfry", "clocktower", "viaduct",
        "aqueduct", "pyramid", "pyramids", "stupa", "alcazar", "duomo",
        "palazzo", "rathaus", "houses", "rooftops", "village", "town", "historic",
        // Natural landscapes & scenic views
        "landscape", "landscapes", "panorama", "panoramic", "view", "views", "vista",
        "scenery", "scenic", "mountain", "mountains", "peak", "peaks", "volcano",
        "valley", "canyon", "gorge", "cliff", "cliffs", "coast", "coastline",
        "beach", "bay", "island", "islands", "lagoon", "fjord", "lake", "river",
        "waterfall", "waterfalls", "falls", "glacier", "desert", "dunes", "oasis",
        "forest", "rainforest", "park", "garden", "gardens", "hill", "hills",
        "ridge", "plateau", "terrace", "terraces", "reef", "cove", "peninsula",
        "caldera", "summit", "alps", "sunrise", "sunset", "aerial", "overlook",
        "seascape", "nature", "rock", "rocks", "archipelago", "strait", "shore",
    )

    private val TINY_STOPWORDS = setOf(
        "the", "and", "for", "with", "from", "del", "des", "les", "las", "los",
        "van", "von", "der", "den", "sur", "san", "santa", "saint", "sao",
    )

    // Generic visual/geographic descriptors excluded from primary destination identity tokens
    private val GENERIC_PLACE_STOPWORDS = TINY_STOPWORDS + setOf(
        "city", "town", "village", "old", "new", "great", "big", "little", "royal",
        "national", "united", "states", "kingdom", "republic", "north", "south",
        "east", "west", "central", "upper", "lower", "point", "place", "landmark",
        "view", "views", "panorama", "panoramic", "skyline", "cityscape", "landscape",
        "sunset", "sunrise", "evening", "night", "morning", "winter", "summer", "autumn",
        "spring", "snow", "water", "yellow", "blue", "red", "white", "green", "pink",
        "golden", "colorful", "historic", "ancient", "modern", "hanging", "cloud",
        "limestone", "wooden", "stone", "peace", "street", "road", "square", "market",
        "bridge", "tower", "castle", "palace", "cathedral", "church", "mosque", "temple",
        "pagoda", "shrine", "monastery", "abbey", "fort", "fortress", "ruins", "wall",
        "gate", "arch", "lighthouse", "monument", "memorial", "museum", "harbor", "harbour",
        "port", "bay", "lagoon", "beach", "coast", "coastline", "island", "islands",
        "mountain", "mountains", "peak", "valley", "canyon", "cliff", "cliffs", "rock",
        "rocks", "river", "lake", "waterfall", "falls", "glacier", "desert", "dunes",
        "forest", "park", "garden", "gardens", "hill", "hills", "tram", "boat", "train",
        "railway", "cable", "car", "tomb", "buttes", "cherry", "blossoms", "station",
        "house", "opera", "canal", "canals", "longtail", "venetian", "roman", "african",
    )

    private val SERVER_EXCLUSION_TERMS = listOf(
        "portrait", "people", "person", "selfie", "crowd",
        "sign", "plaque", "logo", "flag", "map",
        "painting", "sculpture", "interior", "closeup", "macro",
        "specimen", "artifact", "food",
    )

    private val NON_WORD_SPLIT = Regex("[^a-z0-9]+")
    private val COMBINING_MARKS = Regex("\\p{InCombiningDiacriticalMarks}+")

    internal fun normalizeAsciiLower(raw: String): String {
        if (raw.isBlank()) return ""
        val decomposed = Normalizer.normalize(raw, Normalizer.Form.NFD)
        val stripped = COMBINING_MARKS.replace(decomposed, "")
        return stripped.lowercase(Locale.US).replace(NON_WORD_SPLIT, " ").trim()
    }

    internal fun tokenize(raw: String): Set<String> {
        val norm = normalizeAsciiLower(raw)
        return if (norm.isEmpty()) emptySet() else norm.split(' ').toSet()
    }

    fun buildServerExclusions(allowedCardTokens: Set<String> = emptySet()): String =
        SERVER_EXCLUSION_TERMS
            .filterNot { it in allowedCardTokens }
            .joinToString(" ") { "-$it" }

    fun buildDestinationContext(
        city: String,
        region: String = "",
        country: String = "",
        searchQuery: String = "",
        themes: List<String> = emptyList(),
    ): DestinationContext {
        val rawAllowed = tokenize(listOf(city, region, searchQuery, themes.joinToString(" ")).joinToString(" "))
            .filter { it.length >= 2 }
            .toMutableSet()
        // Include simple singular/plural variants so e.g. "blossoms" also exempts "blossom"
        val expandedAllowed = rawAllowed.toMutableSet()
        for (t in rawAllowed) {
            if (t.length >= 4 && t.endsWith("s")) expandedAllowed.add(t.dropLast(1))
            if (t.length >= 3 && !t.endsWith("s")) expandedAllowed.add("${t}s")
        }

        val specificTokens = tokenize(listOf(city, region, searchQuery).joinToString(" "))
            .filter { it.length >= 3 && it !in GENERIC_PLACE_STOPWORDS }
            .toSet()

        val fallbackPlaceTokens = if (specificTokens.isNotEmpty()) {
            specificTokens
        } else {
            tokenize("$city $region")
                .filter { it.length >= 3 && it !in TINY_STOPWORDS }
                .toSet()
        }

        val countryTokens = tokenize(country)
            .filter { it.length >= 3 && it !in TINY_STOPWORDS && it != "united" && it != "states" && it != "kingdom" && it != "republic" }
            .toSet()

        return DestinationContext(
            destinationTokens = fallbackPlaceTokens,
            countryTokens = countryTokens,
            allowedCardTokens = expandedAllowed,
        )
    }

    fun buildDestinationContext(card: PostcardEntry, searchQuery: String): DestinationContext =
        buildDestinationContext(
            city = card.city,
            region = card.region,
            country = card.country,
            searchQuery = searchQuery,
            themes = card.themes,
        )

    data class Evaluation(
        val accepted: Boolean,
        val scenicScoreCount: Int,
        val titleDestinationMatchCount: Int = 0,
        val metadataDestinationMatchCount: Int = 0,
        val countryMatch: Boolean = false,
    )

    fun evaluateCandidate(
        title: String,
        categories: String = "",
        description: String = "",
        objectName: String = "",
        extraExcluded: List<String> = emptyList(),
        destinationContext: DestinationContext = DestinationContext(),
    ): Evaluation {
        val titleNorm = normalizeAsciiLower(listOf(title, objectName).filter { it.isNotBlank() }.joinToString(" "))
        val combinedNorm = normalizeAsciiLower(listOf(title, categories, objectName, description).filter { it.isNotBlank() }.joinToString(" "))

        val titleTokens = if (titleNorm.isEmpty()) emptySet() else titleNorm.split(' ').toSet()
        val allTokens = if (combinedNorm.isEmpty()) emptySet() else combinedNorm.split(' ').toSet()
        val allowed = destinationContext.allowedCardTokens

        // 1) Always reject hard non-scenic people/portrait/crowd/map/logo/food/plaque tokens & phrases
        if (allTokens.any { it in HARD_NON_SCENIC_TOKENS }) {
            return Evaluation(accepted = false, scenicScoreCount = 0)
        }
        if (HARD_NON_SCENIC_PHRASES.any { phrase -> combinedNorm.contains(phrase) }) {
            return Evaluation(accepted = false, scenicScoreCount = 0)
        }

        // 2) Reject unrelated objects, indoor artifacts, vehicles, animals, close-up flora, signs, etc.
        //    Exempt a specific token only if the destination's own query/name explicitly requests it.
        if (allTokens.any { token -> token in UNRELATED_OBJECT_TOKENS && token !in allowed }) {
            return Evaluation(accepted = false, scenicScoreCount = 0)
        }
        for (phrase in UNRELATED_OBJECT_PHRASES) {
            if (!combinedNorm.contains(phrase)) continue
            val phraseTokens = phrase.split(' ')
            val explicitlyAllowed = phraseTokens.any { it.length >= 4 && it in allowed }
            if (!explicitlyAllowed) {
                return Evaluation(accepted = false, scenicScoreCount = 0)
            }
        }

        // 3) Reject per-card explicit excludeKeywords
        for (kw in extraExcluded) {
            val cleanKw = normalizeAsciiLower(kw)
            if (cleanKw.isEmpty()) continue
            val matched = if (' ' in cleanKw) {
                combinedNorm.contains(cleanKw)
            } else {
                cleanKw in allTokens
            }
            if (matched) {
                return Evaluation(accepted = false, scenicScoreCount = 0)
            }
        }

        // 4) Measure direct destination grounding & confirmed building/landscape signals
        val titleDestMatches = destinationContext.destinationTokens.count { it in titleTokens }
        val metaDestMatches = destinationContext.destinationTokens.count { it in allTokens }
        val countryMatch = destinationContext.countryTokens.any { it in allTokens }
        val scenicMatches = allTokens.count { it in BUILDING_AND_LANDSCAPE_TOKENS }

        return Evaluation(
            accepted = true,
            scenicScoreCount = scenicMatches,
            titleDestinationMatchCount = titleDestMatches,
            metadataDestinationMatchCount = metaDestMatches,
            countryMatch = countryMatch,
        )
    }
}

/**
 * Loads real Creative Commons / Public Domain photography for PostcardMode.WIKIMEDIA.
 * Strictly filters for buildings, landmarks, cityscapes, and landscapes directly tied to the destination —
 * rejecting people/portraits and unrelated objects via server-side query exclusions, Commons category/description
 * filtering, destination grounding checks, and on-device face detection.
 */
class WikimediaPhotoRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val cacheRoot = File(context.filesDir, "wikimedia_cache_v3").apply { mkdirs() }
    private val candidatesMemo = ConcurrentHashMap<String, List<CommonsCandidate>>()
    private val rejectedFaceUrls = ConcurrentHashMap.newKeySet<String>()

    private val userAgent = "WishYouWereAndroid/1.3 (https://wishyouwere.app; postcard-geography-game)"
    private val inFlightPrefetches = ConcurrentHashMap.newKeySet<String>()

    init {
        // Lazily remove legacy caches that may contain older unfiltered people or unrelated-object photos
        listOf("wikimedia_cache", "wikimedia_cache_v2").forEach { oldName ->
            val legacyDir = File(context.filesDir, oldName)
            if (legacyDir.exists()) {
                runCatching { legacyDir.deleteRecursively() }
            }
        }
    }

    /**
     * Silently warms the disk cache and candidate list for the upcoming postcard in Real Photos
     * mode so advancing to the next card renders without network pauses.
     */
    suspend fun prefetchPhoto(card: PostcardEntry) {
        if (!inFlightPrefetches.add(card.id)) return
        try {
            withContext(Dispatchers.IO) {
                val cardDir = File(cacheRoot, card.id)
                val cachedImg = File(cardDir, "photo_0.img")
                val cachedMeta = File(cardDir, "photo_0.meta.json")
                if (cachedImg.exists() && cachedMeta.exists()) return@withContext
                runCatching { loadPhoto(card = card, candidateIndex = 0, forceNetworkRefresh = false) }
            }
        } finally {
            inFlightPrefetches.remove(card.id)
        }
    }

    suspend fun loadPhoto(
        card: PostcardEntry,
        candidateIndex: Int = 0,
        forceNetworkRefresh: Boolean = false,
    ): PhotoLoadResult = withContext(Dispatchers.IO) {
        // 1) Check optional offline pre-bundled asset first
        if (!forceNetworkRefresh && candidateIndex == 0 && card.bundledAssetPath != null) {
            runCatching {
                context.assets.open(card.bundledAssetPath).use { stream ->
                    val bmp = BitmapFactory.decodeStream(stream)
                    if (bmp != null) {
                        val meta = WikimediaPhotoMeta(
                            cardId = card.id,
                            fileTitle = "${card.city} (Pre-bundled)",
                            artist = card.attribution.ifBlank { "Wikimedia Commons contributor" },
                            license = card.license.ifBlank { "Creative Commons / Public Domain" },
                            sourcePageUrl = "https://commons.wikimedia.org",
                            imageUrl = "",
                            width = bmp.width,
                            height = bmp.height,
                            candidateIndex = 0,
                            totalCandidates = 1,
                            isBundledAsset = true,
                        )
                        return@withContext PhotoLoadResult.Success(bmp, meta)
                    }
                }
            }
        }

        // 2) Check on-device disk cache
        val cardDir = File(cacheRoot, card.id).apply { mkdirs() }
        val imgFile = File(cardDir, "photo_$candidateIndex.img")
        val metaFile = File(cardDir, "photo_$candidateIndex.meta.json")
        if (!forceNetworkRefresh && imgFile.exists() && metaFile.exists()) {
            val bmp = decodeSampledFile(imgFile, maxDim = 1280)
            val meta = runCatching {
                json.decodeFromString(WikimediaPhotoMeta.serializer(), metaFile.readText())
            }.getOrNull()
            if (bmp != null && meta != null) {
                return@withContext PhotoLoadResult.Success(bmp, meta)
            }
        }

        // 3) Query Wikimedia Commons API
        val querySpec = card.wikimediaQuery
            ?: return@withContext PhotoLoadResult.Failure("No Wikimedia query configured for this card.")

        val candidates = try {
            if (forceNetworkRefresh) {
                candidatesMemo.remove(card.id)
            }
            candidatesMemo[card.id] ?: fetchCandidates(card, querySpec).also { list ->
                if (list.isNotEmpty()) candidatesMemo[card.id] = list
            }
        } catch (e: Exception) {
            return@withContext PhotoLoadResult.Failure(
                "Could not reach Wikimedia Commons. Check your connection or switch to Cartoon mode.",
            )
        }

        val cleanCandidates = candidates.filterNot { it.imageUrl in rejectedFaceUrls }
        if (cleanCandidates.isEmpty()) {
            return@withContext PhotoLoadResult.Failure(
                "No suitable destination building or landscape photos were returned from Wikimedia Commons for this landmark.",
            )
        }

        // Try starting at requested candidateIndex; skip any candidate where visual face detection finds a prominent person
        val startIdx = Math.floorMod(candidateIndex, cleanCandidates.size)
        val maxAttempts = min(cleanCandidates.size, 6)
        var lastError: String? = null

        for (attempt in 0 until maxAttempts) {
            val resolvedIdx = (startIdx + attempt) % cleanCandidates.size
            val chosen = cleanCandidates[resolvedIdx]
            if (chosen.imageUrl in rejectedFaceUrls) continue

            val resolvedImgFile = File(cardDir, "photo_$resolvedIdx.img")
            val resolvedMetaFile = File(cardDir, "photo_$resolvedIdx.meta.json")

            if (!forceNetworkRefresh && resolvedImgFile.exists() && resolvedMetaFile.exists()) {
                val bmp = decodeSampledFile(resolvedImgFile, maxDim = 1280)
                val meta = runCatching {
                    json.decodeFromString(WikimediaPhotoMeta.serializer(), resolvedMetaFile.readText())
                }.getOrNull()
                if (bmp != null && meta != null) {
                    return@withContext PhotoLoadResult.Success(bmp, meta)
                }
            }

            try {
                val bytes = downloadBytes(chosen.imageUrl)
                val bmp = decodeSampledBytes(bytes, maxDim = 1280)
                if (bmp == null) {
                    lastError = "Downloaded image could not be decoded."
                    continue
                }

                // On-device visual face guard: reject portraits / prominent people even if Commons metadata was vague
                if (containsProminentPersonFace(bmp)) {
                    rejectedFaceUrls.add(chosen.imageUrl)
                    bmp.recycle()
                    continue
                }

                resolvedImgFile.writeBytes(bytes)
                File(cardDir, "latest.img").writeBytes(bytes)

                val meta = WikimediaPhotoMeta(
                    cardId = card.id,
                    fileTitle = chosen.fileTitle.removePrefix("File:"),
                    artist = chosen.artist,
                    license = chosen.license,
                    sourcePageUrl = chosen.sourcePageUrl,
                    imageUrl = chosen.imageUrl,
                    width = chosen.width,
                    height = chosen.height,
                    candidateIndex = resolvedIdx,
                    totalCandidates = cleanCandidates.size,
                    isBundledAsset = false,
                )
                resolvedMetaFile.writeText(json.encodeToString(WikimediaPhotoMeta.serializer(), meta))
                File(cardDir, "latest.meta.json").writeText(json.encodeToString(WikimediaPhotoMeta.serializer(), meta))
                trimDiskCacheIfNeeded(excludeDir = cardDir)
                return@withContext PhotoLoadResult.Success(bmp, meta)
            } catch (e: Exception) {
                lastError = "Photo download interrupted. Tap Retry or try another photo."
            }
        }

        PhotoLoadResult.Failure(
            lastError ?: "No destination building or landscape photos were available. Tap Retry or switch to Cartoon mode.",
        )
    }

    /**
     * Runs Android's built-in FaceDetector on a downscaled even-width RGB_565 copy to reject
     * photos featuring prominent human faces (portraits, close-up tourists, speakers, selfies).
     */
    private fun containsProminentPersonFace(bitmap: Bitmap): Boolean {
        return runCatching {
            if (bitmap.width < 64 || bitmap.height < 64) return@runCatching false
            val maxDim = 480f
            val scale = min(1f, maxDim / maxOf(bitmap.width, bitmap.height).toFloat())
            val rawW = (bitmap.width * scale).roundToInt().coerceAtLeast(64)
            // Android FaceDetector strictly requires an even bitmap width and RGB_565 format
            val evenW = if (rawW % 2 == 0) rawW else rawW - 1
            val targetH = (bitmap.height * scale).roundToInt().coerceAtLeast(64)
            val rgb565 = Bitmap.createBitmap(evenW, targetH, Bitmap.Config.RGB_565)
            try {
                val canvas = Canvas(rgb565)
                val scaled = Bitmap.createScaledBitmap(bitmap, evenW, targetH, true)
                try {
                    canvas.drawBitmap(scaled, 0f, 0f, null)
                } finally {
                    if (scaled !== bitmap) scaled.recycle()
                }
                val faces = arrayOfNulls<FaceDetector.Face>(3)
                val count = FaceDetector(evenW, targetH, faces.size).findFaces(rgb565, faces)
                if (count <= 0) return@runCatching false
                val minSide = min(evenW, targetH).toFloat()
                for (i in 0 until count) {
                    val face = faces[i] ?: continue
                    val eyeDist = face.eyesDistance()
                    if (face.confidence() >= 0.45f && eyeDist >= minSide * 0.032f) {
                        return@runCatching true
                    }
                }
                false
            } finally {
                rgb565.recycle()
            }
        }.getOrDefault(false)
    }

    private fun trimDiskCacheIfNeeded(excludeDir: File? = null) {
        runCatching {
            val dirs = cacheRoot.listFiles()?.filter { it.isDirectory } ?: return
            var totalBytes = dirs.sumOf { dir -> dir.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
            if (totalBytes <= MAX_CACHE_BYTES) return

            val sortedByAge = dirs
                .filter { excludeDir == null || it.absolutePath != excludeDir.absolutePath }
                .sortedBy { dir -> dir.walkTopDown().filter { it.isFile }.maxOfOrNull { it.lastModified() } ?: dir.lastModified() }

            for (oldDir in sortedByAge) {
                if (totalBytes <= TARGET_CACHE_BYTES) break
                val dirBytes = oldDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                if (oldDir.deleteRecursively()) {
                    totalBytes -= dirBytes
                }
            }
        }
    }

    companion object {
        private const val MAX_CACHE_BYTES = 100L * 1024L * 1024L
        private const val TARGET_CACHE_BYTES = 75L * 1024L * 1024L
    }

    suspend fun loadCachedThumb(card: PostcardEntry): Bitmap? = withContext(Dispatchers.IO) {
        if (card.bundledThumbPath != null) {
            runCatching {
                context.assets.open(card.bundledThumbPath).use { BitmapFactory.decodeStream(it) }
            }.getOrNull()?.let { return@withContext it }
        }
        val latest = File(File(cacheRoot, card.id), "latest.img")
        if (latest.exists()) {
            return@withContext decodeSampledFile(latest, maxDim = 420)
        }
        null
    }

    suspend fun loadCachedMeta(cardId: String): WikimediaPhotoMeta? = withContext(Dispatchers.IO) {
        val latestMeta = File(File(cacheRoot, cardId), "latest.meta.json")
        if (!latestMeta.exists()) return@withContext null
        runCatching {
            json.decodeFromString(WikimediaPhotoMeta.serializer(), latestMeta.readText())
        }.getOrNull()
    }

    private fun fetchCandidates(card: PostcardEntry, spec: WikimediaQuerySpec): List<CommonsCandidate> {
        val extraExcluded = spec.excludeKeywords.map { it.lowercase(Locale.US) }.distinct()
        val destCtx = WikimediaPhotoFilter.buildDestinationContext(card, spec.searchQuery)
        val searchUrl = buildSearchUrl(spec.searchQuery, destCtx.allowedCardTokens)
        val primary = parseCommonsResponse(
            rawJson = downloadText(searchUrl),
            extraExcludedKeywords = extraExcluded,
            destinationContext = destCtx,
            fromGeoSearch = false,
        )
        val strongPrimaryCount = primary.count { it.metadataDestinationMatchCount > 0 && it.scenicMatchCount > 0 }
        val combined = if (strongPrimaryCount >= 3) {
            primary
        } else {
            val geoUrl = buildGeoSearchUrl(card.lat, card.lon, spec.geoRadiusMeters)
            val geo = runCatching {
                parseCommonsResponse(
                    rawJson = downloadText(geoUrl),
                    extraExcludedKeywords = extraExcluded,
                    destinationContext = destCtx,
                    fromGeoSearch = true,
                )
            }.getOrDefault(emptyList())
            (primary + geo).distinctBy { it.fileTitle }
        }

        // Strict destination-tied building/landscape selection tiers:
        // Tier 1: File title/object explicitly names the destination/landmark AND confirmed building/landscape
        val tier1 = combined.filter { it.titleDestinationMatchCount > 0 && it.scenicMatchCount > 0 }
        // Tier 2: Metadata (title/categories/description) ties to the destination AND confirmed building/landscape
        val tier2 = combined.filter { it.metadataDestinationMatchCount > 0 && it.scenicMatchCount > 0 }
        // Tier 3: Directly tied to destination in primary search (clean of people & unrelated objects)
        val tier3 = combined.filter { it.metadataDestinationMatchCount > 0 && !it.fromGeoSearch }
        // Last-resort fallback: confirmed multi-signal scenic shot from primary search matching the country
        val fallback = combined.filter { !it.fromGeoSearch && it.scenicMatchCount >= 2 && it.countryMatch }

        val pool = when {
            tier1.size >= 3 -> tier1
            tier2.size >= 2 -> tier2
            tier3.isNotEmpty() -> tier3
            else -> fallback
        }
        return pool.sortedBy { it.aspectScore }
    }

    internal fun buildSearchUrl(
        searchQuery: String,
        allowedCardTokens: Set<String> = emptySet(),
    ): String {
        val exclusions = WikimediaPhotoFilter.buildServerExclusions(allowedCardTokens)
        val fullQuery = "filetype:bitmap $searchQuery $exclusions".trim()
        val encoded = URLEncoder.encode(fullQuery, "UTF-8").replace("+", "%20")
        return "https://commons.wikimedia.org/w/api.php" +
            "?action=query&format=json&formatversion=2" +
            "&generator=search&gsrnamespace=6&gsrlimit=30&gsrsearch=$encoded" +
            "&prop=imageinfo&iiprop=url|size|mime|extmetadata&iiurlwidth=1080"
    }

    private fun buildGeoSearchUrl(lat: Double, lon: Double, radiusMeters: Int): String {
        val coord = String.format(Locale.US, "%.5f|%.5f", lat, lon)
        val encodedCoord = URLEncoder.encode(coord, "UTF-8")
        val clampedRadius = radiusMeters.coerceIn(500, 10000)
        return "https://commons.wikimedia.org/w/api.php" +
            "?action=query&format=json&formatversion=2" +
            "&generator=geosearch&ggscoord=$encodedCoord&ggsradius=$clampedRadius&ggslimit=30&ggsnamespace=6" +
            "&prop=imageinfo&iiprop=url|size|mime|extmetadata&iiurlwidth=1080"
    }

    private fun parseCommonsResponse(
        rawJson: String,
        extraExcludedKeywords: List<String>,
        destinationContext: WikimediaPhotoFilter.DestinationContext,
        fromGeoSearch: Boolean,
    ): List<CommonsCandidate> {
        val root = JSONObject(rawJson)
        val query = root.optJSONObject("query") ?: return emptyList()
        val pages = query.optJSONArray("pages") ?: return emptyList()
        val out = mutableListOf<CommonsCandidate>()

        for (i in 0 until pages.length()) {
            val page = pages.optJSONObject(i) ?: continue
            val title = page.optString("title", "")
            val infos = page.optJSONArray("imageinfo") ?: continue
            val info = infos.optJSONObject(0) ?: continue
            val mime = info.optString("mime", "").lowercase(Locale.US)
            if (mime != "image/jpeg" && mime != "image/png" && mime != "image/webp") continue

            val width = info.optInt("width", 0)
            val height = info.optInt("height", 0)
            if (width < 600 || height < 400) continue
            val ratio = width.toFloat() / height.toFloat()
            if (ratio < 0.45f || ratio > 2.25f) continue

            val ext = info.optJSONObject("extmetadata")
            val license = cleanHtml(ext?.optJSONObject("LicenseShortName")?.optString("value", "") ?: "")
                .ifBlank { "Creative Commons" }
            val licLower = license.lowercase(Locale.US)
            val isAllowedLicense = licLower.contains("cc0") ||
                licLower.contains("public domain") ||
                licLower.contains("cc by") ||
                licLower.contains("cc-by") ||
                licLower == "pd"
            if (!isAllowedLicense) continue

            val categories = cleanHtml(ext?.optJSONObject("Categories")?.optString("value", "") ?: "")
            val description = cleanHtml(ext?.optJSONObject("ImageDescription")?.optString("value", "") ?: "")
            val objectName = cleanHtml(ext?.optJSONObject("ObjectName")?.optString("value", "") ?: "")

            val eval = WikimediaPhotoFilter.evaluateCandidate(
                title = title,
                categories = categories,
                description = description,
                objectName = objectName,
                extraExcluded = extraExcludedKeywords,
                destinationContext = destinationContext,
            )
            if (!eval.accepted) continue

            // Geosearch returns arbitrary nearby uploads (cars, plaques, flowers, random items):
            // only accept geosearch candidates that are BOTH directly tied to the destination AND confirmed scenic.
            if (fromGeoSearch && (eval.metadataDestinationMatchCount == 0 || eval.scenicScoreCount == 0)) {
                continue
            }
            // Drop search results completely ungrounded to either destination or country
            if (destinationContext.destinationTokens.isNotEmpty() &&
                eval.metadataDestinationMatchCount == 0 &&
                !eval.countryMatch
            ) {
                continue
            }

            val artist = cleanHtml(ext?.optJSONObject("Artist")?.optString("value", "") ?: "")
                .ifBlank { "Wikimedia Commons contributor" }
                .take(80)

            val thumbUrl = info.optString("thumburl", "")
            val fullUrl = info.optString("url", "")
            val chosenUrl = if (thumbUrl.startsWith("https://")) thumbUrl else fullUrl
            if (!chosenUrl.startsWith("https://")) continue

            val descUrl = info.optString("descriptionurl", "https://commons.wikimedia.org")
            val portraitDistance = abs(ratio - 0.85f)
            val resPenalty = if (width >= 900) 0f else 0.4f
            val scenicBonus = when {
                eval.scenicScoreCount >= 2 -> -1.20f
                eval.scenicScoreCount == 1 -> -0.80f
                else -> 0.90f
            }
            val destinationBonus = when {
                eval.titleDestinationMatchCount >= 2 -> -1.10f
                eval.titleDestinationMatchCount == 1 -> -0.75f
                eval.metadataDestinationMatchCount >= 1 -> -0.35f
                else -> 0.85f
            }
            val sourceBonus = if (fromGeoSearch) 0.30f else -0.30f

            out.add(
                CommonsCandidate(
                    fileTitle = title,
                    imageUrl = chosenUrl,
                    sourcePageUrl = descUrl,
                    artist = artist,
                    license = license,
                    width = width,
                    height = height,
                    aspectScore = portraitDistance + resPenalty + scenicBonus + destinationBonus + sourceBonus,
                    scenicMatchCount = eval.scenicScoreCount,
                    titleDestinationMatchCount = eval.titleDestinationMatchCount,
                    metadataDestinationMatchCount = eval.metadataDestinationMatchCount,
                    countryMatch = eval.countryMatch,
                    fromGeoSearch = fromGeoSearch,
                ),
            )
        }
        return out
    }

    private fun cleanHtml(raw: String): String {
        if (raw.isBlank()) return ""
        return Html.fromHtml(raw, Html.FROM_HTML_MODE_COMPACT)
            .toString()
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun downloadText(urlString: String): String = downloadBytes(urlString).toString(Charsets.UTF_8)

    private fun downloadBytes(urlString: String, maxRedirects: Int = 5): ByteArray {
        var currentUrl = urlString
        var redirects = 0
        while (redirects <= maxRedirects) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 10_000
                readTimeout = 15_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "application/json,image/*;q=0.9,*/*;q=0.8")
            }
            try {
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location")
                        ?: throw IllegalStateException("Redirect missing Location header")
                    currentUrl = URL(URL(currentUrl), location).toString()
                    redirects++
                    continue
                }
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code from Wikimedia Commons")
                }
                return conn.inputStream.use { input ->
                    val buffer = ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    while (true) {
                        val read = input.read(chunk)
                        if (read <= 0) break
                        buffer.write(chunk, 0, read)
                    }
                    buffer.toByteArray()
                }
            } finally {
                conn.disconnect()
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    private fun decodeSampledBytes(bytes: ByteArray, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun decodeSampledFile(file: File, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
        }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    private fun computeSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        while (width / sample > maxDim || height / sample > maxDim) {
            sample *= 2
        }
        return sample
    }
}
