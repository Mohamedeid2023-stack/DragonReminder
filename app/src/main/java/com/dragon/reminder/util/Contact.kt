package com.dragon.reminder.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.dragon.reminder.data.Reminder
import com.dragon.reminder.domain.WhatsApp

/** Call / WhatsApp helpers. Nothing is ever sent or dialled without the user pressing the button. */
object Contact {

    fun dialIntent(phone: String): Intent =
        Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** wa.me link with the message pre-filled; WhatsApp opens and the user presses send. */
    fun whatsappIntent(phone: String, text: String): Intent? {
        val number = WhatsApp.normalize(phone) ?: return null
        return Intent(Intent.ACTION_VIEW, Uri.parse(WhatsApp.url(number, text)))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** Message for this reminder: its own template (or the default for its type), filled in. */
    fun whatsappText(r: Reminder, clientName: String?): String {
        val template = r.whatsappMessage?.takeIf { it.isNotBlank() }
            ?: WhatsApp.defaultTemplate(r.reminderType())
        val name = clientName ?: if (r.reminderType() == com.dragon.reminder.domain.ReminderType.BIRTHDAY) r.title else null
        return WhatsApp.fill(
            template = template,
            name = name,
            amount = r.amount,
            date = Fmt.date(r.triggerAt),
            time = Fmt.time(r.triggerAt),
        )
    }

    fun dial(context: Context, phone: String) = start(context, dialIntent(phone), "لا يوجد تطبيق اتصال")

    /** Opens the dialer and remembers the call so the app can ask for its outcome afterwards. */
    fun call(
        context: Context,
        phone: String,
        name: String?,
        clientId: Long?,
        reminderId: Long? = null,
        title: String? = null,
    ) {
        CallTracker.start(context, PendingCall(phone, name, clientId, reminderId, title, System.currentTimeMillis()))
        dial(context, phone)
    }

    fun whatsapp(context: Context, phone: String, text: String) {
        val intent = whatsappIntent(phone, text)
        if (intent == null) {
            Toast.makeText(context, "رقم الهاتف غير صالح لواتساب", Toast.LENGTH_SHORT).show()
            return
        }
        start(context, intent, "واتساب غير مثبت على الهاتف")
    }

    fun start(context: Context, intent: Intent, errorText: String) {
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, errorText, Toast.LENGTH_SHORT).show()
        }
    }
}
