package com.meuapp.antidetect

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.meuapp.antidetect.data.Profile
import com.meuapp.antidetect.databinding.ActivityMainBinding
import com.meuapp.antidetect.engine.Slots
import com.meuapp.antidetect.ui.ProfileAdapter
import com.meuapp.antidetect.ui.ProfileEditActivity
import com.meuapp.antidetect.ui.applySystemBarsPadding
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.root.applySystemBarsPadding()

        val adapter = ProfileAdapter(
            onStart = { Slots.launch(this, it) },
            onEdit = {
                startActivity(
                    Intent(this, ProfileEditActivity::class.java)
                        .putExtra(ProfileEditActivity.EXTRA_ID, it.id)
                )
            },
            onDelete = { confirmDelete(it) }
        )
        b.list.layoutManager = LinearLayoutManager(this)
        b.list.adapter = adapter

        b.fab.setOnClickListener {
            startActivity(Intent(this, ProfileEditActivity::class.java))
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                db.profileDao().observeAll().collect { list ->
                    adapter.submitList(list)
                    b.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                }
            }
        }

        handleRelaunch(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleRelaunch(intent)
    }

    /** Um slot ocupado reiniciou o próprio processo: relança o perfil pedido. */
    private fun handleRelaunch(i: Intent?) {
        val json = i?.getStringExtra(Slots.EXTRA_RELAUNCH) ?: return
        i.removeExtra(Slots.EXTRA_RELAUNCH)
        val p = Json.decodeFromString(Profile.serializer(), json)
        lifecycleScope.launch {
            delay(2000) // espera o processo antigo morrer
            Slots.launch(this@MainActivity, p)
        }
    }

    private fun confirmDelete(p: Profile) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Excluir perfil")
            .setMessage("Excluir \"${p.name}\"?")
            .setPositiveButton("Excluir") { _, _ ->
                lifecycleScope.launch {
                    db.profileDao().delete(p)
                    java.io.File(filesDir, "gecko/${p.uid}").deleteRecursively()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
