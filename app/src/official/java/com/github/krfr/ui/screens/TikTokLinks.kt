package com.github.krfr.ui.screens

import java.net.URI

internal enum class Kind { SHORT, PROFILE, VIDEO, PHOTO }

internal data class Post(val url: String, val kind: Kind, val author: String? = null, val id: String? = null) {
    val profile get() = author?.let { "https://www.tiktok.com/@$it" }
}

internal object TikTokLinks {
    private val share = Regex("""https://[^\s<>"“”。，、！]+""", RegexOption.IGNORE_CASE)
    private val path = Regex("""/@([A-Za-z0-9._]{1,24})(?:/(video|photo)/([0-9]{6,22}))?/?""")
    private val token = Regex("""/[a-zA-Z0-9_-]{4,80}/?""")

    fun parse(text: String): Post? {
        val input = text.take(4096).trim()
        val address = if (input.startsWith("@") && !input.contains('/')) "https://www.tiktok.com/$input"
            else share.find(input)?.value?.trimEnd('.', ',', ';', ')', ']', '）', '!', '》') ?: return null
        return exact(address)
    }

    private fun exact(address: String): Post? {
        val uri = runCatching { URI(address) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", true) || uri.rawUserInfo != null || uri.port != -1 ||
            uri.rawAuthority != uri.host) return null
        val host = uri.host?.lowercase() ?: return null
        val route = uri.rawPath ?: return null
        if (host == "vt.tiktok.com" || host == "vm.tiktok.com") {
            if (!token.matches(route)) return null
            return Post("https://$host$route", Kind.SHORT)
        }
        if (host !in setOf("www.tiktok.com", "tiktok.com", "m.tiktok.com")) return null
        if (route.startsWith("/t/") && token.matches(route.removePrefix("/t")))
            return Post("https://www.tiktok.com$route", Kind.SHORT)
        val match = path.matchEntire(route) ?: return null
        val (name, type, number) = match.destructured
        if (name.endsWith('.') || ".." in name) return null
        val kind = when (type) {
            "video" -> Kind.VIDEO
            "photo" -> Kind.PHOTO
            else -> Kind.PROFILE
        }
        return Post("https://www.tiktok.com" + route.trimEnd('/'), kind, name, number.ifBlank { null })
    }

    /** Follow only public TikTok routes. Never forward tracking parameters or opaque redirects. */
    fun expand(post: Post, location: (String) -> String?): Post? {
        var current = post
        val seen = mutableSetOf<String>()
        repeat(4) {
            if (current.kind != Kind.SHORT) return current
            if (!seen.add(current.url)) return null
            val target = location(current.url) ?: return null
            val next = runCatching { URI(current.url).resolve(target).toString() }.getOrNull() ?: return null
            current = exact(next) ?: return null
        }
        return current.takeUnless { it.kind == Kind.SHORT }
    }
}
