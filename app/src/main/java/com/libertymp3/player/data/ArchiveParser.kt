package com.libertymp3.player.data

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Pure Kotlin parsing / URL helpers for the Internet Archive APIs.
 * Kept free of Android dependencies so it can be unit-tested on the JVM.
 */
object ArchiveParser {

    const val ARCHIVE_BASE = "https://archive.org"

    private data class FileCandidate(
        val index: Int,
        val json: JsonObject,
        val name: String,
        val baseKey: String,
        val rank: Int,
    )

    fun parseSearch(body: String): List<ArchiveItem> {
        val root = runCatching { JsonParser.parseString(body).asJsonObject }.getOrNull() ?: return emptyList()
        val response = root.getAsJsonObject("response") ?: return emptyList()
        val docs = response.getAsJsonArray("docs") ?: return emptyList()
        return docs.mapNotNull { element ->
            val obj = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val identifier = obj.stringOrNull("identifier") ?: return@mapNotNull null
            ArchiveItem(
                identifier = identifier,
                title = obj.stringOrNull("title") ?: identifier,
                creator = obj.stringOrNull("creator"),
                year = obj.stringOrNull("year"),
                downloads = obj.stringOrNull("downloads")?.toLongOrNull(),
            )
        }
    }

    fun parseTracks(
        item: ArchiveItem,
        metadataJson: String,
        limit: Int = 4,
    ): List<Track> {
        val root = runCatching { JsonParser.parseString(metadataJson).asJsonObject }.getOrNull()
            ?: return emptyList()
        val metadata = root.getAsJsonObject("metadata")
        val files = root.getAsJsonArray("files") ?: return emptyList()

        val itemTitle = metadata?.stringOrNull("title")?.takeIf { it.isNotBlank() } ?: item.title
        val itemCreator = metadata?.stringOrNull("creator")?.takeIf { it.isNotBlank() } ?: item.creator
        val license = metadata?.stringOrNull("licenseurl")?.takeIf { it.startsWith("http", ignoreCase = true) }

        val candidates = mutableListOf<FileCandidate>()
        files.forEachIndexed { index, element ->
            val obj = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEachIndexed
            if (obj.stringOrNull("private").equals("true", ignoreCase = true)) return@forEachIndexed
            val name = obj.stringOrNull("name")?.trim()?.takeIf { it.isNotEmpty() } ?: return@forEachIndexed
            if (name.startsWith("__") || name.endsWith(".zip", ignoreCase = true)) return@forEachIndexed
            val format = obj.stringOrNull("format").orEmpty()
            val rank = audioRank(format) ?: return@forEachIndexed
            val baseKey = name.substringAfterLast('/').substringBeforeLast('.').lowercase(Locale.ROOT)
            if (baseKey.isBlank()) return@forEachIndexed
            candidates += FileCandidate(index, obj, name, baseKey, rank)
        }

        // Choose the best (lowest rank) format for each logical track, keeping the
        // original album order from the metadata file list.
        val bestPerTrack = LinkedHashMap<String, FileCandidate>()
        candidates.sortedWith(compareBy<FileCandidate> { it.index }.thenBy { it.rank }).forEach { candidate ->
            val existing = bestPerTrack[candidate.baseKey]
            if (existing == null || candidate.rank < existing.rank) {
                bestPerTrack[candidate.baseKey] = candidate
            }
        }

        val ordered = bestPerTrack.values.sortedBy { it.index }.take(limit)
        return ordered.map { candidate ->
            val file = candidate.json
            val displayName = candidate.name.substringAfterLast('/').substringBeforeLast('.')
            val title = file.stringOrNull("title")?.takeIf { it.isNotBlank() }
                ?: cleanFileName(displayName).ifBlank { itemTitle }
            val artist = file.stringOrNull("artist")?.takeIf { it.isNotBlank() }
                ?: file.stringOrNull("creator")?.takeIf { it.isNotBlank() }
                ?: itemCreator?.takeIf { it.isNotBlank() }
                ?: "Internet Archive"
            Track(
                id = "${item.identifier}/${candidate.name}",
                title = title.trim(),
                artist = artist.trim(),
                album = itemTitle.trim(),
                identifier = item.identifier,
                fileName = candidate.name,
                streamUrl = buildStreamUrl(item.identifier, candidate.name),
                pageUrl = buildPageUrl(item.identifier),
                artworkUrl = buildArtworkUrl(item.identifier),
                durationMs = parseDurationMs(file.stringOrNull("length")),
                licenseUrl = file.stringOrNull("licenseurl")?.takeIf { it.startsWith("http", true) } ?: license,
            )
        }
    }

    fun parseDurationMs(raw: String?): Long? {
        val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return try {
            if (text.contains(':')) {
                val parts = text.split(':').map { it.trim().toDouble() }
                if (parts.any { it.isNaN() || it < 0 }) return null
                var seconds = 0.0
                parts.forEach { seconds = seconds * 60.0 + it }
                (seconds * 1000.0).roundToLong()
            } else {
                val seconds = text.toDouble()
                if (seconds.isNaN() || seconds < 0) null else (seconds * 1000.0).roundToLong()
            }
        } catch (_: NumberFormatException) {
            null
        }
    }

    fun buildStreamUrl(identifier: String, fileName: String): String {
        val encodedPath = fileName.split('/').joinToString("/") { encodeSegment(it) }
        return "$ARCHIVE_BASE/download/${encodeSegment(identifier)}/$encodedPath"
    }

    fun buildPageUrl(identifier: String): String =
        "$ARCHIVE_BASE/details/${encodeSegment(identifier)}"

    fun buildArtworkUrl(identifier: String): String =
        "$ARCHIVE_BASE/services/img/${encodeSegment(identifier)}"

    private fun encodeSegment(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun audioRank(format: String): Int? {
        val f = format.lowercase(Locale.ROOT)
        return when {
            f.contains("mp3") && !f.contains("zip") -> 0
            f.contains("ogg") || f.contains("opus") -> 1
            f.contains("flac") -> 2
            else -> null
        }
    }

    private fun cleanFileName(name: String): String =
        name.replace('_', ' ').replace(Regex("\\s+"), " ").trim()

    private fun JsonObject.stringOrNull(key: String): String? =
        get(key)?.asFlexibleString()

    private fun JsonElement.asFlexibleString(): String? {
        if (isJsonNull) return null
        if (isJsonPrimitive) return runCatching { asString }.getOrNull()
        if (isJsonArray) {
            val arr = asJsonArray
            val values = arr.mapNotNull { el ->
                if (el.isJsonPrimitive) runCatching { el.asString }.getOrNull() else null
            }.filter { it.isNotBlank() }
            return values.take(3).joinToString(", ").takeIf { it.isNotBlank() }
        }
        if (isJsonObject) {
            val obj = asJsonObject
            return obj.stringOrNull("name") ?: obj.stringOrNull("title")
        }
        return null
    }

    @Suppress("unused")
    private fun JsonArray.firstString(): String? =
        firstOrNull()?.takeIf { it.isJsonPrimitive }?.asString
}
