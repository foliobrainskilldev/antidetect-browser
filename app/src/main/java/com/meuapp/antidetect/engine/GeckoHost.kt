package com.meuapp.antidetect.engine

import android.content.Context
import com.meuapp.antidetect.data.Profile
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import java.io.File

/**
 * Um GeckoRuntime por PROCESSO. Cada processo (slot) serve um único perfil,
 * com pasta de perfil Gecko própria.
 */
object GeckoHost {
    @Volatile private var runtime: GeckoRuntime? = null

    @Volatile var boundUid: String? = null
        private set

    fun canServe(p: Profile): Boolean = boundUid == null || boundUid == p.uid

    @Synchronized
    fun runtimeFor(ctx: Context, p: Profile): GeckoRuntime {
        runtime?.let { return it }

        val dir = File(ctx.filesDir, "gecko/${p.uid}").apply { mkdirs() }
        File(dir, "user.js").writeText(UserJs.build(p))

        val sb = GeckoRuntimeSettings.Builder()
            .arguments(arrayOf("-profile", dir.absolutePath))
            .aboutConfigEnabled(true) // útil para conferir prefs; remova no final
            .remoteDebuggingEnabled(false)
            .javaScriptEnabled(true)
        if (p.language.isNotBlank()) sb.locales(arrayOf(p.language))

        val rt = GeckoRuntime.create(ctx, sb.build())
        runtime = rt
        boundUid = p.uid
        return rt
    }
}
