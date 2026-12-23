package com.paarth.zeitreise.data

import com.russhwolf.settings.ExperimentalSettingsApi
import com.russhwolf.settings.ExperimentalSettingsImplementation
import com.russhwolf.settings.KeychainSettings
import com.russhwolf.settings.Settings
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.CFBridgingRetain
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrService

/** Groups the app's entries in the Keychain. */
private const val KEYCHAIN_SERVICE = "com.paarth.zeitreise"

/** The Keychain, with entries that stay on this device and out of iCloud and backups. */
@OptIn(ExperimentalSettingsApi::class, ExperimentalSettingsImplementation::class, ExperimentalForeignApi::class)
internal actual fun platformVault(): Settings? = KeychainSettings(
    // Retained for as long as the app runs, since there is one vault.
    kSecAttrService to CFBridgingRetain(KEYCHAIN_SERVICE),
    kSecAttrAccessible to kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
)
