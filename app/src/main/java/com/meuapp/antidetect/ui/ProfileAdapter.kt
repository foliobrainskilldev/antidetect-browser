package com.meuapp.antidetect.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.meuapp.antidetect.data.Profile
import com.meuapp.antidetect.databinding.ItemProfileBinding

private object ProfileDiff : DiffUtil.ItemCallback<Profile>() {
    override fun areItemsTheSame(a: Profile, b: Profile) = a.id == b.id
    override fun areContentsTheSame(a: Profile, b: Profile) = a == b
}

class ProfileAdapter(
    private val onStart: (Profile) -> Unit,
    private val onEdit: (Profile) -> Unit,
    private val onDelete: (Profile) -> Unit
) : ListAdapter<Profile, ProfileAdapter.VH>(ProfileDiff) {

    class VH(val b: ItemProfileBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemProfileBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(h: VH, position: Int) {
        val p = getItem(position)
        h.b.tvName.text = p.name

        val proxy = if (p.proxyType == "NONE") "Sem proxy"
        else "${p.proxyType} ${p.proxyHost}:${p.proxyPort}"
        val flags = buildList {
            if (p.resistFingerprinting) add("RFP")
            if (p.blockWebRtc) add("WebRTC bloqueado")
        }.joinToString(" • ")
        val dev = p.identity()?.let { "${it.brand} ${it.model} • Android ${it.androidVersion}" } ?: ""
        h.b.tvInfo.text = listOf(dev, proxy, flags).filter { it.isNotEmpty() }.joinToString("\n")

        h.b.btnStart.setOnClickListener { onStart(p) }
        h.b.btnEdit.setOnClickListener { onEdit(p) }
        h.b.btnDelete.setOnClickListener { onDelete(p) }
    }
}
