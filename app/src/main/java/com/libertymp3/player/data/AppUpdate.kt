package com.libertymp3.player.data

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import java.io.File

/**
 * Pure models and parsing helpers for GitHub release based app updates. No Android
 * dependencies so the logic stays unit-testable on the JVM.
 */

/** Semantic version with three numeric components; suffixes like "-beta.1" are ignored. */
data class AppVersion(val major: Int, val minor: Int, val patch: Int) : Comparable<AppVersion> {

    override fun compareTo(other: AppVersion): Int =
        compareValuesBy(this, other, AppVersion::major, AppVersion::minor, AppVersion::patch)

    override fun toString(): String = "$major.$minor.$patch"
}

/** Parses tags like "v0.4.0", "0.4" or "0.4.0-beta.1"; null when there is no numeric core. */
fun parseAppVersion(tag: String): AppVersion? {
    var core = tag.trim()
    if (core.startsWith("v", ignoreCase = true)) core = core.substring(1)
    val suffixStart = core.indexOfFirst { !it.isDigit() && it != '.' }
    if (suffixStart >= 0) core = core.substring(0, suffixStart)
    if (core.isEmpty()) return null
    val parts = core.split('.')
    if (parts.size > 3) return null
    val numbers = mutableListOf<Int>()
    for (part in parts) {
        numbers += part.toIntOrNull() ?: return null
    }
    while (numbers.size < 3) numbers += 0
    return AppVersion(numbers[0], numbers[1], numbers[2])
}

/** True only when [latest] parses to a strictly higher version than [current]. */
fun isNewerVersion(latest: String, current: String): Boolean {
    val latestVersion = parseAppVersion(latest) ?: return false
    val currentVersion = parseAppVersion(current) ?: return false
    return latestVersion > currentVersion
}

/** "v0.4" -> "0.4.0", "0.5.0-rc.1" -> "0.5.0"; falls back to the tag without the v prefix. */
internal fun normalizeVersionName(tag: String): String {
    parseAppVersion(tag)?.let { return it.toString() }
    return tag.trim().removePrefix("v").removePrefix("V")
}

enum class UpdateError {
    NETWORK,
    NO_RELEASE,
    NO_APK,
    CHECKSUM_MISMATCH,
    DOWNLOAD,
    SIGNATURE_MISMATCH,
    INSTALL,
    UNKNOWN
}

sealed class UpdateCheckResult {
    data class Available(val info: UpdateReleaseInfo) : UpdateCheckResult()
    data class UpToDate(val latestVersion: String?) : UpdateCheckResult()
    data class Failure(val error: UpdateError) : UpdateCheckResult()
}

sealed class UpdateDownloadResult {
    data class Success(val file: File) : UpdateDownloadResult()
    data class Failure(val error: UpdateError) : UpdateDownloadResult()
}

data class UpdateReleaseInfo(
    val versionName: String,
    val tagName: String,
    val title: String,
    val releaseNotes: String?,
    val releaseUrl: String?,
    val publishedAt: String?,
    val apkUrl: String?,
    val apkName: String?,
    val apkSize: Long,
    val expectedSha256: String?,
    val checksumUrl: String?
)

internal const val APK_SUFFIX = ".apk"
private const val CHECKSUM_SUFFIX = ".sha256"
private const val LIBERTY_ASSET_PREFIX = "LibertyMP3"
private const val SHA256_DIGEST_PREFIX = "sha256:"
private const val SHA256_HEX_LENGTH = 64

private val SHA256_TOKEN = Regex("(?<![0-9a-fA-F])[0-9a-fA-F]{64}(?![0-9a-fA-F])")

private data class ReleaseAsset(
    val name: String,
    val url: String,
    val size: Long,
    val digest: String?
)

/** Parses the JSON body of GitHub's "releases/latest" endpoint; null when unusable. */
fun parseLatestRelease(json: String): UpdateReleaseInfo? = try {
    parseLatestReleaseInternal(json)
} catch (e: Exception) {
    null
}

private fun parseLatestReleaseInternal(json: String): UpdateReleaseInfo? {
    if (json.isBlank()) return null
    val release = JsonParser.parseString(json) as? JsonObject ?: return null
    if (release.boolean("draft") || release.boolean("prerelease")) return null
    val tagName = release.string("tag_name") ?: return null

    val assets = release.array("assets").mapNotNull { asset ->
        val name = asset.string("name") ?: return@mapNotNull null
        val url = asset.string("browser_download_url") ?: return@mapNotNull null
        ReleaseAsset(
            name = name,
            url = url,
            size = asset.long("size"),
            digest = parseAssetDigest(asset.string("digest"))
        )
    }

    val apkAssets = assets.filter { it.name.endsWith(APK_SUFFIX, ignoreCase = true) }
    val apk = apkAssets.firstOrNull { it.name.startsWith(LIBERTY_ASSET_PREFIX, ignoreCase = true) }
        ?: apkAssets.firstOrNull()

    val checksumAssets = assets.filter { it.name.endsWith(CHECKSUM_SUFFIX, ignoreCase = true) }
    val checksum = checksumAssets
        .firstOrNull { apk != null && it.name.equals("${apk.name}$CHECKSUM_SUFFIX", ignoreCase = true) }
        ?: checksumAssets.firstOrNull { it.name.startsWith(LIBERTY_ASSET_PREFIX, ignoreCase = true) }
        ?: checksumAssets.firstOrNull {
            apk != null && it.name.startsWith(apk.name.substringBeforeLast('.'), ignoreCase = true)
        }

    return UpdateReleaseInfo(
        versionName = normalizeVersionName(tagName),
        tagName = tagName,
        title = release.string("name") ?: tagName,
        releaseNotes = release.string("body"),
        releaseUrl = release.string("html_url"),
        publishedAt = release.string("published_at"),
        apkUrl = apk?.url,
        apkName = apk?.name,
        apkSize = apk?.size ?: 0L,
        expectedSha256 = apk?.digest,
        checksumUrl = checksum?.url
    )
}

/** Accepts "sha256:<hex>" (or a bare hex digest) only when the hex part is 64 hex chars. */
private fun parseAssetDigest(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val hex = if (raw.startsWith(SHA256_DIGEST_PREFIX, ignoreCase = true)) {
        raw.substring(SHA256_DIGEST_PREFIX.length)
    } else {
        raw
    }
    val trimmed = hex.trim()
    if (trimmed.length != SHA256_HEX_LENGTH) return null
    if (!trimmed.all(::isHexDigit)) return null
    return trimmed.lowercase()
}

private fun isHexDigit(c: Char): Boolean = c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F'

/**
 * Extracts the first 64-hex token from a checksum file. When [apkFileName] is given, a
 * line mentioning that file is preferred (GNU coreutils "hash  filename" format).
 */
fun parseSha256Text(text: String, apkFileName: String?): String? {
    if (text.isBlank()) return null
    if (apkFileName != null) {
        text.lineSequence().forEach { line ->
            if (line.contains(apkFileName, ignoreCase = true)) {
                SHA256_TOKEN.find(line)?.let { return it.value.lowercase() }
            }
        }
    }
    return SHA256_TOKEN.find(text)?.value?.lowercase()
}

private fun JsonObject.string(key: String): String? =
    (get(key) as? JsonPrimitive)?.asString

private fun JsonObject.boolean(key: String): Boolean =
    (get(key) as? JsonPrimitive)?.asBoolean ?: false

private fun JsonObject.long(key: String): Long =
    (get(key) as? JsonPrimitive)?.asLong ?: 0L

private fun JsonObject.array(key: String): List<JsonObject> =
    (get(key) as? JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()
