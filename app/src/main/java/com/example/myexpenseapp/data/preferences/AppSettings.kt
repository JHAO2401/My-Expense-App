package com.example.myexpenseapp.data.preferences

import android.content.Context
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.remote.CloudMediaRepository
import com.example.myexpenseapp.data.remote.CloudMediaRepository.Kind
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
) {
    val displayName: String get()=currencyDisplayName(code,name,AppSettings.currentLanguage)
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

object AppSettings {
    private const val PREFS_NAME = "expense_app_settings"
    private const val KEY_CURRENCY = "selected_currency_code"
    private const val KEY_THEME = "selected_theme_mode"
    private const val KEY_APPEARANCE = "moo_on_appearance_style"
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
        LanguageInfo("zh", "Chinese")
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

    var currentThemeMode by mutableStateOf(ThemeMode.LIGHT)
        private set

    var currentAppearanceStyle by mutableStateOf(AppearanceStyle.CREAM)
        private set

    var mediaSyncError by mutableStateOf<String?>(null)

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

        val themeName = prefs.getString(KEY_THEME, ThemeMode.LIGHT.name) ?: ThemeMode.LIGHT.name
        val restoredMode = runCatching {ThemeMode.valueOf(themeName)}.getOrDefault(ThemeMode.LIGHT)
        // Resolve historical Follow system once; the selected light/dark theme then stays explicit.
        currentThemeMode = if(restoredMode==ThemeMode.SYSTEM) {
            val night=context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
            if(night==android.content.res.Configuration.UI_MODE_NIGHT_YES)ThemeMode.DARK else ThemeMode.LIGHT
        } else restoredMode
        currentAppearanceStyle=AppearanceStyle.restored(prefs.getString(KEY_APPEARANCE,null),currentThemeMode==ThemeMode.DARK)
        if(restoredMode==ThemeMode.SYSTEM) {
            prefs.edit().putString(KEY_THEME,currentThemeMode.name)
                .putString(KEY_APPEARANCE,currentAppearanceStyle.name).apply()
        }

        val langCode = prefs.getString(KEY_LANGUAGE, "en") ?: "en"
        currentLanguage = SUPPORTED_LANGUAGES.find { it.code == langCode }?.code ?: "en"
        updateLocale(context, currentLanguage)
    }

    val locale: Locale get()=languageLocale(currentLanguage)

    fun formatDateTime(timestamp: Long,pattern: String): String =
        formatAppTimestamp(timestamp,pattern,currentLanguage)

    fun setLanguage(context: Context, langCode: String) {
        val selected=SUPPORTED_LANGUAGES.firstOrNull {it.code==langCode}?.code ?: "en"
        currentLanguage = selected
        getPrefs(context).edit().putString(KEY_LANGUAGE, selected).apply()
        updateLocale(context, selected)
    }

    fun tr(en: String, zh: String): String {
        return if (currentLanguage == "zh") zh else en
    }

    private fun updateLocale(context: Context, langCode: String) {
        try {
            val locale = languageLocale(langCode)
            Locale.setDefault(locale)
            val config = context.resources.configuration
            config.setLocale(locale)
            @Suppress("DEPRECATION")
            context.resources.updateConfiguration(config, context.resources.displayMetrics)
        } catch (_: Exception) {}
    }

    fun getLanguageName(context: Context): String {
        return com.example.myexpenseapp.data.entity.languageOptionName(currentLanguage,currentLanguage)
    }

    fun setCurrency(context: Context, code: String) {
        val found = SUPPORTED_CURRENCIES.find { it.code == code } ?: SUPPORTED_CURRENCIES[0]
        if (!hasExchangeRate(found.code)) return
        currentCurrency = found
        getPrefs(context).edit().putString(KEY_CURRENCY, found.code).apply()
    }

    fun getCurrencySymbol(): String = currentCurrency.symbol

    fun hasExchangeRate(currencyCode: String): Boolean = currencyCode == BASE_CURRENCY ||
        exchangeRates[currencyCode]?.let {it.isFinite() && it>0}==true

    fun convertFromBaseCurrency(amount: Double, targetCode: String = currentCurrency.code): Double {
        val rate = exchangeRates[targetCode] ?: 1.0
        return amount * rate
    }

    fun convertToBaseCurrency(amount: Double, sourceCode: String = currentCurrency.code): Double {
        val rate = exchangeRates[sourceCode] ?: 1.0
        return if (rate > 0.0) amount / rate else amount
    }

    /** Convert an entered amount for a MYR ledger write, after checking rate availability. */
    fun convertToBaseMoney(amount: Double,sourceCode: String=currentCurrency.code): Double {
        require(hasExchangeRate(sourceCode)) {"Refresh the exchange rate before saving."}
        return com.example.myexpenseapp.data.entity.positiveStoredMoneyAmount(convertToBaseCurrency(amount,sourceCode))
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
        currentThemeMode=mode
        currentAppearanceStyle=AppearanceStyle.forMode(mode==ThemeMode.DARK)
        getPrefs(context).edit().putString(KEY_THEME,mode.name)
            .putString(KEY_APPEARANCE,currentAppearanceStyle.name).apply()
    }

    fun setAppearanceStyle(context: Context,style: AppearanceStyle) {
        currentAppearanceStyle=style
        currentThemeMode=if(style.dark)ThemeMode.DARK else ThemeMode.LIGHT
        getPrefs(context).edit().putString(KEY_THEME,currentThemeMode.name)
            .putString(KEY_APPEARANCE,style.name).apply()
    }

    fun appearanceStyle(dark: Boolean): AppearanceStyle =
        if(currentThemeMode==ThemeMode.SYSTEM)AppearanceStyle.forMode(dark)
        else currentAppearanceStyle.takeIf {it.dark==dark} ?: AppearanceStyle.forMode(dark)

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

    fun isKeepLoggedIn(context: Context): Boolean = getPrefs(context).getBoolean("keep_logged_in", true)

    fun setKeepLoggedIn(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean("keep_logged_in", enabled).apply()
    }

    fun cacheAuthenticatedUser(context: Context, authId: String, user: AppUser) {
        if (!isKeepLoggedIn(context)) return
        val json = JSONObject().put("id", user.id).put("email", user.email).put("name", user.name)
            .put("createdAt", user.createdAt)
        getPrefs(context).edit().putString("cached_auth_id", authId)
            .putString("cached_app_user", json.toString()).putLong(KEY_LOGGED_IN_USER_ID, user.id).apply()
    }

    fun cachedAuthenticatedUser(context: Context, authId: String): AppUser? = runCatching {
        val prefs = getPrefs(context)
        if (prefs.getString("cached_auth_id", null) != authId) return@runCatching null
        val json = JSONObject(prefs.getString("cached_app_user", null) ?: return@runCatching null)
        AppUser(
            id = json.getLong("id"),
            email = json.getString("email"),
            password = "",
            name = json.getString("name"),
            createdAt = json.getLong("createdAt")
        )
    }.getOrNull()

    fun clearSession(context: Context) {
        setLoggedInUserId(context, null)
        getPrefs(context).edit().remove("cached_auth_id").remove("cached_app_user").apply()
        mediaSyncError = null
    }

    internal fun clearDeletedAccount(context: Context,userId: Long) {
        clearSession(context)
        val prefs=getPrefs(context)
        val editor=prefs.edit()
        prefs.all.keys.filter {it.endsWith("_$userId")}.forEach {editor.remove(it)}
        editor.apply()
        context.getSharedPreferences("group_activity_$userId",Context.MODE_PRIVATE).edit().clear().apply()
        // Media files are replaceable caches; remove cached originals and receipt drafts.
        java.io.File(context.filesDir,"cloud_media").deleteRecursively()
        java.io.File(context.filesDir,"group-card-media").deleteRecursively()
        context.cacheDir.listFiles()?.forEach {it.deleteRecursively()}
    }

    // ---------- Cloud media with a local playback cache ----------
    fun getUserAvatarPath(context: Context, userId: Long): String? =
        getPrefs(context).getString(KEY_AVATAR_PATH_PREFIX + userId, null)

    fun getUserAvatarPreset(context: Context, userId: Long): String? =
        getPrefs(context).getString(KEY_AVATAR_PRESET_PREFIX + userId, null)

    fun getUserAvatarMimeType(context: Context, userId: Long): String? =
        getPrefs(context).getString(KEY_AVATAR_MIME_PREFIX + userId, null)

    suspend fun saveUserAvatarMedia(context: Context, userId: Long, sourceUri: android.net.Uri, mimeType: String?): String =
        CloudMediaRepository.save(context, Kind.PROFILE, userId, sourceUri, mimeType)

    suspend fun saveUserAvatarBitmap(context: Context, userId: Long, bitmap: Bitmap): String =
        CloudMediaRepository.saveBitmap(context, Kind.PROFILE, userId, bitmap)

    suspend fun setUserAvatarPreset(context: Context, userId: Long, preset: String) =
        CloudMediaRepository.setPreset(context, Kind.PROFILE, userId, preset)

    suspend fun clearUserAvatar(context: Context, userId: Long) =
        CloudMediaRepository.setPreset(context, Kind.PROFILE, userId, null)

    fun getGroupAvatarPath(context: Context, groupId: Long): String? =
        getPrefs(context).getString(KEY_GROUP_AVATAR_PATH_PREFIX + groupId, null)

    fun getGroupAvatarPreset(context: Context, groupId: Long): String? =
        getPrefs(context).getString(KEY_GROUP_AVATAR_PRESET_PREFIX + groupId, null)

    fun getGroupAvatarMimeType(context: Context, groupId: Long): String? =
        getPrefs(context).getString(KEY_GROUP_AVATAR_MIME_PREFIX + groupId, null)

    suspend fun saveGroupAvatarMedia(context: Context, groupId: Long, sourceUri: android.net.Uri, mimeType: String?): String =
        CloudMediaRepository.save(context, Kind.GROUP, groupId, sourceUri, mimeType)

    suspend fun saveGroupAvatarBitmap(context: Context, groupId: Long, bitmap: Bitmap): String =
        CloudMediaRepository.saveBitmap(context, Kind.GROUP, groupId, bitmap)

    suspend fun setGroupAvatarPreset(context: Context, groupId: Long, preset: String) =
        CloudMediaRepository.setPreset(context, Kind.GROUP, groupId, preset)

    suspend fun clearGroupAvatar(context: Context, groupId: Long) =
        CloudMediaRepository.setPreset(context, Kind.GROUP, groupId, null)

    fun getWalletCardImagePath(context: Context, walletId: Long): String? =
        getPrefs(context).getString(KEY_WALLET_CARD_IMAGE_PREFIX + walletId, null)

    fun getWalletCardMimeType(context: Context, walletId: Long): String? =
        getPrefs(context).getString(KEY_WALLET_CARD_MIME_PREFIX + walletId, null)

    suspend fun saveWalletCardMedia(context: Context, walletId: Long, sourceUri: android.net.Uri, mimeType: String?): String =
        CloudMediaRepository.save(context, Kind.WALLET, walletId, sourceUri, mimeType)

    fun cachedMediaPath(context: Context, kind: Kind, id: Long): String? = when (kind) {
        Kind.PROFILE -> getUserAvatarPath(context, id)
        Kind.GROUP -> getGroupAvatarPath(context, id)
        Kind.WALLET -> getWalletCardImagePath(context, id)
    }

    fun cachedMediaMime(context: Context, kind: Kind, id: Long): String? = when (kind) {
        Kind.PROFILE -> getUserAvatarMimeType(context, id)
        Kind.GROUP -> getGroupAvatarMimeType(context, id)
        Kind.WALLET -> getWalletCardMimeType(context, id)
    }

    fun cachedMediaPreset(context: Context, kind: Kind, id: Long): String? = when (kind) {
        Kind.PROFILE -> getUserAvatarPreset(context, id)
        Kind.GROUP -> getGroupAvatarPreset(context, id)
        Kind.WALLET -> null
    }

    fun cloudMediaVersion(context: Context, kind: Kind, id: Long): String? =
        getPrefs(context).getString("cloud_media_version_${kind.folder}_$id", null)

    fun cacheCloudMedia(context: Context, kind: Kind, id: Long, path: String?, mime: String?, preset: String?, version: String) {
        val previousPath = cachedMediaPath(context, kind, id)
        val changed = previousPath != path || cachedMediaMime(context, kind, id) != mime ||
            cachedMediaPreset(context, kind, id) != preset || cloudMediaVersion(context, kind, id) != version
        val keys = when (kind) {
            Kind.PROFILE -> Triple(KEY_AVATAR_PATH_PREFIX, KEY_AVATAR_MIME_PREFIX, KEY_AVATAR_PRESET_PREFIX)
            Kind.GROUP -> Triple(KEY_GROUP_AVATAR_PATH_PREFIX, KEY_GROUP_AVATAR_MIME_PREFIX, KEY_GROUP_AVATAR_PRESET_PREFIX)
            Kind.WALLET -> Triple(KEY_WALLET_CARD_IMAGE_PREFIX, KEY_WALLET_CARD_MIME_PREFIX, "unused_wallet_preset_")
        }
        getPrefs(context).edit()
            .putString(keys.first + id, path)
            .putString(keys.second + id, mime)
            .putString(keys.third + id, preset)
            .putString("cloud_media_version_${kind.folder}_$id", version)
            .apply()
        if (changed) {
            if (kind == Kind.WALLET) walletCardImageChangeTick++ else avatarChangeTick++
        }
        if (previousPath != null && previousPath != path) File(previousPath).delete()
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

    suspend fun saveWalletCardBitmap(context: Context, walletId: Long, bitmap: Bitmap): String =
        CloudMediaRepository.saveBitmap(context, Kind.WALLET, walletId, bitmap)

    suspend fun clearWalletCardImage(context: Context, walletId: Long) =
        CloudMediaRepository.setPreset(context, Kind.WALLET, walletId, null)

    fun loadBitmap(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 512) sample *= 2
            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (_: Exception) {
            null
        }
    }
}

fun tr(en: String, zh: String): String = AppSettings.tr(en, zh)

