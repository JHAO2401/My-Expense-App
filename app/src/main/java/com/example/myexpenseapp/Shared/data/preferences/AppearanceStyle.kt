package com.example.myexpenseapp.data.preferences

/** List the app's selectable colour styles. */
enum class AppearanceStyle(val dark: Boolean,val english: String,val chinese: String) {
    CREAM(false,"Cream","奶油"),
    COCOA(true,"Cocoa","可可"),
    GOLD(true,"Black & gold","黑金"),
    ROSE(false,"Rose","粉色"),
    MACARON(false,"Macaron","马卡龙"),
    SILVER(true,"Midnight silver","银黑"),
    ICE(false,"Ice blue","冰蓝"),
    NAVY(true,"Deep blue","深蓝色");

    val isModeDefault: Boolean get()=this==forMode(dark)
    val label: String get()=if(isModeDefault) {
        if(dark)AppSettings.tr("Default dark","默认深色") else AppSettings.tr("Default light","默认浅色")
    } else AppSettings.tr(english,chinese)
    companion object {
        /** Choose the colour style for this theme mode. */
        fun forMode(dark: Boolean)=if(dark)COCOA else CREAM
        /** Restore a saved colour style choice. */
        fun restored(value: String?,dark: Boolean)=entries.firstOrNull {it.name==value}?.takeIf {it.dark==dark} ?: forMode(dark)
    }
}
