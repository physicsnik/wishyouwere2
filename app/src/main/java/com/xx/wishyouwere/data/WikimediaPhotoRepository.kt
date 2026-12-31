package com.xx.wishyouwere.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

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
)

/**
 * Loads real Creative Commons / Public Domain photography for PostcardMode.WIKIMEDIA.
 *
 * Resolution order:
 * 1) Pre-bundled offline WebP in assets/cards_real/<id>.webp (if created via scripts/fetch_wikimedia_commons.py)
 * 2) On-device disk cache (filesDir/wikimedia_cache/<id>/)
 * 3) Live Wikimedia Commons MediaWiki API (search -> optional geosearch fallback)
 */
class WikimediaPhotoRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val cacheRoot = File(context.filesDir, "wikimedia_cache").apply { mkdirs() }
    private val candidatesMemo = ConcurrentHashMap<String, List<CommonsCandidate>>()

    private val userAgent = "WishYouWereAndroid/1.1 (https://wishyouwere.app; postcard-geography-game)"
    private val globalExcludedTokens = listOf(
        "map", "locator", "logo", "flag", "coat of arms", "coat_of_arms", "diagram",
        "chart", "graph", "plan", "stamp", "seal", "icon", "signature", "plaque",
        "poster", "banner", "engraving", "manuscript", "screenshot", "blueprint",
        "postcard", "coin", "medal", "ticket", "route", "subway", "metro", "bus_line",
        "wikimedia", "wikipedia", "pdf", "drawing", "sketch", "painting",
    )

    private val inFlightPrefetches = ConcurrentHashMap.newKeySet<String>()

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

        if (candidates.isEmpty()) {
            return@withContext PhotoLoadResult.Failure(
                "No suitable licensed photos were returned from Wikimedia Commons for this landmark.",
            )
        }

        val resolvedIdx = Math.floorMod(candidateIndex, candidates.size)
        val chosen = candidates[resolvedIdx]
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

        return@withContext try {
            val bytes = downloadBytes(chosen.imageUrl)
            val bmp = decodeSampledBytes(bytes, maxDim = 1280)
                ?: return@withContext PhotoLoadResult.Failure("Downloaded image could not be decoded.")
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
                totalCandidates = candidates.size,
                isBundledAsset = false,
            )
            resolvedMetaFile.writeText(json.encodeToString(WikimediaPhotoMeta.serializer(), meta))
            File(cardDir, "latest.meta.json").writeText(json.encodeToString(WikimediaPhotoMeta.serializer(), meta))
            trimDiskCacheIfNeeded(excludeDir = cardDir)
            PhotoLoadResult.Success(bmp, meta)
        } catch (e: Exception) {
            PhotoLoadResult.Failure("Photo download interrupted. Tap Retry or try another photo.")
        }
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
        val excluded = (globalExcludedTokens + spec.excludeKeywords.map { it.lowercase(Locale.US) }).distinct()
        val searchUrl = buildSearchUrl(spec.searchQuery)
        val primary = parseCommonsResponse(downloadText(searchUrl), excluded)
        if (primary.size >= 3) {
            return primary.sortedBy { it.aspectScore }
        }
        val geoUrl = buildGeoSearchUrl(card.lat, card.lon, spec.geoRadiusMeters)
        val geo = runCatching { parseCommonsResponse(downloadText(geoUrl), excluded) }.getOrDefault(emptyList())
        return (primary + geo)
            .distinctBy { it.fileTitle }
            .sortedBy { it.aspectScore }
    }

    private fun buildSearchUrl(searchQuery: String): String {
        val fullQuery = "filetype:bitmap $searchQuery"
        val encoded = URLEncoder.encode(fullQuery, "UTF-8").replace("+", "%20")
        return "https://commons.wikimedia.org/w/api.php" +
            "?action=query&format=json&formatversion=2" +
            "&generator=search&gsrnamespace=6&gsrlimit=16&gsrsearch=$encoded" +
            "&prop=imageinfo&iiprop=url|size|mime|extmetadata&iiurlwidth=1080"
    }

    private fun buildGeoSearchUrl(lat: Double, lon: Double, radiusMeters: Int): String {
        val coord = String.format(Locale.US, "%.5f|%.5f", lat, lon)
        val encodedCoord = URLEncoder.encode(coord, "UTF-8")
        val clampedRadius = radiusMeters.coerceIn(500, 10000)
        return "https://commons.wikimedia.org/w/api.php" +
            "?action=query&format=json&formatversion=2" +
            "&generator=geosearch&ggscoord=$encodedCoord&ggsradius=$clampedRadius&ggslimit=16&ggsnamespace=6" +
            "&prop=imageinfo&iiprop=url|size|mime|extmetadata&iiurlwidth=1080"
    }

    private fun parseCommonsResponse(rawJson: String, excludedKeywords: List<String>): List<CommonsCandidate> {
        val root = JSONObject(rawJson)
        val query = root.optJSONObject("query") ?: return emptyList()
        val pages = query.optJSONArray("pages") ?: return emptyList()
        val out = mutableListOf<CommonsCandidate>()

        for (i in 0 until pages.length()) {
            val page = pages.optJSONObject(i) ?: continue
            val title = page.optString("title", "")
            val titleLower = title.lowercase(Locale.US)
            if (excludedKeywords.any { token -> titleLower.contains(token) }) continue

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

            out.add(
                CommonsCandidate(
                    fileTitle = title,
                    imageUrl = chosenUrl,
                    sourcePageUrl = descUrl,
                    artist = artist,
                    license = license,
                    width = width,
                    height = height,
                    aspectScore = portraitDistance + resPenalty,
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
