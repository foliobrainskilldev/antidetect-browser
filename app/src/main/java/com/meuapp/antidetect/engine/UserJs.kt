package com.meuapp.antidetect.engine

import com.meuapp.antidetect.data.Profile

/** Gera o user.js que o Gecko lê ao iniciar o processo do perfil. */
object UserJs {

    private fun q(v: String) =
        "\"" + v.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    /** socksLocalPort != null: o Gecko fala com o relay local em vez do proxy remoto */
    fun build(p: Profile, socksLocalPort: Int? = null): String = buildString {
        fun bool(k: String, v: Boolean) = appendLine("user_pref(\"$k\", $v);")
        fun int(k: String, v: Int) = appendLine("user_pref(\"$k\", $v);")
        fun str(k: String, v: String) = appendLine("user_pref(\"$k\", ${q(v)});")

        // WebRTC
        bool("media.peerconnection.enabled", !p.blockWebRtc)
        if (!p.blockWebRtc) {
            bool("media.peerconnection.ice.default_address_only", true)
            bool("media.peerconnection.ice.no_host", true)
        }

        // Fingerprint
        bool("privacy.resistFingerprinting", p.resistFingerprinting)

        // Identidade (só sem RFP, que uniformiza tudo)
        val id = p.identity()
        if (!p.resistFingerprinting && id != null) {
            int("dom.maxHardwareConcurrency", id.cores)
        }

        // Anti-vazamento
        bool("geo.enabled", false)
        bool("network.dns.disablePrefetch", true)
        bool("network.prefetch-next", false)
        bool("network.predictor.enabled", false)
        int("network.trr.mode", 5)

        // Proxy
        when (p.proxyType) {
            "HTTP" -> {
                int("network.proxy.type", 1)
                str("network.proxy.http", p.proxyHost)
                int("network.proxy.http_port", p.proxyPort)
                str("network.proxy.ssl", p.proxyHost)
                int("network.proxy.ssl_port", p.proxyPort)
                bool("network.proxy.share_proxy_settings", true)
                str("network.proxy.no_proxies_on", "")
            }
            "SOCKS5" -> {
                int("network.proxy.type", 1)
                if (socksLocalPort != null) {
                    str("network.proxy.socks", "127.0.0.1")
                    int("network.proxy.socks_port", socksLocalPort)
                } else {
                    str("network.proxy.socks", p.proxyHost)
                    int("network.proxy.socks_port", p.proxyPort)
                }
                int("network.proxy.socks_version", 5)
                bool("network.proxy.socks_remote_dns", true)
                str("network.proxy.no_proxies_on", "")
            }
            else -> int("network.proxy.type", 0)
        }

        // Idioma
        if (p.language.isNotBlank()) {
            val base = p.language.substringBefore('-')
            str("intl.accept_languages", "${p.language}, $base")
        }
    }
}
