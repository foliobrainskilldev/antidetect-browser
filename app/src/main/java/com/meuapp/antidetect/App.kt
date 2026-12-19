package com.meuapp.antidetect

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.meuapp.antidetect.data.AppDatabase

class App : Application() {
    // lazy: os processos dos slots nunca abrem o banco
    val db: AppDatabase by lazy {
        Room.databaseBuilder(this, AppDatabase::class.java, "profiles.db").build()
    }
}

val Context.db: AppDatabase get() = (applicationContext as App).db
