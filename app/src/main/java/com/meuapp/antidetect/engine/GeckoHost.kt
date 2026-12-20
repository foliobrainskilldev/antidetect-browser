package com.meuapp.antidetect.engine

import android.content.Context
import android.system.Os
import com.meuapp.antidetect.data.Profile
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import java.io.File

/** Um GeckoRuntime por PROCESSO, cada processo servindo um único perfil. */
object GeckoHost {
    @Volatile private var runtime: GeckoRuntime? = null

    @Volatile var boundUid: String? = null
        private set

    fun canServe(p: Profile): Boolean = boundUid == null || boundUid == p.uid

    @Synchronized
    fun runtimeFor(ctx: Context, p: Profile): GeckoRuntime {
        runtime?.let { return it }

        // Fuso horário: variável TZ do processo, antes do Gecko iniciar
        if (p.timezone.isNotBlank()) {
            runCatching { Os.setenv("TZ", p.timezone, true) }
            runCatching { java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(p.timezone)) }
        }

        // SOCKS5 com login: relay local faz a autenticação
        var socksLocal: Int? = null
        if (p.proxyType == "SOCKS5" && p.proxyUser.isNotEmpty()) {
            socksLocal = Socks5Relay(p.proxyHost, p.proxyPort, p.proxyUser, p.proxyPass).start()
        }

        val dir = File(ctx.filesDir, "gecko/${p.uid}").apply { mkdirs() }
        File(dir, "user.js").writeText(UserJs.build(p, socksLocal))

        val sb = GeckoRuntimeSettings.Builder()
            .arguments(arrayOf("-profile", dir.absolutePath))
            .aboutConfigEnabled(true)
            .remoteDebuggingEnabled(false)
            .javaScriptEnabled(true)
        if (p.language.isNotBlank()) sb.locales(arrayOf(p.language))

        if (p.timezone.isNotBlank()) {
            sb.extras(android.os.Bundle().apply { putString("env0", "TZ=${p.timezone}") })
        }

        val rt = GeckoRuntime.create(ctx, sb.build())
        runtime = rt
        boundUid = p.uid
        return rt
    }
}
