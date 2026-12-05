package com.anggada.libdroid

import android.content.Context
import androidx.room.Room
import com.anggada.libdroid.data.BulletinRepository
import com.anggada.libdroid.data.local.LibDroidDatabase
import com.anggada.libdroid.data.prefs.UserPreferences
import com.anggada.libdroid.data.remote.BulletinApi
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import kotlinx.serialization.json.Json

/** Tiny manual dependency container, created once by [LibDroidApplication]. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    private val database: LibDroidDatabase = Room.databaseBuilder(
        appContext,
        LibDroidDatabase::class.java,
        "libdroid.db",
    ).build()

    private val httpClient: HttpClient = HttpClient(OkHttp) {
        expectSuccess = false
        install(HttpTimeout) {
            requestTimeoutMillis = 45_000
            connectTimeoutMillis = 20_000
            socketTimeoutMillis = 45_000
        }
    }

    val repository: BulletinRepository = BulletinRepository(
        context = appContext,
        dao = database.bulletinDao(),
        api = BulletinApi(httpClient),
        json = json,
    )

    val preferences: UserPreferences = UserPreferences(appContext)
}
