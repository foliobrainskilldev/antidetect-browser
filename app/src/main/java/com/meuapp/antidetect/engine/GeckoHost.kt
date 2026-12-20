package com.meuapp.antidetect.engine

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.system.Os
import com.meuapp.antidetect.data.Profile
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.WebExtension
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

        if (p.timezone.isNotBlank()) {
            runCatching { Os.setenv("TZ", p.timezone, true) }
            runCatching {
                java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(p.timezone))
            }
        }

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
            sb.extras(Bundle().apply { putString("env0", "TZ=${p.timezone}") })
        }

        val rt = GeckoRuntime.create(ctx, sb.build())
        runtime = rt
        boundUid = p.uid
        return rt
    }

    /** Instala a extensão interna e chama onReady quando ela já recebeu a identidade. */
    fun installExtension(rt: GeckoRuntime, p: Profile, onReady: () -> Unit) {
        val main = Handler(Looper.getMainLooper())
        var done = false
        fun finish() {
            if (!done) {
                done = true
                onReady()
            }
        }

        val payload = if (p.resistFingerprinting) "" else p.identityJson

        val delegate = object : WebExtension.MessageDelegate {
            override fun onMessage(
                nativeApp: String,
                message: Any,
                sender: WebExtension.MessageSender
            ): GeckoResult<Any>? {
                main.postDelayed({ finish() }, 300)
                return GeckoResult.fromValue<Any>(payload)
            }
        }

        rt.webExtensionController
            .ensureBuiltIn("resource://android/assets/antidetect/", "antidetect@meuapp")
            .accept(
                { ext -> main.post { ext?.setMessageDelegate(delegate, "browser") } },
                { main.post { finish() } }
            )

        main.postDelayed({ finish() }, 5000)
    }
}
