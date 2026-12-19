package com.meuapp.antidetect.ui

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.meuapp.antidetect.MainActivity
import com.meuapp.antidetect.data.Profile
import com.meuapp.antidetect.databinding.ActivityBrowserBinding
import com.meuapp.antidetect.engine.GeckoHost
import com.meuapp.antidetect.engine.Slots
import kotlinx.serialization.json.Json
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import java.net.URLEncoder

open class BrowserActivity : AppCompatActivity() {

    private class Tab(val session: GeckoSession) {
        var url = ""
        var title = ""
        var canBack = false
        var canForward = false
        var progress = 0
    }

    private lateinit var b: ActivityBrowserBinding
    private lateinit var profile: Profile
    private lateinit var runtime: GeckoRuntime
    private val tabs = mutableListOf<Tab>()
    private var current: Tab? = null
    private var pendingSwitch: Tab? = null
    private var ready = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityBrowserBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.root.applySystemBarsPadding()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = onBack()
        })

        b.btnBack.setOnClickListener { current?.session?.goBack() }
        b.btnForward.setOnClickListener { current?.session?.goForward() }
        b.btnReload.setOnClickListener { current?.session?.reload() }
        b.btnTabs.setOnClickListener { showTabs() }
        b.etUrl.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) {
                go(v.text.toString()); true
            } else false
        }

        setup(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setup(intent)
    }

    // ---------- inicialização ----------

    private fun setup(i: Intent) {
        val json = i.getStringExtra(Slots.EXTRA_PROFILE) ?: return
        val p = Json.decodeFromString(Profile.serializer(), json)

        if (!GeckoHost.canServe(p)) {
            relaunch(json)
            return
        }
        if (ready) return // mesmo perfil já aberto: só traz para frente

        profile = p
        runtime = GeckoHost.runtimeFor(applicationContext, p)
        ready = true

        if (p.proxyType == "SOCKS5" && p.proxyUser.isNotEmpty()) {
            Toast.makeText(
                this,
                "SOCKS5 com usuário/senha só funciona na Fase 4. Por ora pode falhar.",
                Toast.LENGTH_LONG
            ).show()
        }
        newTab(p.startUrl)
    }

    /** Slot ocupado por outro perfil: reinicia o processo e relança pelo MainActivity. */
    private fun relaunch(json: String) {
        Toast.makeText(this, "Slot em uso por outro perfil. Reiniciando...", Toast.LENGTH_LONG).show()
        startActivity(
            Intent(this, MainActivity::class.java)
                .putExtra(Slots.EXTRA_RELAUNCH, json)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
        )
        finishAndRemoveTask()
        Handler(Looper.getMainLooper()).postDelayed({ Process.killProcess(Process.myPid()) }, 800)
    }

    private fun closeProfile() {
        tabs.toList().forEach { runCatching { it.session.close() } }
        finishAndRemoveTask()
        Handler(Looper.getMainLooper()).postDelayed({ Process.killProcess(Process.myPid()) }, 500)
    }

    // ---------- abas ----------

    private fun createSession(): GeckoSession {
        val sb = GeckoSessionSettings.Builder().contextId(profile.contextId)
        if (profile.userAgent.isNotBlank()) sb.userAgentOverride(profile.userAgent)
        return GeckoSession(sb.build())
    }

    private fun newTab(uri: String) {
        val tab = Tab(createSession())
        wire(tab)
        tabs += tab
        tab.session.open(runtime)
        tab.session.loadUri(uri)
        switchTo(tab)
    }

    private fun switchTo(tab: Tab) {
        if (!tab.session.isOpen) tab.session.open(runtime)
        b.geckoView.releaseSession()
        b.geckoView.setSession(tab.session)
        current = tab
        refreshUi()
    }

    private fun closeTab(tab: Tab) {
        val idx = tabs.indexOf(tab)
        if (current === tab) b.geckoView.releaseSession()
        tabs.remove(tab)
        tab.session.close()
        if (tabs.isEmpty()) {
            newTab("about:blank")
            return
        }
        if (current === tab) switchTo(tabs[(idx - 1).coerceAtLeast(0)]) else refreshUi()
    }

    private fun showTabs() {
        val titles = tabs.map {
            it.title.ifBlank { it.url.ifBlank { "Nova aba" } }
        }.toTypedArray()

        MaterialAlertDialogBuilder(this)
            .setTitle("Abas (${tabs.size}) — ${profile.name}")
            .setItems(titles) { _, i -> switchTo(tabs[i]) }
            .setPositiveButton("Nova aba") { _, _ ->
                newTab("about:blank")
                b.etUrl.requestFocus()
            }
            .setNegativeButton("Fechar aba") { _, _ -> current?.let { closeTab(it) } }
            .setNeutralButton("Fechar perfil") { _, _ -> closeProfile() }
            .show()
    }

    private fun onBack() {
        val t = current
        when {
            t != null && t.canBack -> t.session.goBack()
            t != null && tabs.size > 1 -> closeTab(t)
            else -> moveTaskToBack(true) // perfil continua rodando em segundo plano
        }
    }

    // ---------- barra de endereço ----------

    private fun go(input: String) {
        val t = input.trim()
        if (t.isEmpty()) return
        val url = when {
            t.contains("://") || t.startsWith("about:") -> t
            !t.contains(' ') && t.contains('.') -> "https://$t"
            else -> "https://duckduckgo.com/?q=" + URLEncoder.encode(t, "UTF-8")
        }
        current?.session?.loadUri(url)
        b.etUrl.clearFocus()
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(b.etUrl.windowToken, 0)
    }

    private fun refreshUi() {
        val t = current ?: return
        if (!b.etUrl.hasFocus()) b.etUrl.setText(t.url)
        b.btnBack.isEnabled = t.canBack
        b.btnForward.isEnabled = t.canForward
        b.btnTabs.text = tabs.size.toString()
        b.progress.progress = t.progress
        b.progress.visibility = if (t.progress in 1..99) View.VISIBLE else View.GONE
    }

    // ---------- delegates do GeckoSession ----------

    private fun wire(tab: Tab) {
        tab.session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                tab.title = title ?: ""
            }
        }

        tab.session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                tab.url = url ?: ""
                if (tab === current) refreshUi()
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                tab.canBack = canGoBack
                if (tab === current) refreshUi()
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                tab.canForward = canGoForward
                if (tab === current) refreshUi()
            }

            // target=_blank / window.open
            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
                val nt = Tab(createSession())
                wire(nt)
                tabs += nt
                pendingSwitch = nt
                refreshUi()
                return GeckoResult.fromValue(nt.session)
            }
        }

        tab.session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                tab.progress = 5
                if (pendingSwitch === tab) {
                    pendingSwitch = null
                    switchTo(tab)
                } else if (tab === current) refreshUi()
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                tab.progress = progress
                if (tab === current) refreshUi()
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                tab.progress = 0
                if (tab === current) refreshUi()
            }
        }

        // Autenticação de PROXY HTTP. Nunca responde a prompts de sites.
        tab.session.promptDelegate = object : GeckoSession.PromptDelegate {
            override fun onAuthPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AuthPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
                val flags = prompt.authOptions.flags
                val isProxy =
                    (flags and GeckoSession.PromptDelegate.AuthPrompt.AuthOptions.Flags.PROXY) != 0
                val failedBefore =
                    (flags and GeckoSession.PromptDelegate.AuthPrompt.AuthOptions.Flags.PREVIOUS_FAILED) != 0

                return if (isProxy && !failedBefore && profile.proxyUser.isNotEmpty()) {
                    GeckoResult.fromValue(prompt.confirm(profile.proxyUser, profile.proxyPass))
                } else {
                    GeckoResult.fromValue(prompt.dismiss())
                }
            }
        }
    }
}

class BrowserSlot0 : BrowserActivity()
class BrowserSlot1 : BrowserActivity()
class BrowserSlot2 : BrowserActivity()
class BrowserSlot3 : BrowserActivity()
class BrowserSlot4 : BrowserActivity()
