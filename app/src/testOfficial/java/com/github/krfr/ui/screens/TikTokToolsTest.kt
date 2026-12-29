package com.github.krfr.ui.screens

import com.github.krfr.manager.AppSupport
import com.github.krfr.manager.AppSupport.Policy
import org.junit.Assert.*
import org.junit.Test
import java.net.UnknownHostException

class TikTokToolsTest {
    private fun site(code: Int) = Reach(WEB, diagnose(true, false) { code }, 42)
    private val address = "https://www.tiktok.com/@user.123/video/6718335390845095173"

    @Test fun missingPageDoesNotMeanOffline() {
        for (code in listOf(404, 405, 410)) {
            assertEquals(Verdict.PATH, site(code).result.verdict)
            assertEquals(Summary.RESPONDED, summarize(listOf(site(code), site(200))))
            assertEquals(Summary.HTTP_ONLY, summarize(listOf(site(code), site(code))))
        }
    }

    @Test fun evenRejectionIsAnHttpReplyNotPlayback() {
        assertEquals(Summary.HTTP_ONLY, summarize(listOf(site(403), site(503))))
        assertEquals(Summary.RESPONDED, summarize(listOf(site(302), site(429))))
    }

    @Test fun failedDomainDoesNotHideOtherResponses() {
        val failed = Reach(SUPPORT, diagnose(true, false) { throw UnknownHostException() }, 1)
        assertEquals(Summary.PARTIAL, summarize(listOf(failed, site(404))))
        assertEquals(Summary.UNCONFIRMED, summarize(listOf(failed, failed)))
        assertEquals(Summary.UNCONFIRMED, summarize(emptyList()))
    }

    @Test fun shareTextIsCleanedWithoutChangingTheId() {
        val post = requireNotNull(TikTokLinks.parse("分享 $address?_r=1&share_id=foo#detail 看看"))
        assertEquals(address, post.url)
        assertEquals("6718335390845095173", post.id)
        assertEquals("https://www.tiktok.com/@user.123", post.profile)
        assertEquals(Kind.VIDEO, post.kind)
    }

    @Test fun photoAndProfileHaveDifferentActions() {
        val photo = requireNotNull(TikTokLinks.parse(address.replace("video", "photo")))
        assertEquals(Kind.PHOTO, photo.kind)
        assertEquals(photo.profile, TikTokLinks.parse("@user.123")?.url)
        assertNull(TikTokLinks.parse("@user.123")?.id)
    }

    @Test fun rejectsUntrustedUrlsAndMalformedIds() {
        listOf("http://www.tiktok.com/@user", "https://tiktok.com.bad.test/@u", "https://bad@tiktok.com/@u",
            "https://tiktok.com:9000/@u", "https://www.tiktok.com/@u/video/notanid", "https://example.org/",
            "https://www.tiktok.com/%2e%2e/@u", "https://www.tiktok.com/@u/../@admin", "@a..b").forEach {
            assertNull(it, TikTokLinks.parse(it))
        }
    }

    @Test fun shortLinksStayOnAllowedDomains() {
        for (url in listOf("https://vm.tiktok.com/abcDe/", "https://vt.tiktok.com/abcDe/", "https://www.tiktok.com/t/abcDe/")) {
            val post = requireNotNull(TikTokLinks.parse("$url?track=1"))
            val resolved = TikTokLinks.expand(post) { assertEquals(url, it); "$address?share_id=secret" }
            assertEquals(address, resolved?.url)
            assertNull(TikTokLinks.expand(post) { "https://example.org/@user" })
            assertNull(TikTokLinks.expand(post) { "http://www.tiktok.com/@user" })
        }
    }

    @Test fun redirectLoopsAndLongChainsStop() {
        val post = requireNotNull(TikTokLinks.parse("https://vt.tiktok.com/abcd/"))
        var calls = 0
        assertNull(TikTokLinks.expand(post) { calls++; it })
        assertEquals(1, calls)
        calls = 0
        assertNull(TikTokLinks.expand(post) { "https://vt.tiktok.com/abcd${++calls}" })
        assertEquals(4, calls)
    }

    @Test fun profilesAndCanonicalVideosNeedNoRedirects() {
        val post = requireNotNull(TikTokLinks.parse(address))
        assertSame(post, TikTokLinks.expand(post) { error("no call") })
    }

    @Test fun backgroundPolicyIsScopedToMeteredUsage() {
        assertEquals(Policy.DEFAULT, AppSupport.policy(0, false))
        assertEquals(Policy.SAVER, AppSupport.policy(0, true))
        assertEquals(Policy.DENIED, AppSupport.policy(1, false))
        assertEquals(Policy.EXEMPT, AppSupport.policy(4, true))
        assertEquals(Policy.UNKNOWN, AppSupport.policy(-1, true))
    }

    @Test fun unsupportedWorkerRequestsAreRejectedBeforeBinder() {
        assertThrows(IllegalArgumentException::class.java) { AppSupport.run(-1, 10000, 1) }
        assertThrows(IllegalArgumentException::class.java) { AppSupport.run(3, 10000, 1) }
        assertThrows(IllegalArgumentException::class.java) { AppSupport.run(0, 2000, 1) }
        assertThrows(IllegalArgumentException::class.java) { AppSupport.run(0, 10000, 2) }
    }
}
