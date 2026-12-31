package com.libertymp3.player.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateTest {

    private val sha256Sample = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"

    private val defaultAssets = listOf(
        assetJson("LibertyMP3-0.4.0.apk", size = 12345678, digest = "sha256:$sha256Sample"),
        assetJson("LibertyMP3-0.4.0.apk.sha256"),
        assetJson("sources.zip")
    ).joinToString(separator = ",")

    @Test
    fun versionParsingHandlesPrefixSuffixAndTwoPartTags() {
        assertEquals(AppVersion(0, 4, 0), parseAppVersion("v0.4.0"))
        assertEquals(AppVersion(0, 4, 0), parseAppVersion("V0.4.0"))
        assertEquals(AppVersion(0, 4, 0), parseAppVersion("0.4"))
        assertEquals(AppVersion(0, 4, 0), parseAppVersion("0.4.0-beta.1"))
        assertEquals(AppVersion(1, 2, 3), parseAppVersion("1.2.3+build.7"))
        assertNull(parseAppVersion("release"))
        assertNull(parseAppVersion(""))
        assertNull(parseAppVersion("0.x.0"))
    }

    @Test
    fun versionComparisonHandlesMultiDigitComponents() {
        assertTrue(AppVersion(0, 10, 0) > AppVersion(0, 9, 9))
        assertTrue(AppVersion(0, 3, 9) < AppVersion(0, 4, 0))
        assertEquals(0, AppVersion(0, 4, 0).compareTo(AppVersion(0, 4, 0)))
        assertTrue(AppVersion(1, 0, 0) > AppVersion(0, 99, 99))
    }

    @Test
    fun isNewerVersionOnlyTrueForStrictlyNewer() {
        assertTrue(isNewerVersion("v0.10.0", "0.9.9"))
        assertTrue(isNewerVersion("0.4", "0.3.9"))
        assertFalse(isNewerVersion("0.4.0", "0.4.0"))
        assertFalse(isNewerVersion("v0.3.1", "0.4.0"))
        assertFalse(isNewerVersion("not-a-version", "0.4.0"))
        assertFalse(isNewerVersion("0.5.0", "not-a-version"))
    }

    @Test
    fun parseLatestReleaseSelectsPreferredApkAndDigest() {
        val info = parseLatestRelease(
            releaseJson(
                assets = listOf(
                    assetJson("random-tool.zip"),
                    assetJson("OtherBuild-0.4.0.apk", size = 111),
                    assetJson("LibertyMP3-0.4.0.apk", size = 12345678, digest = "sha256:$sha256Sample")
                ).joinToString(separator = ",")
            )
        )!!
        assertEquals("0.4.0", info.versionName)
        assertEquals("v0.4.0", info.tagName)
        assertEquals("LibertyMP3 v0.4.0", info.title)
        assertEquals("LibertyMP3-0.4.0.apk", info.apkName)
        assertEquals("https://example.com/LibertyMP3-0.4.0.apk", info.apkUrl)
        assertEquals(12345678L, info.apkSize)
        assertEquals(sha256Sample, info.expectedSha256)
        assertEquals("Release notes", info.releaseNotes)
        assertEquals(
            "https://github.com/deaddynastydev/LibertyMP3/releases/tag/v0.4.0",
            info.releaseUrl
        )
        assertNull(info.checksumUrl)
    }

    @Test
    fun parseLatestReleaseFallsBackToAnyApkAndIgnoresNonApk() {
        val info = parseLatestRelease(
            releaseJson(
                assets = listOf(
                    assetJson("notes.txt"),
                    assetJson("build-output.apk", size = 42)
                ).joinToString(separator = ",")
            )
        )!!
        assertEquals("build-output.apk", info.apkName)
        assertEquals(42L, info.apkSize)
        assertNull(info.expectedSha256)

        val noApk = parseLatestRelease(releaseJson(assets = assetJson("notes.txt")))!!
        assertNull(noApk.apkUrl)
        assertNull(noApk.apkName)
        assertEquals(0L, noApk.apkSize)
    }

    @Test
    fun parseLatestReleaseRejectsDraftAndPrerelease() {
        assertNull(parseLatestRelease(releaseJson(draft = true)))
        assertNull(parseLatestRelease(releaseJson(prerelease = true)))
    }

    @Test
    fun parseLatestReleasePrefersMatchingSha256Asset() {
        val exact = parseLatestRelease(
            releaseJson(
                assets = listOf(
                    assetJson("LibertyMP3-0.4.0.apk", digest = "sha256:$sha256Sample"),
                    assetJson("LibertyMP3.sha256"),
                    assetJson("LibertyMP3-0.4.0.apk.sha256")
                ).joinToString(separator = ",")
            )
        )!!
        assertEquals("https://example.com/LibertyMP3-0.4.0.apk.sha256", exact.checksumUrl)

        val fallback = parseLatestRelease(
            releaseJson(
                assets = listOf(
                    assetJson("LibertyMP3-0.4.0.apk"),
                    assetJson("LibertyMP3.sha256")
                ).joinToString(separator = ",")
            )
        )!!
        assertEquals("https://example.com/LibertyMP3.sha256", fallback.checksumUrl)

        val upperDigest = parseLatestRelease(
            releaseJson(
                assets = listOf(
                    assetJson("LibertyMP3-0.4.0.apk", digest = "sha256:${sha256Sample.uppercase()}")
                ).joinToString(separator = ",")
            )
        )!!
        assertEquals(sha256Sample, upperDigest.expectedSha256)

        val badDigest = parseLatestRelease(
            releaseJson(
                assets = listOf(
                    assetJson("LibertyMP3-0.4.0.apk", digest = "sha256:nothex")
                ).joinToString(separator = ",")
            )
        )!!
        assertNull(badDigest.expectedSha256)
    }

    @Test
    fun versionNameIsNormalizedFromTag() {
        val twoPart = parseLatestRelease(releaseJson(tag = "v0.4"))!!
        assertEquals("0.4.0", twoPart.versionName)

        val suffixed = parseLatestRelease(releaseJson(tag = "0.5.0-rc.1"))!!
        assertEquals("0.5.0", suffixed.versionName)
    }

    @Test
    fun parseSha256TextHandlesCommonFormats() {
        val otherHash = "f" + "0".repeat(63)
        assertEquals(
            sha256Sample,
            parseSha256Text("$sha256Sample  LibertyMP3-0.4.0.apk", "LibertyMP3-0.4.0.apk")
        )
        assertEquals(sha256Sample, parseSha256Text("$sha256Sample\n", null))
        assertEquals(sha256Sample, parseSha256Text(sha256Sample.uppercase(), null))
        assertEquals(
            sha256Sample,
            parseSha256Text(
                "$otherHash  SomeOther-1.0.apk\n$sha256Sample  LibertyMP3-0.4.0.apk",
                "LibertyMP3-0.4.0.apk"
            )
        )
        assertEquals(
            otherHash,
            parseSha256Text(
                "$otherHash  SomeOther-1.0.apk\n$sha256Sample  LibertyMP3-0.4.0.apk",
                null
            )
        )
        assertNull(parseSha256Text("no hashes here", "LibertyMP3-0.4.0.apk"))
        assertNull(parseSha256Text("", "LibertyMP3-0.4.0.apk"))
    }

    @Test
    fun parseLatestReleaseReturnsNullForMalformedJson() {
        assertNull(parseLatestRelease("not json at all"))
        assertNull(parseLatestRelease("{"))
        assertNull(parseLatestRelease("[]"))
        assertNull(parseLatestRelease("{\"assets\": []}"))
        assertNull(parseLatestRelease(""))
    }

    private fun assetJson(name: String, size: Long = 1024L, digest: String? = null): String {
        val digestPart = if (digest != null) ", \"digest\": \"$digest\"" else ""
        return "{\"name\": \"$name\", \"browser_download_url\": \"https://example.com/$name\", " +
            "\"size\": $size$digestPart}"
    }

    private fun releaseJson(
        tag: String = "v0.4.0",
        draft: Boolean = false,
        prerelease: Boolean = false,
        assets: String = defaultAssets
    ): String {
        return """
            {
              "tag_name": "$tag",
              "name": "LibertyMP3 $tag",
              "body": "Release notes",
              "html_url": "https://github.com/deaddynastydev/LibertyMP3/releases/tag/$tag",
              "published_at": "2026-12-01T10:00:00Z",
              "draft": $draft,
              "prerelease": $prerelease,
              "assets": [$assets]
            }
        """.trimIndent()
    }
}
