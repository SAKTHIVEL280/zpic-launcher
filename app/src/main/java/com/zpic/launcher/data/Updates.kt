package com.zpic.launcher.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** A newer Zpic, published on GitHub, that this phone can move to. */
@Serializable
data class Update(
    val version: String,
    /** The release notes, as written on GitHub (Markdown). */
    val notes: String,
    /** The release's page, for reading it or installing by hand. */
    val page: String,
    val apkUrl: String,
    val size: Long,
    /** The APK's SHA-256 as GitHub reports it, in hex; null when GitHub gave none. */
    val sha256: String? = null,
    val beta: Boolean,
)

/**
 * Finding and fetching Zpic updates from the project's GitHub releases. No account, no tracking: the only requests
 * are GitHub's public release list and, when asked, the APK itself.
 */
object Updates {
    const val REPO = "SAKTHIVEL280/zpic-launcher"
    const val RELEASES_API = "https://api.github.com/repos/$REPO/releases?per_page=20"
    const val RELEASES_PAGE = "https://github.com/$REPO/releases"

    @Serializable
    private class Asset(
        val name: String = "",
        @SerialName("browser_download_url") val url: String = "",
        val size: Long = 0,
        val digest: String? = null,
    )

    @Serializable
    private class Release(
        @SerialName("tag_name") val tag: String = "",
        val body: String? = null,
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        @SerialName("html_url") val page: String = "",
        val assets: List<Asset> = emptyList(),
    )

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** A test version ("1.8.0-beta.5") rather than a stable one. */
    fun isBeta(version: String) = '-' in version.substringBefore('+')

    /**
     * Orders two versions the semantic-versioning way: numbers part by part, a test version before its stable one
     * (1.8.0-beta.5 < 1.8.0), and test labels compared part by part with numbers as numbers (beta.10 > beta.9).
     * A leading "v" is ignored.
     */
    fun compare(a: String, b: String): Int {
        fun split(v: String): Pair<List<String>, List<String>> {
            val bare = v.trim().removePrefix("v").removePrefix("V").substringBefore('+')
            val core = bare.substringBefore('-').split('.').filter { it.isNotEmpty() }
            val pre = if ('-' in bare) bare.substringAfter('-').split('.').filter { it.isNotEmpty() } else emptyList()
            return core to pre
        }
        val (ca, pa) = split(a)
        val (cb, pb) = split(b)
        for (i in 0 until maxOf(ca.size, cb.size)) {
            val x = ca.getOrNull(i)?.toLongOrNull() ?: 0
            val y = cb.getOrNull(i)?.toLongOrNull() ?: 0
            if (x != y) return x.compareTo(y)
        }
        if (pa.isEmpty() && pb.isEmpty()) return 0
        if (pa.isEmpty()) return 1
        if (pb.isEmpty()) return -1
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val x = pa.getOrNull(i) ?: return -1
            val y = pb.getOrNull(i) ?: return 1
            val nx = x.toLongOrNull()
            val ny = y.toLongOrNull()
            val c = when {
                nx != null && ny != null -> nx.compareTo(ny)
                nx != null -> -1
                ny != null -> 1
                else -> x.compareTo(y)
            }
            if (c != 0) return c
        }
        return 0
    }

    /**
     * The newest release in GitHub's release list [releasesJson] that is newer than [current] and has an APK, or
     * null when there's none. Drafts are skipped; test versions only count when [betas] is on.
     */
    fun pick(releasesJson: String, current: String, betas: Boolean): Update? {
        val releases = runCatching { json.decodeFromString(ListSerializer(Release.serializer()), releasesJson) }.getOrNull() ?: return null
        return releases.asSequence()
            .filter { !it.draft && it.tag.isNotBlank() }
            .map { it to it.tag.removePrefix("v") }
            .filter { (r, version) -> betas || !(r.prerelease || isBeta(version)) }
            .filter { (_, version) -> compare(version, current) > 0 }
            .mapNotNull { (r, version) ->
                val apk = r.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) && it.url.startsWith("https://") } ?: return@mapNotNull null
                Update(
                    version = version,
                    notes = r.body.orEmpty().trim(),
                    page = r.page.ifBlank { "$RELEASES_PAGE/tag/${r.tag}" },
                    apkUrl = apk.url,
                    size = apk.size,
                    sha256 = apk.digest?.takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")?.lowercase(),
                    beta = r.prerelease || isBeta(version),
                )
            }
            .maxWithOrNull { x, y -> compare(x.version, y.version) }
    }

    /** GitHub's release list, as JSON. Throws [IOException] when it can't be reached. */
    fun fetchReleases(url: String = RELEASES_API): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 20_000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "Zpic-Launcher")
            if (c.responseCode != 200) throw IOException("GitHub answered ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    /** Why a download was refused. */
    class BadDownload(message: String) : IOException(message)

    /**
     * Downloads [update]'s APK to [to], reporting progress from 0 to 1 (throw from [progress] to stop), and checks it is exactly what GitHub
     * published (size and SHA-256) before keeping it. A failed or cancelled download leaves nothing behind.
     */
    fun download(update: Update, to: File, progress: (Float) -> Unit = {}) {
        val part = File(to.path + ".part")
        try {
            val c = URL(update.apkUrl).openConnection()
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.setRequestProperty("User-Agent", "Zpic-Launcher")
            if (c is HttpURLConnection && c.responseCode != 200) throw IOException("GitHub answered ${c.responseCode}")
            val total = update.size.takeIf { it > 0 } ?: c.contentLengthLong
            val sha = MessageDigest.getInstance("SHA-256")
            var done = 0L
            c.getInputStream().use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        sha.update(buf, 0, n)
                        done += n
                        if (total > 0) progress((done.toFloat() / total).coerceAtMost(1f))
                    }
                }
            }
            if (update.size > 0 && done != update.size) throw BadDownload("The download was incomplete")
            val hex = sha.digest().joinToString("") { "%02x".format(it) }
            if (update.sha256 != null && hex != update.sha256) throw BadDownload("The download didn't match the published file")
            to.delete()
            if (!part.renameTo(to)) throw IOException("Couldn't save the download")
        } finally {
            part.delete()
        }
    }
}
