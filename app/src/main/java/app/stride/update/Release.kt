package app.stride.update

import org.json.JSONObject

/** A published release with an APK attached. */
data class Release(val version: String, val apkUrl: String, val size: Long, val sha256: String?)

object Releases {
    const val REPO = "linux-pilot/stride"
    const val LATEST_URL = "https://api.github.com/repos/$REPO/releases/latest"

    /** Reads GitHub's "latest release" answer. Null when it has no APK. */
    fun parse(json: String): Release? {
        val root = JSONObject(json)
        if (root.optBoolean("draft") || root.optBoolean("prerelease")) return null
        val assets = root.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            if (!asset.getString("name").endsWith(".apk")) continue
            return Release(
                version = root.getString("tag_name").removePrefix("v"),
                apkUrl = asset.getString("browser_download_url"),
                size = asset.getLong("size"),
                sha256 = asset.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"),
            )
        }
        return null
    }

    /** True when [candidate] ("1.2.0", "v1.10") is a later version than [current]. Anything unreadable is not newer. */
    fun isNewer(candidate: String, current: String): Boolean {
        val a = numbers(candidate) ?: return false
        val b = numbers(current) ?: return true
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun numbers(version: String): List<Int>? =
        version.removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: return null }
}
