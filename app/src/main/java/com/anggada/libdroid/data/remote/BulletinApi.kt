package com.anggada.libdroid.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess

/** Downloads the bulletin the daily GitHub Actions pipeline commits to the repo. */
class BulletinApi(private val client: HttpClient) {

    suspend fun fetchBulletinJson(): String {
        // The query parameter sidesteps stale CDN copies right after the 07:00 WIB commit.
        val response = client.get("$BULLETIN_URL?t=${System.currentTimeMillis() / 60_000}") {
            header("Cache-Control", "no-cache")
        }
        if (!response.status.isSuccess()) {
            throw IllegalStateException("Bulletin download failed: HTTP ${response.status.value}")
        }
        return response.bodyAsText()
    }

    companion object {
        const val BULLETIN_URL =
            "https://raw.githubusercontent.com/anggada-pujakarya/libdroid/main/data/bulletin.json"
    }
}
