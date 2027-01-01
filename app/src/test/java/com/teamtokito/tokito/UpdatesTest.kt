package com.teamtokito.tokito

import com.teamtokito.tokito.update.Updates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {
    private val sha = "ea348fe14bcc63077f82e3a38c4e9e217e071191d9a0197791eebcf741a15e48"
    private fun json(
        tag: String = "v1.6.0", draft: Boolean = false, digest: String = "sha256:$sha",
        url: String = "https://github.com/NandiVardhan2007/Tokito/releases/download/v1.6.0/tokito-v1.6.0.apk"
    ) = """{"tag_name":"$tag","draft":$draft,"prerelease":false,"body":"## New\\n- **Chat:** the [AI](https://x.y) writes\\n| a | b |\\n- Faster",
        "assets":[{"name":"tokito-v1.6.0.apk.sha256","size":84,"digest":"sha256:$sha","browser_download_url":"$url.sha256"},
                  {"name":"tokito-v1.6.0.apk","size":68715111,"digest":"$digest","browser_download_url":"$url"}]}""".replace("\\\\n", "\\n")

    @Test fun readsARelease() {
        val r = Updates.parse(json())!!
        assertEquals("1.6.0", r.version)
        assertEquals(listOf("Chat: the AI writes", "Faster"), r.changes)
        assertEquals(68_715_111L, r.apk.bytes)
        assertEquals(sha, r.apk.sha256)
    }

    @Test fun refusesWhatItCannotTrust() {
        assertNull(Updates.parse(json(draft = true)))
        assertNull(Updates.parse(json(digest = "null")))
        assertNull(Updates.parse(json(url = "https://evil.example/tokito-v1.6.0.apk")))
        assertNull(Updates.parse(json(url = "http://github.com/NandiVardhan2007/Tokito/releases/download/v1.6.0/tokito-v1.6.0.apk")))
        assertNull(Updates.parse(json(tag = "v1.7.0"))) // no APK of that version
        assertNull(Updates.parse(json(tag = "../x")))
        assertNull(Updates.parse("not json"))
    }

    @Test fun comparesVersionsAsNumbers() {
        assertTrue(Updates.isNewer("1.10.0", "1.9.9"))
        assertTrue(Updates.isNewer("2.0.0", "1.9.9"))
        assertFalse(Updates.isNewer("1.5.2", "1.5.2"))
        assertFalse(Updates.isNewer("1.5.1", "1.5.2"))
        assertFalse(Updates.isNewer("newest", "1.5.2"))
    }
}
