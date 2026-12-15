package com.example.myexpenseapp.data.preferences

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Display text follows the app selection even when Android restores another system locale. */
internal fun languageLocale(language: String): Locale =
    if(language=="zh") Locale.SIMPLIFIED_CHINESE else Locale.ENGLISH

/** Format a timestamp in the selected app language. */
internal fun formatAppTimestamp(timestamp: Long,pattern: String,language: String): String {
    val localizedPattern=if(language=="zh")when(pattern) {
        "h:mm a"->"ah:mm"
        "d MMM"->"M月d日"
        "EEE, d MMM"->"M月d日 EEE"
        "d MMM, h:mm a"->"M月d日 ah:mm"
        "dd MMM yyyy"->"yyyy年M月d日"
        "dd MMM · h:mm a"->"M月d日 · ah:mm"
        "EEEE, dd MMM"->"M月d日 EEEE"
        else->pattern
    } else pattern
    return SimpleDateFormat(localizedPattern,languageLocale(language)).format(Date(timestamp))
}

/** Get the translated name of a currency. */
internal fun currencyDisplayName(code: String,fallback: String,language: String): String {
    if(language!="zh")return fallback
    return when(code) {
        "MYR"->"马来西亚令吉";"USD"->"美元";"SGD"->"新加坡元";"EUR"->"欧元";"GBP"->"英镑"
        "JPY"->"日元";"CNY"->"人民币";"IDR"->"印度尼西亚盾";"AUD"->"澳元";"THB"->"泰铢"
        else->fallback
    }
}
