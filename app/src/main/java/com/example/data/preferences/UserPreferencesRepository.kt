package com.example.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.core.CurrencyUnit
import com.example.core.SecurityCrypto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode(val label: String) {
    SYSTEM("هماهنگ با سیستم"),
    LIGHT("حالت روشن"),
    DARK("حالت تاریک")
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN,
    val hideAmounts: Boolean = false,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val biometricEnabled: Boolean = false,
    val businessName: String = "کسب‌وکار من",
    val businessPhone: String = "",
    val businessNationalId: String = "",
    val businessEconomicCode: String = "",
    val defaultTaxPercent: Int = 10
) {
    val isLockEnabled: Boolean get() = !pinHash.isNullOrEmpty()
}

@Singleton
class UserPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CURRENCY_UNIT = stringPreferencesKey("currency_unit")
        val HIDE_AMOUNTS = booleanPreferencesKey("hide_amounts")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val BUSINESS_NAME = stringPreferencesKey("business_name")
        val BUSINESS_PHONE = stringPreferencesKey("business_phone")
        val BUSINESS_NATIONAL_ID = stringPreferencesKey("business_national_id")
        val BUSINESS_ECONOMIC_CODE = stringPreferencesKey("business_economic_code")
        val DEFAULT_TAX_PERCENT = intPreferencesKey("default_tax_percent")
    }

    val preferencesFlow: Flow<UserPreferences> = dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.LIGHT,
            currencyUnit = prefs[Keys.CURRENCY_UNIT]?.let { runCatching { CurrencyUnit.valueOf(it) }.getOrNull() } ?: CurrencyUnit.TOMAN,
            hideAmounts = prefs[Keys.HIDE_AMOUNTS] ?: false,
            pinHash = prefs[Keys.PIN_HASH],
            pinSalt = prefs[Keys.PIN_SALT],
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            businessName = prefs[Keys.BUSINESS_NAME] ?: "کسب‌وکار من",
            businessPhone = prefs[Keys.BUSINESS_PHONE] ?: "",
            businessNationalId = prefs[Keys.BUSINESS_NATIONAL_ID] ?: "",
            businessEconomicCode = prefs[Keys.BUSINESS_ECONOMIC_CODE] ?: "",
            defaultTaxPercent = prefs[Keys.DEFAULT_TAX_PERCENT] ?: 10
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setCurrencyUnit(unit: CurrencyUnit) {
        dataStore.edit { it[Keys.CURRENCY_UNIT] = unit.name }
    }

    suspend fun toggleHideAmounts() {
        dataStore.edit { prefs ->
            val current = prefs[Keys.HIDE_AMOUNTS] ?: false
            prefs[Keys.HIDE_AMOUNTS] = !current
        }
    }

    suspend fun setPin(pin: String) {
        val salt = SecurityCrypto.generateSalt()
        val hash = SecurityCrypto.hashPin(pin, salt)
        dataStore.edit { prefs ->
            prefs[Keys.PIN_SALT] = salt
            prefs[Keys.PIN_HASH] = hash
        }
    }

    suspend fun clearPin() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.PIN_SALT)
            prefs.remove(Keys.PIN_HASH)
            prefs[Keys.BIOMETRIC_ENABLED] = false
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun updateBusinessProfile(
        name: String,
        phone: String,
        nationalId: String,
        economicCode: String,
        defaultTaxPercent: Int
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.BUSINESS_NAME] = name.ifBlank { "کسب‌وکار من" }
            prefs[Keys.BUSINESS_PHONE] = phone
            prefs[Keys.BUSINESS_NATIONAL_ID] = nationalId
            prefs[Keys.BUSINESS_ECONOMIC_CODE] = economicCode
            prefs[Keys.DEFAULT_TAX_PERCENT] = defaultTaxPercent.coerceIn(0, 50)
        }
    }
}
