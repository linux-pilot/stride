package app.stride.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleasesTest {
    private fun json(tag: String, assets: String, extra: String = "") =
        """{"tag_name":"$tag","draft":false,"prerelease":false,$extra"assets":[$assets]}"""

    private val apk = """{"name":"stride-1.1.0.apk","size":4096,"browser_download_url":"https://github.com/x/stride-1.1.0.apk","digest":"sha256:abc123"}"""

    @Test fun readsTheApk() {
        val release = Releases.parse(json("v1.1.0", """{"name":"notes.txt","size":1,"browser_download_url":"u"},$apk"""))!!
        assertEquals(Release("1.1.0", "https://github.com/x/stride-1.1.0.apk", 4096, "abc123"), release)
    }

    @Test fun noDigestIsFine() {
        val release = Releases.parse(json("v1.1.0", apk.replace(""","digest":"sha256:abc123"""", "")))!!
        assertNull(release.sha256)
    }

    @Test fun ignoresReleasesWithoutApkAndPrereleases() {
        assertNull(Releases.parse(json("v1.1.0", "")))
        assertNull(Releases.parse(json("v1.1.0", apk).replace(""""prerelease":false""", """"prerelease":true""")))
    }

    @Test fun comparesVersionsByNumber() {
        assertTrue(Releases.isNewer("1.0.1", "1.0.0"))
        assertTrue(Releases.isNewer("v1.10.0", "1.9.9"))
        assertTrue(Releases.isNewer("2", "1.9"))
        assertFalse(Releases.isNewer("1.0.0", "1.0.0"))
        assertFalse(Releases.isNewer("1.0", "1.0.0"))
        assertFalse(Releases.isNewer("0.9.0", "1.0.0"))
        assertFalse(Releases.isNewer("nightly", "1.0.0"))
        assertTrue(Releases.isNewer("1.0.1", "1.0.0-debug"))
    }
}
