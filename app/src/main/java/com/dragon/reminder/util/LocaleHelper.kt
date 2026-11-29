package com.dragon.reminder.util

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/** Forces Arabic for the app UI (date/time pickers, number formats) whatever the phone language. */
object LocaleHelper {
    private val arabic: Locale = Locale.forLanguageTag("ar")

    fun wrap(base: Context): Context {
        val config = Configuration(base.resources.configuration)
        config.setLocale(arabic)
        config.setLayoutDirection(arabic)
        return base.createConfigurationContext(config)
    }
}
