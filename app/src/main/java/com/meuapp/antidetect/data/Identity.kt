package com.meuapp.antidetect.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Major do Gecko. Manter igual à geckoVersion do app/build.gradle.kts */
const val GECKO_MAJOR = 143

@Serializable
data class Identity(
    val brand: String,
    val model: String,
    val androidVersion: Int,
    val geckoMajor: Int = GECKO_MAJOR,
    val cores: Int,
    val screenW: Int,
    val screenH: Int,
    val dpr: Double,
    val glVendor: String,
    val glRenderer: String,
    val canvasSeed: Long,
    val audioSeed: Long
) {
    val userAgent: String
        get() = "Mozilla/5.0 (Android $androidVersion; Mobile; rv:$geckoMajor.0) " +
            "Gecko/$geckoMajor.0 Firefox/$geckoMajor.0"

    val summary: String
        get() = "$brand $model • Android $androidVersion\n" +
            "${screenW}x$screenH @${dpr}x • $cores núcleos\n$glRenderer"

    fun toJson(): String = Json.encodeToString(serializer(), this)

    private data class Dev(
        val brand: String, val model: String, val minAndroid: Int, val cores: Int,
        val w: Int, val h: Int, val dpr: Double, val vendor: String, val renderer: String
    )

    companion object {
        // Valores aproximados de aparelhos reais
        private val DEVICES = listOf(
            Dev("Samsung", "Galaxy S23", 13, 8, 360, 780, 3.0, "Qualcomm", "Adreno (TM) 740"),
            Dev("Samsung", "Galaxy S22", 12, 8, 360, 780, 3.0, "Qualcomm", "Adreno (TM) 730"),
            Dev("Samsung", "Galaxy A54", 13, 8, 412, 915, 2.625, "ARM", "Mali-G68"),
            Dev("Samsung", "Galaxy A34", 13, 8, 412, 915, 2.625, "ARM", "Mali-G68"),
            Dev("Google", "Pixel 7", 13, 8, 412, 915, 2.625, "ARM", "Mali-G710"),
            Dev("Google", "Pixel 8", 14, 8, 412, 915, 2.625, "ARM", "Mali-G715"),
            Dev("Xiaomi", "13", 13, 8, 393, 873, 2.75, "Qualcomm", "Adreno (TM) 740"),
            Dev("Xiaomi", "Redmi Note 12", 12, 8, 393, 873, 2.75, "Qualcomm", "Adreno (TM) 619"),
            Dev("Motorola", "Moto G84", 13, 8, 412, 915, 2.625, "Qualcomm", "Adreno (TM) 619"),
            Dev("OnePlus", "Nord CE 3", 13, 8, 412, 915, 2.625, "Qualcomm", "Adreno (TM) 619")
        )

        fun random(): Identity {
            val d = DEVICES.random()
            return Identity(
                brand = d.brand,
                model = d.model,
                androidVersion = (d.minAndroid..15).random(),
                cores = d.cores,
                screenW = d.w,
                screenH = d.h,
                dpr = d.dpr,
                glVendor = d.vendor,
                glRenderer = d.renderer,
                canvasSeed = kotlin.random.Random.nextLong(),
                audioSeed = kotlin.random.Random.nextLong()
            )
        }
    }
}
