package com.example.myexpenseapp.data.preferences

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class CurrencyInfo(
    val code: String,
    val symbol: String,
    val name: String,
    val flag: String
)

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

object AppSettings {
    private const val PREFS_NAME = "expense_app_settings"
    private const val KEY_CURRENCY = "selected_currency_code"
    private const val KEY_THEME = "selected_theme_mode"
    private const val KEY_LOGGED_IN_USER_ID = "logged_in_user_id"
    private const val KEY_AVATAR_PATH_PREFIX = "avatar_path_"
    private const val KEY_AVATAR_MIME_PREFIX = "avatar_mime_"
    private const val KEY_AVATAR_PRESET_PREFIX = "avatar_preset_"
    private const val KEY_GROUP_AVATAR_PATH_PREFIX = "group_avatar_path_"
    private const val KEY_GROUP_AVATAR_MIME_PREFIX = "group_avatar_mime_"
    private const val KEY_GROUP_AVATAR_PRESET_PREFIX = "group_avatar_preset_"
    private const val KEY_WALLET_CARD_IMAGE_PREFIX = "wallet_card_image_"
    private const val KEY_WALLET_CARD_MIME_PREFIX = "wallet_card_mime_"
    private const val KEY_WALLET_INCLUDE_SAVINGS_PREFIX = "wallet_include_savings_"
    private const val KEY_SELECTED_WALLET_PREFIX = "selected_wallet_"
    private const val KEY_SELECTED_WALLET_NAME_PREFIX = "selected_wallet_name_"
    private const val KEY_SELECTED_WALLET_COLOR_PREFIX = "selected_wallet_color_"
    private const val KEY_LANGUAGE = "selected_language"
    private const val KEY_EXCHANGE_RATES = "exchange_rates_myr_base"
    private const val KEY_EXCHANGE_RATES_DATE = "exchange_rates_date"
    private const val BASE_CURRENCY = "MYR"

    data class LanguageInfo(val code: String, val name: String)

    val SUPPORTED_LANGUAGES = listOf(
        LanguageInfo("en", "English"),
        LanguageInfo("zh", "中文 (Chinese)")
    )

    val SUPPORTED_CURRENCIES = listOf(
        CurrencyInfo("MYR", "RM", "Malaysian Ringgit", "🇲🇾"),
        CurrencyInfo("USD", "$", "US Dollar", "🇺🇸"),
        CurrencyInfo("SGD", "S$", "Singapore Dollar", "🇸🇬"),
        CurrencyInfo("EUR", "€", "Euro", "🇪🇺"),
        CurrencyInfo("GBP", "£", "British Pound", "🇬🇧"),
        CurrencyInfo("JPY", "¥", "Japanese Yen", "🇯🇵"),
        CurrencyInfo("CNY", "¥", "Chinese Yuan", "🇨🇳"),
        CurrencyInfo("IDR", "Rp", "Indonesian Rupiah", "🇮🇩"),
        CurrencyInfo("AUD", "A$", "Australian Dollar", "🇦🇺"),
        CurrencyInfo("THB", "฿", "Thai Baht", "🇹🇭")
    )

    val PRESET_AVATARS = listOf("🦊", "🦁", "🐱", "🚀", "💎", "💼", "🎨", "🐼", "🌟", "☕", "💰", "⚡")

    var currentCurrency by mutableStateOf(SUPPORTED_CURRENCIES[0])
        private set

    var exchangeRates by mutableStateOf(mapOf(BASE_CURRENCY to 1.0))
        private set

    var exchangeRatesDate by mutableStateOf<String?>(null)
        private set

    var currentThemeMode by mutableStateOf(ThemeMode.SYSTEM)
        private set

    var avatarChangeTick by mutableStateOf(0)
        private set

    var walletCardImageChangeTick by mutableStateOf(0)
        private set

    var currentLanguage by mutableStateOf("en")
        private set

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun isAutoSplitEnabled(context: Context, userId: Long): Boolean =
        getPrefs(context).getBoolean("auto_split_enabled_$userId", true)

    fun setAutoSplitEnabled(context: Context, userId: Long, enabled: Boolean) {
        getPrefs(context).edit().putBoolean("auto_split_enabled_$userId", enabled).apply()
    }

    fun isBillReminderEnabled(context: Context, userId: Long): Boolean =
        getPrefs(context).getBoolean("bill_reminders_enabled_$userId", true)

    fun setBillReminderEnabled(context: Context, userId: Long, enabled: Boolean) {
        getPrefs(context).edit().putBoolean("bill_reminders_enabled_$userId", enabled).apply()
    }

    fun init(context: Context) {
        val prefs = getPrefs(context)
        val code = prefs.getString(KEY_CURRENCY, "MYR") ?: "MYR"
        currentCurrency = SUPPORTED_CURRENCIES.find { it.code == code } ?: SUPPORTED_CURRENCIES[0]
        val cachedRates = prefs.getString(KEY_EXCHANGE_RATES, null)
        if (!cachedRates.isNullOrBlank()) {
            try {
                val json = JSONObject(cachedRates)
                val cachedRateMap = mutableMapOf(BASE_CURRENCY to 1.0)
                SUPPORTED_CURRENCIES
                    .filterNot { it.code == BASE_CURRENCY }
                    .forEach { currency ->
                        if (json.has(currency.code)) {
                            val rate = json.optDouble(currency.code, 0.0)
                            if (rate > 0.0) cachedRateMap[currency.code] = rate
                        }
                    }
                exchangeRates = cachedRateMap
                exchangeRatesDate = prefs.getString(KEY_EXCHANGE_RATES_DATE, null)
            } catch (_: Exception) {
                exchangeRates = mapOf(BASE_CURRENCY to 1.0)
                exchangeRatesDate = null
            }
        }

        val themeName = prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        currentThemeMode = try {
            ThemeMode.valueOf(themeName)
        } catch (_: Exception) {
            ThemeMode.SYSTEM
        }

        val langCode = prefs.getString(KEY_LANGUAGE, "en") ?: "en"
        currentLanguage = SUPPORTED_LANGUAGES.find { it.code == langCode }?.code ?: "en"
        updateLocale(context, currentLanguage)
    }

    fun setLanguage(context: Context, langCode: String) {
        currentLanguage = langCode
        getPrefs(context).edit().putString(KEY_LANGUAGE, langCode).apply()
        updateLocale(context, langCode)
    }

    fun tr(en: String, zh: String): String {
        return if (currentLanguage == "zh") zh else en
    }

    private fun updateLocale(context: Context, langCode: String) {
        try {
            val locale = if (langCode == "zh") Locale.SIMPLIFIED_CHINESE else Locale.ENGLISH
            Locale.setDefault(locale)
            val config = context.resources.configuration
            config.setLocale(locale)
            @Suppress("DEPRECATION")
            context.resources.updateConfiguration(config, context.resources.displayMetrics)
        } catch (_: Exception) {}
    }

    fun getLanguageName(context: Context): String {
        return SUPPORTED_LANGUAGES.find { it.code == currentLanguage }?.name ?: "English"
    }

    fun setCurrency(context: Context, code: String) {
        val found = SUPPORTED_CURRENCIES.find { it.code == code } ?: SUPPORTED_CURRENCIES[0]
        if (!hasExchangeRate(found.code)) return
        currentCurrency = found
        getPrefs(context).edit().putString(KEY_CURRENCY, found.code).apply()
    }

    fun getCurrencySymbol(): String = currentCurrency.symbol

    fun hasExchangeRate(currencyCode: String): Boolean = currencyCode == BASE_CURRENCY || exchangeRates.containsKey(currencyCode)

    fun convertFromBaseCurrency(amount: Double, targetCode: String = currentCurrency.code): Double {
        val rate = exchangeRates[targetCode] ?: 1.0
        return amount * rate
    }

    fun convertToBaseCurrency(amount: Double, sourceCode: String = currentCurrency.code): Double {
        val rate = exchangeRates[sourceCode] ?: 1.0
        return if (rate > 0.0) amount / rate else amount
    }

    fun formatAmount(amountInMyr: Double, targetCode: String = currentCurrency.code): String {
        val targetCurrency = SUPPORTED_CURRENCIES.find { it.code == targetCode } ?: currentCurrency
        val convertedAmount = convertFromBaseCurrency(amountInMyr, targetCurrency.code)
        return "${targetCurrency.symbol} ${formatCompactValue(convertedAmount)}"
    }

    fun formatAmountInCurrency(amount: Double, currencyCode: String = currentCurrency.code): String {
        val currency = SUPPORTED_CURRENCIES.find { it.code == currencyCode } ?: currentCurrency
        return "${currency.symbol} ${formatCompactValue(amount)}"
    }

    private fun formatCompactValue(amount: Double): String {
        val magnitude = kotlin.math.abs(amount)
        val suffixes = listOf("K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No")
        if (magnitude < 1_000) return String.format(Locale.US, "%,.2f", amount)

        var scaled = amount
        var suffixIndex = -1
        while (kotlin.math.abs(scaled) >= 1_000 && suffixIndex < suffixes.lastIndex) {
            scaled /= 1_000
            suffixIndex++
        }
        if (kotlin.math.abs(scaled) >= 1_000) {
            return java.text.DecimalFormat("0.##E0", java.text.DecimalFormatSymbols.getInstance(Locale.US)).format(amount)
        }
        val suffix = suffixes[suffixIndex]
        val compact = java.text.DecimalFormat("0.##", java.text.DecimalFormatSymbols.getInstance(Locale.US)).format(scaled)
        return "$compact$suffix"
    }

    suspend fun refreshExchangeRates(context: Context) {
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val quotes = SUPPORTED_CURRENCIES
                    .map { it.code }
                    .filterNot { it == BASE_CURRENCY }
                    .joinToString(",")
                connection = (URL("https://api.frankfurter.dev/v2/rates?base=$BASE_CURRENCY&quotes=$quotes").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8_000
                    readTimeout = 8_000
                }
                if (connection.responseCode !in 200..299) return@withContext
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val ratesArray = JSONArray(response)
                val freshRates = mutableMapOf(BASE_CURRENCY to 1.0)
                var rateDate: String? = null
                for (index in 0 until ratesArray.length()) {
                    val entry = ratesArray.getJSONObject(index)
                    val quote = entry.optString("quote")
                    val rate = entry.optDouble("rate", 0.0)
                    if (quote.isNotBlank() && rate > 0.0) freshRates[quote] = rate
                    if (rateDate == null) rateDate = entry.optString("date").takeIf { it.isNotBlank() }
                }
                if (freshRates.keys.containsAll(SUPPORTED_CURRENCIES.map { it.code })) {
                    exchangeRates = freshRates
                    exchangeRatesDate = rateDate
                    getPrefs(context).edit()
                        .putString(KEY_EXCHANGE_RATES, JSONObject(freshRates as Map<*, *>).toString())
                        .putString(KEY_EXCHANGE_RATES_DATE, rateDate)
                        .apply()
                }
            } catch (_: Exception) {
                // Keep using the last cached rates while offline or if the provider is unavailable.
            } finally {
                connection?.disconnect()
            }
        }
    }

    fun setThemeMode(context: Context, mode: ThemeMode) {
        currentThemeMode = mode
        getPrefs(context).edit().putString(KEY_THEME, mode.name).apply()
    }

    fun isDarkTheme(systemInDark: Boolean): Boolean {
        return when (currentThemeMode) {
            ThemeMode.SYSTEM -> systemInDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
    }

    // ---------- Auth Session ----------
    fun getLoggedInUserId(context: Context): Long? {
        val prefs = getPrefs(context)
        val id = prefs.getLong(KEY_LOGGED_IN_USER_ID, -1L)
        return if (id > 0) id else null
    }

    fun setLoggedInUserId(context: Context, userId: Long?) {
        val prefs = getPrefs(context)
        if (userId != null && userId > 0) {
            prefs.edit().putLong(KEY_LOGGED_IN_USER_ID, userId).apply()
        } else {
            prefs.edit().remove(KEY_LOGGED_IN_USER_ID).apply()
        }
    }

    fun clearSession(context: Context) {
        setLoggedInUserId(context, null)
    }

    // ---------- User Avatar ----------
    fun getUserAvatarPath(context: Context, userId: Long): String? {
        return getPrefs(context).getString(KEY_AVATAR_PATH_PREFIX + userId, null)
    }

    fun getUserAvatarPreset(context: Context, userId: Long): String? {
        return getPrefs(context).getString(KEY_AVATAR_PRESET_PREFIX + userId, null)
    }

    fun getUserAvatarMimeType(context: Context, userId: Long): String? =
        getPrefs(context).getString(KEY_AVATAR_MIME_PREFIX + userId, null)

    fun saveUserAvatarMedia(context: Context, userId: Long, sourceUri: android.net.Uri, mimeType: String?): String =
        saveAvatarMedia(context, sourceUri, mimeType, File(context.filesDir, "avatars"), "avatar_${userId}", KEY_AVATAR_PATH_PREFIX + userId, KEY_AVATAR_MIME_PREFIX + userId, KEY_AVATAR_PRESET_PREFIX + userId)

    fun saveUserAvatarBitmap(context: Context, userId: Long, bitmap: Bitmap): String {
        val avatarsDir = File(context.filesDir, "avatars")
        if (!avatarsDir.exists()) avatarsDir.mkdirs()
        val file = File(avatarsDir, "avatar_${userId}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }
        val path = file.absolutePath
        getPrefs(context).edit()
            .putString(KEY_AVATAR_PATH_PREFIX + userId, path)
            .remove(KEY_AVATAR_MIME_PREFIX + userId)
            .remove(KEY_AVATAR_PRESET_PREFIX + userId)
            .apply()
        avatarChangeTick++
        return path
    }

    fun setUserAvatarPreset(context: Context, userId: Long, preset: String) {
        getPrefs(context).edit()
            .putString(KEY_AVATAR_PRESET_PREFIX + userId, preset)
            .remove(KEY_AVATAR_PATH_PREFIX + userId)
            .remove(KEY_AVATAR_MIME_PREFIX + userId)
            .apply()
        avatarChangeTick++
    }

    fun clearUserAvatar(context: Context, userId: Long) {
        val path = getPrefs(context).getString(KEY_AVATAR_PATH_PREFIX + userId, null)
        path?.let(::File)?.delete()
        File(context.filesDir, "avatars").listFiles()?.filter { it.name.startsWith("avatar_${userId}.") }?.forEach(File::delete)
        getPrefs(context).edit()
            .remove(KEY_AVATAR_PATH_PREFIX + userId)
            .remove(KEY_AVATAR_MIME_PREFIX + userId)
            .remove(KEY_AVATAR_PRESET_PREFIX + userId)
            .apply()
        avatarChangeTick++
    }

    fun getGroupAvatarPath(context: Context, groupId: Long): String? =
        getPrefs(context).getString(KEY_GROUP_AVATAR_PATH_PREFIX + groupId, null)

    fun getGroupAvatarPreset(context: Context, groupId: Long): String? =
        getPrefs(context).getString(KEY_GROUP_AVATAR_PRESET_PREFIX + groupId, null)

    fun getGroupAvatarMimeType(context: Context, groupId: Long): String? =
        getPrefs(context).getString(KEY_GROUP_AVATAR_MIME_PREFIX + groupId, null)

    fun saveGroupAvatarMedia(context: Context, groupId: Long, sourceUri: android.net.Uri, mimeType: String?): String =
        saveAvatarMedia(context, sourceUri, mimeType, File(context.filesDir, "group_avatars"), "group_avatar_${groupId}", KEY_GROUP_AVATAR_PATH_PREFIX + groupId, KEY_GROUP_AVATAR_MIME_PREFIX + groupId, KEY_GROUP_AVATAR_PRESET_PREFIX + groupId)

    fun saveGroupAvatarBitmap(context: Context, groupId: Long, bitmap: Bitmap): String {
        val avatarsDir = File(context.filesDir, "group_avatars")
        if (!avatarsDir.exists()) avatarsDir.mkdirs()
        val file = File(avatarsDir, "group_avatar_${groupId}.jpg")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val path = file.absolutePath
        getPrefs(context).edit()
            .putString(KEY_GROUP_AVATAR_PATH_PREFIX + groupId, path)
            .remove(KEY_GROUP_AVATAR_MIME_PREFIX + groupId)
            .remove(KEY_GROUP_AVATAR_PRESET_PREFIX + groupId)
            .apply()
        avatarChangeTick++
        return path
    }

    fun setGroupAvatarPreset(context: Context, groupId: Long, preset: String) {
        getPrefs(context).edit()
            .putString(KEY_GROUP_AVATAR_PRESET_PREFIX + groupId, preset)
            .remove(KEY_GROUP_AVATAR_PATH_PREFIX + groupId)
            .remove(KEY_GROUP_AVATAR_MIME_PREFIX + groupId)
            .apply()
        avatarChangeTick++
    }

    fun clearGroupAvatar(context: Context, groupId: Long) {
        val path = getPrefs(context).getString(KEY_GROUP_AVATAR_PATH_PREFIX + groupId, null)
        path?.let(::File)?.delete()
        File(context.filesDir, "group_avatars").listFiles()?.filter { it.name.startsWith("group_avatar_${groupId}.") }?.forEach(File::delete)
        getPrefs(context).edit()
            .remove(KEY_GROUP_AVATAR_PATH_PREFIX + groupId)
            .remove(KEY_GROUP_AVATAR_MIME_PREFIX + groupId)
            .remove(KEY_GROUP_AVATAR_PRESET_PREFIX + groupId)
            .apply()
        avatarChangeTick++
    }

    private fun saveAvatarMedia(
        context: Context,
        sourceUri: android.net.Uri,
        mimeType: String?,
        directory: File,
        filePrefix: String,
        pathKey: String,
        mimeKey: String,
        presetKey: String
    ): String {
        directory.mkdirs()
        val extension = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: "img"
        val destination = File(directory, "$filePrefix.$extension")
        directory.listFiles()?.filter { it.name.startsWith("$filePrefix.") && it != destination }?.forEach(File::delete)
        context.contentResolver.openInputStream(sourceUri).use { input ->
            requireNotNull(input) { "Cannot open the selected image." }
            FileOutputStream(destination).use(input::copyTo)
        }
        getPrefs(context).edit()
            .putString(pathKey, destination.absolutePath)
            .putString(mimeKey, mimeType)
            .remove(presetKey)
            .apply()
        avatarChangeTick++
        return destination.absolutePath
    }

    fun getWalletCardImagePath(context: Context, walletId: Long): String? =
        getPrefs(context).getString(KEY_WALLET_CARD_IMAGE_PREFIX + walletId, null)

    fun getWalletCardMimeType(context: Context, walletId: Long): String? =
        getPrefs(context).getString(KEY_WALLET_CARD_MIME_PREFIX + walletId, null)

    fun saveWalletCardMedia(context: Context, walletId: Long, sourceUri: android.net.Uri, mimeType: String?): String {
        val cardsDir = File(context.filesDir, "wallet_cards").apply { mkdirs() }
        val extension = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
            ?: if (mimeType?.startsWith("video/") == true) "mp4" else "img"
        val destination = File(cardsDir, "wallet_card_${walletId}.$extension")
        cardsDir.listFiles()?.filter { it.name.startsWith("wallet_card_${walletId}.") && it != destination }?.forEach(File::delete)
        context.contentResolver.openInputStream(sourceUri).use { input ->
            requireNotNull(input) { "Cannot open the selected media." }
            FileOutputStream(destination).use(input::copyTo)
        }
        getPrefs(context).edit()
            .putString(KEY_WALLET_CARD_IMAGE_PREFIX + walletId, destination.absolutePath)
            .putString(KEY_WALLET_CARD_MIME_PREFIX + walletId, mimeType)
            .apply()
        walletCardImageChangeTick++
        return destination.absolutePath
    }

    fun getSelectedWalletId(context: Context, userId: Long): Long? =
        getPrefs(context).getLong(KEY_SELECTED_WALLET_PREFIX + userId, -1L).takeIf { it > 0L }

    fun getSelectedWalletName(context: Context, userId: Long): String? =
        getPrefs(context).getString(KEY_SELECTED_WALLET_NAME_PREFIX + userId, null)

    fun getSelectedWalletColor(context: Context, userId: Long): String? =
        getPrefs(context).getString(KEY_SELECTED_WALLET_COLOR_PREFIX + userId, null)

    fun setSelectedWallet(context: Context, userId: Long, walletId: Long, name: String, color: String) {
        getPrefs(context).edit()
            .putLong(KEY_SELECTED_WALLET_PREFIX + userId, walletId)
            .putString(KEY_SELECTED_WALLET_NAME_PREFIX + userId, name)
            .putString(KEY_SELECTED_WALLET_COLOR_PREFIX + userId, color)
            .apply()
    }

    fun walletIncludesSavings(context: Context, walletId: Long): Boolean =
        getPrefs(context).getBoolean(KEY_WALLET_INCLUDE_SAVINGS_PREFIX + walletId, false)

    fun setWalletIncludesSavings(context: Context, walletId: Long, include: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_WALLET_INCLUDE_SAVINGS_PREFIX + walletId, include).apply()
    }

    fun saveWalletCardBitmap(context: Context, walletId: Long, bitmap: Bitmap): String {
        val cardsDir = File(context.filesDir, "wallet_cards")
        if (!cardsDir.exists()) cardsDir.mkdirs()
        val file = File(cardsDir, "wallet_card_${walletId}.jpg")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val path = file.absolutePath
        getPrefs(context).edit().putString(KEY_WALLET_CARD_IMAGE_PREFIX + walletId, path).apply()
        walletCardImageChangeTick++
        return path
    }

    fun clearWalletCardImage(context: Context, walletId: Long) {
        val prefs = getPrefs(context)
        val path = prefs.getString(KEY_WALLET_CARD_IMAGE_PREFIX + walletId, null)
        path?.let(::File)?.delete()
        File(context.filesDir, "wallet_cards").listFiles()
            ?.filter { it.name.startsWith("wallet_card_${walletId}.") }
            ?.forEach(File::delete)
        prefs.edit()
            .remove(KEY_WALLET_CARD_IMAGE_PREFIX + walletId)
            .remove(KEY_WALLET_CARD_MIME_PREFIX + walletId)
            .apply()
        walletCardImageChangeTick++
    }

    fun loadBitmap(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        }
    }
}

fun tr(en: String, zh: String): String = AppSettings.tr(en, zh)

