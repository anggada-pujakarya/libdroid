package com.anggada.libdroid.data.model

import kotlinx.serialization.Serializable

/** App UI language, toggled with the flag pill (independent of the system locale). */
enum class AppLanguage(val code: String) {
    EN("en"),
    ID("id");

    companion object {
        fun fromCode(code: String?): AppLanguage? = entries.firstOrNull { it.code == code }
    }
}

/** Reading level that tailors every Thorough Explanation. */
enum class ReadingLevel(val key: String) {
    NORMIES("normies"),
    ENTHUSIAST("enthusiast"),
    DEVELOPER("developer");

    companion object {
        fun fromKey(key: String?): ReadingLevel? = entries.firstOrNull { it.key == key }
    }
}

@Serializable
data class LocalizedText(
    val en: String = "",
    val id: String = "",
) {
    fun get(language: AppLanguage): String =
        if (language == AppLanguage.ID && id.isNotBlank()) id else en
}

@Serializable
data class LocalizedList(
    val en: List<String> = emptyList(),
    val id: List<String> = emptyList(),
) {
    fun get(language: AppLanguage): List<String> =
        if (language == AppLanguage.ID && id.isNotEmpty()) id else en
}

@Serializable
data class PersonaText(
    val normies: LocalizedText = LocalizedText(),
    val enthusiast: LocalizedText = LocalizedText(),
    val developer: LocalizedText = LocalizedText(),
) {
    fun get(level: ReadingLevel, language: AppLanguage): String {
        val chosen = when (level) {
            ReadingLevel.NORMIES -> normies
            ReadingLevel.ENTHUSIAST -> enthusiast
            ReadingLevel.DEVELOPER -> developer
        }.get(language)
        return chosen.ifBlank { enthusiast.get(language).ifBlank { normies.get(language) } }
    }
}

@Serializable
data class Era(
    val id: String,
    val name: LocalizedText,
    val range: String,
    val order: Int,
)

@Serializable
data class AndroidVersion(
    val id: String,
    /** "older" (Historical Library) or "current" (Current Version section). */
    val section: String,
    val number: String,
    val codename: String,
    val apiLevel: String,
    val releaseDate: String,
    /** "eol", "security" (security-only support), "supported", "current" or "beta". */
    val support: String,
    val supportNote: LocalizedText = LocalizedText(),
    val era: String = "",
    val order: Int = 0,
    val tagline: LocalizedText = LocalizedText(),
)

@Serializable
data class Topic(
    val id: String,
    val versionId: String,
    val tag: String,
    val imageUrl: String? = null,
    val sourceUrl: String,
    val sourceName: String,
    val headline: LocalizedText,
    val summary: LocalizedText,
    val pointers: LocalizedList = LocalizedList(),
    val explanation: PersonaText = PersonaText(),
    val scenarios: LocalizedList = LocalizedList(),
    val order: Int = 0,
    val publishedAt: String? = null,
)

@Serializable
data class RadarItem(
    val id: String,
    /** "patch", "qpr" or "major". */
    val kind: String,
    val title: LocalizedText,
    val window: LocalizedText,
    val targetDate: String? = null,
    /** "confirmed", "cadence" or "rumor". */
    val status: String,
    val detail: LocalizedText = LocalizedText(),
)

@Serializable
data class Radar(
    val currentStable: LocalizedText,
    val apiLevel: String,
    val latestPatch: String,
    val items: List<RadarItem> = emptyList(),
)

@Serializable
data class Bulletin(
    val schemaVersion: Int = 1,
    val lastCheckedWib: String,
    val lastContentUpdatedWib: String,
    val radar: Radar,
    val eras: List<Era> = emptyList(),
    val versions: List<AndroidVersion> = emptyList(),
    val topics: List<Topic> = emptyList(),
)

/** What the UI renders, decoded from Room. */
data class BulletinSnapshot(
    val versions: List<AndroidVersion> = emptyList(),
    val topics: List<Topic> = emptyList(),
    val eras: List<Era> = emptyList(),
    val radar: Radar? = null,
    val lastCheckedWib: String? = null,
    val lastContentUpdatedWib: String? = null,
    val lastSyncEpochMs: Long? = null,
)
