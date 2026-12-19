package com.meuapp.antidetect.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
@Entity(tableName = "profiles")
data class Profile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uid: String = UUID.randomUUID().toString(),
    val name: String,
    val startUrl: String = "https://browserleaks.com/ip",

    // Proxy: NONE | HTTP | SOCKS5
    val proxyType: String = "NONE",
    val proxyHost: String = "",
    val proxyPort: Int = 0,
    val proxyUser: String = "",
    val proxyPass: String = "",

    // Antidetect
    val userAgent: String = "",
    val timezone: String = "",
    val language: String = "",
    val blockWebRtc: Boolean = true,
    val resistFingerprinting: Boolean = true
) {
    /** ID de isolamento de storage (cookies, cache, localStorage) no GeckoView */
    val contextId: String get() = "p_" + uid.replace("-", "")
}
