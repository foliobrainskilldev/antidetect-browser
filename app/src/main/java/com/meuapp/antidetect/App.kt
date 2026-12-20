package com.meuapp.antidetect

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.meuapp.antidetect.data.AppDatabase

class App : Application() {
    val db: AppDatabase by lazy {
        Room.databaseBuilder(this, AppDatabase::class.java, "profiles.db")
            .fallbackToDestructiveMigration()
            .build()
    }
}

val Context.db: AppDatabase get() = (applicationContext as App).db
