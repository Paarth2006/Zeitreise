package com.paarth.zeitreise.data

import com.paarth.zeitreise.domain.Country
import com.paarth.zeitreise.domain.passportKey
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** Settings key for the stamps. */
internal const val STAMPS_KEY = "passport_stamps"

/** Settings key for the user's home country. */
internal const val HOME_KEY = "passport_home"

/** Settings key for the name the user wrote in the passport. */
internal const val HOLDER_KEY = "passport_holder"

/** Separator between stamps in the saved text. */
internal const val STAMP_SEPARATOR = "\n"

/**
 * The countries the user has opened, each stamped once, in the order they were first opened, the
 * user's home country and the name they wrote in it.
 */
internal interface Passport {
    /** Emits when the passport was changed from outside, such as by a sync from another device. */
    val outsideChanges: Flow<Unit> get() = emptyFlow()

    /** The [passportKey]s of stamped countries, oldest first. */
    suspend fun stamps(): List<String>

    /**
     * Stamps [country] if it isn't stamped yet.
     *
     * @return `true` if this was a new stamp.
     */
    suspend fun stamp(country: Country): Boolean

    /** The [passportKey] of the user's home country, or `null` if they didn't say. */
    suspend fun home(): String?

    /** Saves [country] as the user's home country and stamps it, so it's usually their first stamp. */
    suspend fun setHome(country: Country)

    /** The name the user wrote in the passport, or `null` if they didn't. */
    suspend fun holder(): String?

    /** Saves [name] as the passport holder's name. A blank name removes it. */
    suspend fun setHolder(name: String)
}

/** Saves the passport in the [progress] on this device. */
internal class SettingsPassport(private val progress: ProgressStore) : Passport {

    override suspend fun stamps(): List<String> = progress.use { readStamps() }

    override suspend fun stamp(country: Country): Boolean = progress.use { addStamp(country) }

    override suspend fun home(): String? = progress.use { getStringOrNull(HOME_KEY) }

    override suspend fun setHome(country: Country): Unit = progress.use {
        putString(HOME_KEY, country.passportKey)
        hasUnsyncedChanges = true
        addStamp(country)
    }

    override suspend fun holder(): String? = progress.use { getStringOrNull(HOLDER_KEY) }

    override suspend fun setHolder(name: String): Unit = progress.use {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) remove(HOLDER_KEY) else putString(HOLDER_KEY, trimmed)
        hasUnsyncedChanges = true
    }
}

/** The saved stamps, oldest first. */
internal fun Settings.readStamps(): List<String> =
    getString(STAMPS_KEY, defaultValue = "").split(STAMP_SEPARATOR).filter { it.isNotEmpty() }

/** Stamps [country] if it isn't stamped yet, and returns whether this was a new stamp. */
private fun Settings.addStamp(country: Country): Boolean {
    val stamps = readStamps()
    val isNew = country.passportKey !in stamps
    if (isNew) {
        putString(STAMPS_KEY, (stamps + country.passportKey).joinToString(STAMP_SEPARATOR))
        hasUnsyncedChanges = true
    }
    return isNew
}
