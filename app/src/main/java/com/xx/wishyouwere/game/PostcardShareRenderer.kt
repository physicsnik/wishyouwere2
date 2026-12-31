package com.xx.wishyouwere.game

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.xx.wishyouwere.data.PostcardEntry
import com.xx.wishyouwere.data.PostcardMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

/**
 * Renders a stamped vintage postcard PNG (`1080x1350`) and shares it via FileProvider
 * so players can post high-resolution postcards to Instagram, WhatsApp, X, or Email.
 */
object PostcardShareRenderer {
    private const val CARD_W = 1080
    private const val CARD_H = 1350

    suspend fun shareRenderedPostcard(
        context: Context,
        card: PostcardEntry,
        mode: PostcardMode,
        score: Int?,
        distanceKm: Double?,
        useMiles: Boolean,
        customPhotoUri: String? = null,
        captionText: String,
        subject: String,
    ) {
        val shareUri = withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = renderBitmap(
                    context = context,
                    card = card,
                    mode = mode,
                    score = score,
                    distanceKm = distanceKm,
                    useMiles = useMiles,
                    customPhotoUri = customPhotoUri,
                )
                val outDir = File(context.cacheDir, "shared_postcards").apply { mkdirs() }
                // Clean old temp files so cache stays tiny
                outDir.listFiles()?.forEach { f ->
                    if (System.currentTimeMillis() - f.lastModified() > 86_400_000L) f.delete()
                }
                val safeId = card.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40)
                val outFile = File(outDir, "wyw_${safeId}_${System.currentTimeMillis()}.png")
                FileOutputStream(outFile).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
                }
                bitmap.recycle()
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            }.getOrNull()
        }

        if (shareUri != null) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, captionText)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share Postcard Image & Link")
            runCatching { context.startActivity(chooser) }
        } else {
            Scoring.shareToSocialApps(
                context = context,
                shareText = captionText,
                title = "Share Postcard via Social Media, Email & More",
                subject = subject,
            )
        }
    }

    private fun loadArtBitmap(
        context: Context,
        card: PostcardEntry,
        mode: PostcardMode,
        customPhotoUri: String?,
    ): Bitmap? {
        if (!customPhotoUri.isNullOrBlank()) {
            runCatching {
                val uri = Uri.parse(customPhotoUri)
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    return BitmapFactory.decodeStream(stream)
                }
            }
        }
        val candidates = buildList {
            if (mode == PostcardMode.WIKIMEDIA) {
                card.bundledAssetPath?.let(::add)
                val cached = File(context.filesDir, "wikimedia_cache/${card.id}.jpg")
                if (cached.exists()) {
                    runCatching { BitmapFactory.decodeFile(cached.absolutePath) }.getOrNull()?.let { return it }
                }
            }
            card.assetPath?.let(::add)
            card.thumbPath?.let(::add)
            card.bundledAssetPath?.let(::add)
        }
        for (path in candidates) {
            runCatching {
                context.assets.open(path).use { stream ->
                    return BitmapFactory.decodeStream(stream)
                }
            }
        }
        return null
    }

    private fun renderBitmap(
        context: Context,
        card: PostcardEntry,
        mode: PostcardMode,
        score: Int?,
        distanceKm: Double?,
        useMiles: Boolean,
        customPhotoUri: String?,
    ): Bitmap {
        val bmp = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val parchment = Color.parseColor("#F6EFE2")
        val paper = Color.parseColor("#FBF6EC")
        val border = Color.parseColor("#D9CBB2")
        val ink = Color.parseColor("#231E1A")
        val muted = Color.parseColor("#6B6054")
        val terracotta = Color.parseColor("#B94B38")
        val forest = Color.parseColor("#2D5A52")
        val gold = Color.parseColor("#C58A2B")

        canvas.drawColor(parchment)

        // Outer postcard paper card
        val outerRect = RectF(44f, 44f, CARD_W - 44f, CARD_H - 44f)
        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = paper }
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#22000000") }
        canvas.drawRoundRect(RectF(50f, 54f, CARD_W - 38f, CARD_H - 34f), 36f, 36f, shadowPaint)
        canvas.drawRoundRect(outerRect, 36f, 36f, paperPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = border
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawRoundRect(outerRect, 36f, 36f, borderPaint)

        // Decorative airmail top header
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = terracotta
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.14f
        }
        canvas.drawText("WISH YOU WERE  •  POSTCARD ATLAS", 88f, 108f, headerPaint)

        val isoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(card.iso2.ifBlank { "WORLD" }, CARD_W - 88f, 108f, isoPaint)

        // Artwork frame
        val artRect = RectF(84f, 136f, CARD_W - 84f, 846f)
        val clipPath = android.graphics.Path().apply { addRoundRect(artRect, 24f, 24f, android.graphics.Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)
        val art = loadArtBitmap(context, card, mode, customPhotoUri)
        if (art != null) {
            val scale = maxOf(artRect.width() / art.width.toFloat(), artRect.height() / art.height.toFloat())
            val sw = (artRect.width() / scale).toInt().coerceAtLeast(1)
            val sh = (artRect.height() / scale).toInt().coerceAtLeast(1)
            val sx = ((art.width - sw) / 2).coerceAtLeast(0)
            val sy = ((art.height - sh) / 2).coerceAtLeast(0)
            val src = Rect(sx, sy, (sx + sw).coerceAtMost(art.width), (sy + sh).coerceAtMost(art.height))
            canvas.drawBitmap(art, src, artRect, Paint(Paint.FILTER_BITMAP_FLAG))
            art.recycle()
        } else {
            canvas.drawColor(Color.parseColor("#4F7A8A"))
            val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = paper
                textSize = 54f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(card.city, artRect.centerX(), artRect.centerY(), fallbackPaint)
        }
        canvas.restore()

        val artStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = border
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(artRect, 24f, 24f, artStroke)

        // Circular cancellation stamp overlapping bottom-right of artwork
        val stampCx = CARD_W - 180f
        val stampCy = 830f
        val stampR = 88f
        canvas.save()
        canvas.rotate(-12f, stampCx, stampCy)
        val stampBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#ECFBF6EC") }
        val stampRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if ((score ?: 1000) >= 750) forest else terracotta
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        canvas.drawCircle(stampCx, stampCy, stampR, stampBg)
        canvas.drawCircle(stampCx, stampCy, stampR, stampRing)
        stampRing.strokeWidth = 2.5f
        canvas.drawCircle(stampCx, stampCy, stampR - 14f, stampRing)

        val stampTextColor = if ((score ?: 1000) >= 750) forest else terracotta
        val stampScorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stampTextColor
            textSize = 40f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val stampSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stampTextColor
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        canvas.drawText("STAMPED", stampCx, stampCy - 24f, stampSubPaint)
        canvas.drawText(score?.toString() ?: "★", stampCx, stampCy + 16f, stampScorePaint)
        canvas.drawText(card.iso2.ifBlank { "WYW" }, stampCx, stampCy + 46f, stampSubPaint)
        canvas.restore()

        // Title & Country
        val cityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = min(64f, if (card.city.length > 18) 46f else 60f)
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        canvas.drawText(card.city, 88f, 944f, cityPaint)

        val locLine = buildString {
            append(card.country)
            if (card.continent.isNotBlank()) append("  •  ${card.continent}")
        }
        val countryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = forest
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(locLine, 88f, 990f, countryPaint)

        // Score & Distance strip
        if (score != null && distanceKm != null) {
            val badgeRect = RectF(88f, 1018f, CARD_W - 88f, 1086f)
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = parchment }
            canvas.drawRoundRect(badgeRect, 18f, 18f, badgePaint)
            canvas.drawRoundRect(badgeRect, 18f, 18f, borderPaint.apply { strokeWidth = 2f })

            val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 26f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val distStr = Scoring.formatDistance(distanceKm, useMiles)
            canvas.drawText(
                "${Scoring.ratingEmoji(score)}  $score pts  •  ${Scoring.stampLabel(score)}  •  $distStr away",
                116f,
                1061f,
                badgeTextPaint,
            )
        }

        // Fact snippet
        val factY = if (score != null && distanceKm != null) 1114f else 1026f
        val factText = card.fact.ifBlank { card.hint.ifBlank { "Explore 350+ vintage postcards on the world atlas." } }
        val factPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val layout = StaticLayout.Builder.obtain(factText, 0, factText.length, factPaint, CARD_W - 176)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(3)
            .setLineSpacing(6f, 1f)
            .build()
        canvas.save()
        canvas.translate(88f, factY)
        layout.draw(canvas)
        canvas.restore()

        // Footer divider & Play Store invite
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold.let { Color.argb(120, Color.red(it), Color.green(it), Color.blue(it)) }
            strokeWidth = 2.5f
        }
        canvas.drawLine(88f, CARD_H - 120f, CARD_W - 88f, CARD_H - 120f, divPaint)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("Play WishYouWere free on Google Play", 88f, CARD_H - 78f, footerPaint)

        val linkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = terracotta
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("id=com.xx.wishyouwere", CARD_W - 88f, CARD_H - 78f, linkPaint)

        return bmp
    }
}
