package com.xx.wishyouwere.game

import android.net.Uri

sealed class DeepLinkAction {
    data class ChallengeSeed(val seedCode: String) : DeepLinkAction()
    data class OnlineRoomPin(val pin: String) : DeepLinkAction()
    data class CustomPostcardChallenge(
        val title: String,
        val clue: String,
        val lat: Double,
        val lon: Double,
    ) : DeepLinkAction()
}

object DeepLinkRouter {
    private const val SCHEME = "wishyouwere"

    fun parse(uri: Uri?): DeepLinkAction? {
        if (uri == null || !SCHEME.equals(uri.scheme, ignoreCase = true)) return null
        return when (uri.host?.lowercase()) {
            "challenge" -> {
                val code = uri.getQueryParameter("code")?.trim()?.uppercase().orEmpty()
                if (code.length >= 3) DeepLinkAction.ChallengeSeed(code.take(12)) else null
            }
            "room" -> {
                val pin = uri.getQueryParameter("pin")?.filter { it.isDigit() }.orEmpty()
                if (pin.length == 4) DeepLinkAction.OnlineRoomPin(pin) else null
            }
            "custom" -> {
                val lat = uri.getQueryParameter("lat")?.toDoubleOrNull() ?: return null
                val lon = uri.getQueryParameter("lon")?.toDoubleOrNull() ?: return null
                if (lat !in -85.0..85.0 || lon !in -180.0..180.0) return null
                val title = uri.getQueryParameter("title")?.trim().orEmpty().ifBlank { "Friend's Mystery Postcard" }
                val clue = uri.getQueryParameter("clue")?.trim().orEmpty()
                DeepLinkAction.CustomPostcardChallenge(
                    title = title.take(60),
                    clue = clue.take(180),
                    lat = lat,
                    lon = lon,
                )
            }
            else -> null
        }
    }

    private fun encodeParam(value: String): String =
        java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    fun challengeUrl(seedCode: String): String =
        "$SCHEME://challenge?code=${encodeParam(seedCode.trim().uppercase())}"

    fun roomUrl(pin: String): String =
        "$SCHEME://room?pin=${encodeParam(pin.filter { it.isDigit() })}"

    fun customPostcardUrl(title: String, clue: String, lat: Double, lon: Double): String =
        "$SCHEME://custom?title=${encodeParam(title.take(60))}&clue=${encodeParam(clue.take(180))}&lat=$lat&lon=$lon"
}
