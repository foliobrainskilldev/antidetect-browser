package com.meuapp.antidetect.engine

import android.content.Context
import android.content.Intent
import com.meuapp.antidetect.data.Profile
import com.meuapp.antidetect.ui.BrowserSlot0
import com.meuapp.antidetect.ui.BrowserSlot1
import com.meuapp.antidetect.ui.BrowserSlot2
import com.meuapp.antidetect.ui.BrowserSlot3
import com.meuapp.antidetect.ui.BrowserSlot4
import kotlinx.serialization.json.Json

object Slots {
    const val EXTRA_PROFILE = "profile_json"
    const val EXTRA_RELAUNCH = "relaunch_json"

    private val classes = listOf(
        BrowserSlot0::class.java, BrowserSlot1::class.java, BrowserSlot2::class.java,
        BrowserSlot3::class.java, BrowserSlot4::class.java
    )

    fun launch(ctx: Context, p: Profile) {
        val cls = classes[(p.id % classes.size).toInt()]
        val json = Json.encodeToString(Profile.serializer(), p)
        ctx.startActivity(
            Intent(ctx, cls)
                .putExtra(EXTRA_PROFILE, json)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
