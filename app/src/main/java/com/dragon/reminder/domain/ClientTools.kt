package com.dragon.reminder.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/** Heads-up options before the main alarm (minutes; 0 = off). */
val PRE_REMINDER_OPTIONS: List<Pair<Int, String>> = listOf(
    0 to "بدون",
    15 to "قبلها بربع ساعة",
    30 to "قبلها بنصف ساعة",
    60 to "قبلها بساعة",
    24 * 60 to "قبلها بيوم",
)

fun preReminderLabel(minutes: Int): String =
    PRE_REMINDER_OPTIONS.firstOrNull { it.first == minutes }?.second ?: "قبلها بـ $minutes دقيقة"

object Money {
    const val CURRENCY = "ج.م"
    private val format = DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.US))

    fun format(value: Double): String = "${format.format(value)} $CURRENCY"

    /** Parses user input such as "1,500", "١٥٠٠" or "1500.5"; null when empty/invalid. */
    fun parse(text: String): Double? {
        val western = text.trim().map { c ->
            when (c) {
                in '٠'..'٩' -> '0' + (c - '٠')
                in '۰'..'۹' -> '0' + (c - '۰')
                '٫' -> '.'
                else -> c
            }
        }.joinToString("").replace(",", "").replace("٬", "").replace(" ", "")
        if (western.isEmpty()) return null
        return western.toDoubleOrNull()?.takeIf { it >= 0 }
    }

    /** Keeps only characters valid while typing an amount. */
    fun sanitizeInput(text: String): String =
        text.filter { it.isDigit() || it == '.' || it == ',' || it == '٫' }.take(14)
}

object WhatsApp {
    const val DEFAULT_COUNTRY_CODE = "20" // Egypt

    /**
     * Converts a phone number to the international digits-only form wa.me needs.
     * "0100 123 4567" -> "201001234567", "+20 100..." -> "20100...", "00966..." -> "966...".
     * Returns null when there are too few digits.
     */
    fun normalize(phone: String?, countryCode: String = DEFAULT_COUNTRY_CODE): String? {
        if (phone.isNullOrBlank()) return null
        val westernised = phone.map { c ->
            when (c) {
                in '٠'..'٩' -> '0' + (c - '٠')
                in '۰'..'۹' -> '0' + (c - '۰')
                else -> c
            }
        }.joinToString("")
        var digits = westernised.filter { it.isDigit() }
        if (digits.length < 7) return null
        digits = when {
            westernised.trim().startsWith("+") -> digits
            digits.startsWith("00") -> digits.drop(2)
            digits.startsWith("0") -> countryCode + digits.drop(1)
            digits.startsWith(countryCode) -> digits
            else -> countryCode + digits
        }
        return digits
    }

    /** Fills {الاسم} {المبلغ} {التاريخ} {الوقت} in [template]. */
    fun fill(template: String, name: String?, amount: Double?, date: String, time: String): String =
        template
            .replace("{الاسم}", name?.takeIf { it.isNotBlank() } ?: "")
            .replace("{المبلغ}", amount?.let { Money.format(it) } ?: "")
            .replace("{التاريخ}", date)
            .replace("{الوقت}", time)
            .replace(Regex("[ \\t]{2,}"), " ")
            .trim()

    fun defaultTemplate(type: ReminderType): String = when (type) {
        ReminderType.COLLECTION ->
            "السلام عليكم أستاذ {الاسم}، نذكّر حضرتك بموعد سداد مبلغ {المبلغ} المستحق {التاريخ}. شكراً لحضرتك."
        ReminderType.MEETING ->
            "السلام عليكم أستاذ {الاسم}، نذكّر حضرتك بموعد الاجتماع {التاريخ} الساعة {الوقت}."
        ReminderType.FOLLOW_UP ->
            "السلام عليكم أستاذ {الاسم}، أتواصل مع حضرتك للمتابعة. هل يناسبك الحديث الآن؟"
        ReminderType.CALL_CLIENT ->
            "السلام عليكم أستاذ {الاسم}، حاولت الاتصال بحضرتك. أرجو التواصل عند التفرغ."
        ReminderType.BIRTHDAY ->
            "كل سنة وأنت طيب يا {الاسم} 🎂🎉 ربنا يسعدك ويحقق لك كل أمنياتك."
        else -> "السلام عليكم أستاذ {الاسم}، "
    }

    fun url(normalizedPhone: String, text: String): String =
        "https://wa.me/$normalizedPhone?text=" + java.net.URLEncoder.encode(text, "UTF-8").replace("+", "%20")
}
