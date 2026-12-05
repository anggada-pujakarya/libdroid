package com.anggada.libdroid.ui

import com.anggada.libdroid.data.model.AppLanguage
import com.anggada.libdroid.data.model.ReadingLevel

/**
 * In-app UI strings. LibDroid's language is chosen with the flag toggle rather
 * than the system locale, so strings are resolved here instead of res/values.
 */
class L10n(val language: AppLanguage) {
    private fun t(en: String, id: String) = if (language == AppLanguage.ID) id else en

    val olderTitle get() = t("Older Versions", "Versi Lama")
    val olderSubtitle get() = t(
        "Historical library · Android 1.0 → 16, incl. 12L & QPR milestones",
        "Perpustakaan sejarah · Android 1.0 → 16, termasuk 12L & tonggak QPR",
    )
    val currentTitle get() = t("Current Version", "Versi Terkini")
    val currentSubtitle get() = t(
        "Android 17 stable · QPR2 & December update · Android 18 Beta tracker",
        "Android 17 stabil · QPR2 & pembaruan Desember · Pelacak Android 18 Beta",
    )
    val openSection get() = t("Open", "Buka")
    val versionsCount get() = t("versions", "versi")
    val topicsCount get() = t("topics", "topik")
    val back get() = t("Back", "Kembali")
    val home get() = t("Home", "Beranda")
    val allEras get() = t("All eras", "Semua era")
    val selectTopic get() = t(
        "Pick a topic card to read its pointers, explanation and use-scenarios here.",
        "Pilih kartu topik untuk membaca poin, penjelasan, dan skenario penggunaannya di sini.",
    )
    val keyPointers get() = t("Key Pointers", "Poin Utama")
    val thoroughExplanation get() = t("Thorough Explanation", "Penjelasan Lengkap")
    val useScenarios get() = t("Key Use-Scenarios", "Skenario Penggunaan")
    val source get() = t("Source", "Sumber")
    val openSource get() = t("Open original article", "Buka artikel asli")
    val radarTitle get() = t("Next Update & Rumor Radar", "Radar Pembaruan & Rumor")
    val currentStable get() = t("Current stable", "Stabil saat ini")
    val latestPatch get() = t("Latest patch", "Patch terbaru")
    val confirmed get() = t("Confirmed", "Terkonfirmasi")
    val cadence get() = t("Historical cadence", "Pola historis")
    val rumor get() = t("Rumor", "Rumor")
    val autoSynced get() = t("Auto-synced", "Sinkron otomatis")
    val offlineSeed get() = t("Offline library", "Perpustakaan offline")
    val nextAutoSync get() = t("next auto-sync", "sinkron berikutnya")
    val dataAsOf get() = t("data as of", "data per")
    val readingAs get() = t("Reading as", "Mode baca")
    val api get() = "API"
    val released get() = t("Released", "Rilis")
    val loading get() = t("Loading library…", "Memuat perpustakaan…")
    val noTopics get() = t("No topics yet.", "Belum ada topik.")

    fun level(level: ReadingLevel): String = when (level) {
        ReadingLevel.NORMIES -> "Normies"
        ReadingLevel.ENTHUSIAST -> t("Enthusiast", "Antusias")
        ReadingLevel.DEVELOPER -> "Developer"
    }

    fun support(status: String): String = when (status) {
        "eol" -> t("End of life", "Tidak didukung")
        "security" -> t("Security fixes only", "Hanya patch keamanan")
        "supported" -> t("Supported", "Didukung")
        "current" -> t("Current stable", "Stabil terkini")
        "beta" -> t("Beta", "Beta")
        else -> status
    }

    fun status(status: String): String = when (status) {
        "confirmed" -> confirmed
        "rumor" -> rumor
        else -> cadence
    }
}
