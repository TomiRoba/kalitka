package io.github.tomiroba.kalitka

import io.github.tomiroba.kalitka.update.Release
import io.github.tomiroba.kalitka.update.Updater
import org.junit.Assert.*
import org.junit.Test

class UpdaterTest {
    @Test fun versions() {
        assertTrue(Updater.isNewer("0.2.0", "0.1.9"))
        assertTrue(Updater.isNewer("0.10.0", "0.9.0"))
        assertFalse(Updater.isNewer("0.1.0", "0.1.0"))
        assertFalse(Updater.isNewer("0.1.0", "0.1.1"))
    }

    @Test fun `redirect instead of the API`() {
        val r = Updater.releaseFromRedirect("https://github.com/TomiRoba/kalitka/releases/tag/v0.2.0")
        assertEquals(Release("0.2.0", "https://github.com/TomiRoba/kalitka/releases/download/v0.2.0/kalitka-0.2.0.apk", null), r)
        assertNull(Updater.releaseFromRedirect("https://github.com/TomiRoba/kalitka/releases"))
        assertNull(Updater.releaseFromRedirect(null))
    }

    @Test fun release() {
        val json = """{"tag_name":"v1.2.3","assets":[
            {"name":"notes.txt","browser_download_url":"x"},
            {"name":"kalitka-1.2.3.apk","browser_download_url":"https://e/k.apk","digest":"sha256:ab"}]}"""
        assertEquals(Release("1.2.3", "https://e/k.apk", "ab"), Updater.parseRelease(json))
        assertNull(Updater.parseRelease("""{"tag_name":"v1","assets":[]}"""))
    }
}
