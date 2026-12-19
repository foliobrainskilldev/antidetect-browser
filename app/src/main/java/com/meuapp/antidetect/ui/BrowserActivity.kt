package com.meuapp.antidetect.ui

import android.content.Intent
import android.os.Bundle
import android.os.Process
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.meuapp.antidetect.data.Profile
import com.meuapp.antidetect.engine.Slots
import kotlinx.serialization.json.Json

/**
 * STUB da Fase 2. Na Fase 3 este arquivo ganha o GeckoView.
 * Cada slot roda em um processo Android próprio (ver AndroidManifest).
 */
open class BrowserActivity : AppCompatActivity() {

    private lateinit var tv: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tv = TextView(this).apply {
            textSize = 16f
            setPadding(48, 96, 48, 48)
        }
        setContentView(tv)
        tv.applySystemBarsPadding()
        show(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        show(intent)
    }

    private fun show(i: Intent) {
        val json = i.getStringExtra(Slots.EXTRA_PROFILE) ?: return
        val p = Json.decodeFromString(Profile.serializer(), json)
        tv.text = """
            Perfil: ${p.name}
            PID do processo: ${Process.myPid()}
            contextId: ${p.contextId}
            Proxy: ${p.proxyType} ${p.proxyHost}:${p.proxyPort}
            URL: ${p.startUrl}
            UA: ${p.userAgent.ifEmpty { "(padrão)" }}
            Fuso: ${p.timezone.ifEmpty { "(padrão)" }}
            Idioma: ${p.language.ifEmpty { "(padrão)" }}
            WebRTC bloqueado: ${p.blockWebRtc}
            RFP: ${p.resistFingerprinting}

            (Fase 3 coloca o GeckoView aqui)
        """.trimIndent()
    }
}

class BrowserSlot0 : BrowserActivity()
class BrowserSlot1 : BrowserActivity()
class BrowserSlot2 : BrowserActivity()
class BrowserSlot3 : BrowserActivity()
class BrowserSlot4 : BrowserActivity()
