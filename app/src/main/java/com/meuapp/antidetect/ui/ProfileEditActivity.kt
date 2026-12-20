package com.meuapp.antidetect.ui

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.meuapp.antidetect.data.Identity
import com.meuapp.antidetect.data.Profile
import com.meuapp.antidetect.databinding.ActivityProfileEditBinding
import com.meuapp.antidetect.db
import kotlinx.coroutines.launch
import java.util.TimeZone

class ProfileEditActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "profile_id"
    }

    private lateinit var b: ActivityProfileEditBinding
    private var current: Profile? = null
    private var identityJson: String = ""
    private val types = listOf(
        "NONE" to "Sem proxy",
        "HTTP" to "HTTP / HTTPS",
        "SOCKS5" to "SOCKS5"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityProfileEditBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.root.applySystemBarsPadding()

        b.spProxyType.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, types.map { it.second }
        )

        val id = intent.getLongExtra(EXTRA_ID, -1L)
        if (id != -1L) {
            lifecycleScope.launch {
                db.profileDao().get(id)?.let { current = it; fill(it) }
            }
        } else {
            newIdentity()
        }

        b.btnRegen.setOnClickListener { newIdentity() }
        b.btnSave.setOnClickListener { save() }
    }

    private fun newIdentity() {
        val i = Identity.random()
        identityJson = i.toJson()
        b.tvIdentity.text = i.summary
    }

    private fun fill(p: Profile) {
        b.etName.setText(p.name)
        b.etStartUrl.setText(p.startUrl)
        b.spProxyType.setSelection(types.indexOfFirst { it.first == p.proxyType }.coerceAtLeast(0))
        b.etHost.setText(p.proxyHost)
        b.etPort.setText(if (p.proxyPort > 0) p.proxyPort.toString() else "")
        b.etUser.setText(p.proxyUser)
        b.etPass.setText(p.proxyPass)
        b.etUa.setText(p.userAgent)
        b.etTz.setText(p.timezone)
        b.etLang.setText(p.language)
        b.swWebrtc.isChecked = p.blockWebRtc
        b.swRfp.isChecked = p.resistFingerprinting
        identityJson = p.identityJson
        b.tvIdentity.text = p.identity()?.summary ?: "Sem identidade. Toque em Regenerar."
    }

    private fun save() {
        val name = b.etName.text.toString().trim()
        if (name.isEmpty()) {
            b.etName.error = "Informe um nome"
            return
        }
        val type = types[b.spProxyType.selectedItemPosition].first
        val host = b.etHost.text.toString().trim()
        val port = b.etPort.text.toString().trim().toIntOrNull() ?: 0
        if (type != "NONE" && (host.isEmpty() || port !in 1..65535)) {
            Toast.makeText(this, "Proxy: informe host e porta válidos", Toast.LENGTH_LONG).show()
            return
        }

        val tz = b.etTz.text.toString().trim()
        if (tz.isNotEmpty() && tz !in TimeZone.getAvailableIDs()) {
            b.etTz.error = "Fuso inválido (ex: America/Sao_Paulo)"
            return
        }

        var url = b.etStartUrl.text.toString().trim()
        if (url.isEmpty()) url = "https://browserleaks.com/ip"
        if (!url.contains("://") && !url.startsWith("about:")) url = "https://$url"

        val base = current ?: Profile(name = name)
        val p = base.copy(
            name = name,
            startUrl = url,
            proxyType = type,
            proxyHost = if (type == "NONE") "" else host,
            proxyPort = if (type == "NONE") 0 else port,
            proxyUser = b.etUser.text.toString().trim(),
            proxyPass = b.etPass.text.toString(),
            userAgent = b.etUa.text.toString().trim(),
            timezone = tz,
            language = b.etLang.text.toString().trim(),
            blockWebRtc = b.swWebrtc.isChecked,
            resistFingerprinting = b.swRfp.isChecked,
            identityJson = identityJson
        )
        lifecycleScope.launch {
            db.profileDao().upsert(p)
            finish()
        }
    }
}
