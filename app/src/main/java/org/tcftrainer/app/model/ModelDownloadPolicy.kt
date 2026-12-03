package org.tcftrainer.app.model

import java.net.URL
import java.util.Locale

/** Network boundary for the curated public Hugging Face file downloader. */
internal object ModelDownloadPolicy {
    private val redirectStatusCodes = setOf(301, 302, 303, 307, 308)

    /**
     * Hugging Face serves file bytes from huggingface.co and its documented hf.co CDN/Xet hosts.
     * The initial URL is assembled from the fixed catalogue; every redirect is checked separately.
     */
    fun isAllowedUrl(url: URL): Boolean {
        val host = url.host.lowercase(Locale.ROOT).removeSuffix(".")
        val allowedHost = host == "huggingface.co" || host.endsWith(".huggingface.co") ||
            host == "hf.co" || host.endsWith(".hf.co")
        return url.protocol.equals("https", ignoreCase = true) &&
            url.userInfo == null &&
            (url.port == -1 || url.port == 443) &&
            allowedHost
    }

    fun isRedirectStatus(code: Int): Boolean = code in redirectStatusCodes
}
