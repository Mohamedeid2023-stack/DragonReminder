package com.dragon.reminder.ui

import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.dragon.reminder.alarm.AlarmService
import com.dragon.reminder.data.Client
import com.dragon.reminder.data.Reminder
import com.dragon.reminder.domain.Money
import com.dragon.reminder.util.Contact
import com.dragon.reminder.util.CallTracker
import com.dragon.reminder.util.PendingCall
import com.dragon.reminder.dragonApp
import com.dragon.reminder.ui.components.DragonLogo
import com.dragon.reminder.ui.theme.DragonColors
import com.dragon.reminder.ui.theme.DragonTheme
import com.dragon.reminder.util.Fmt
import com.dragon.reminder.util.LocaleHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Full-screen alarm shown over the lock screen while a reminder is ringing. */
class AlarmActivity : ComponentActivity() {

    companion object {
        const val EXTRA_ID = "reminder_id"
        const val ACTION_SHOW = "com.dragon.reminder.action.SHOW_ALARM"
        const val ACTION_CALL = "com.dragon.reminder.action.CALL"

        fun newIntent(context: Context, id: Long, call: Boolean): Intent =
            Intent(context, AlarmActivity::class.java)
                .setAction(if (call) ACTION_CALL else ACTION_SHOW)
                .putExtra(EXTRA_ID, id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
    }

    private val shownId = mutableLongStateOf(-1L)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        handle(intent)
        setContent { DragonTheme { AlarmRoute() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        val id = intent?.getLongExtra(EXTRA_ID, -1L) ?: -1L
        if (id >= 0) shownId.longValue = id
        if (intent?.action == ACTION_CALL && id >= 0) {
            lifecycleScope.launch {
                val r = dragonApp.repository.get(id)
                val phone = r?.phone
                AlarmService.send(this@AlarmActivity, AlarmService.ACTION_STOP, id)
                if (r != null && !phone.isNullOrBlank()) {
                    val clientName = r.clientId?.let { dragonApp.clients.get(it)?.name }
                    trackCall(r, phone, clientName)
                    dial(phone)
                } else {
                    finish()
                }
            }
        }
    }

    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun stop(id: Long) {
        AlarmService.send(this, AlarmService.ACTION_STOP, id)
        if (AlarmService.ringing.value == null) finish()
    }

    private fun snooze(id: Long) {
        AlarmService.send(this, AlarmService.ACTION_SNOOZE, id)
        if (AlarmService.ringing.value == null) finish()
    }

    private fun trackCall(r: Reminder, phone: String, clientName: String?) {
        CallTracker.start(
            this,
            PendingCall(phone, clientName ?: r.title, r.clientId, r.id, r.title, System.currentTimeMillis()),
        )
    }

    /** Opens the dialer pre-filled; the user presses the call button himself. */
    private fun dial(phone: String) = openAfterUnlock(Contact.dialIntent(phone), "لا يوجد تطبيق اتصال")

    /** Opens WhatsApp with the message ready; the user presses send himself. */
    private fun whatsapp(phone: String, text: String) {
        val intent = Contact.whatsappIntent(phone, text)
        if (intent == null) {
            Toast.makeText(this, "رقم الهاتف غير صالح لواتساب", Toast.LENGTH_SHORT).show()
            return
        }
        openAfterUnlock(intent, "واتساب غير مثبت على الهاتف")
    }

    private fun openAfterUnlock(target: Intent, errorText: String) {
        val go = {
            try {
                startActivity(target)
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(this, errorText, Toast.LENGTH_SHORT).show()
            }
            finish()
        }
        val km = getSystemService(KeyguardManager::class.java)
        if (km != null && km.isKeyguardLocked) {
            km.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() { go() }
                override fun onDismissCancelled() { finish() }
                override fun onDismissError() { go() }
            })
        } else {
            go()
        }
    }

    @Composable
    private fun AlarmRoute() {
        val ringing by AlarmService.ringing.collectAsStateWithLifecycle()
        val id = ringing ?: shownId.longValue
        var wasRinging by remember { mutableStateOf(false) }

        LaunchedEffect(ringing) {
            if (ringing != null) {
                wasRinging = true
                shownId.longValue = ringing!!
            } else if (wasRinging) {
                finish()
            }
        }

        val reminder by produceState<Reminder?>(null, id) {
            dragonApp.repository.observe(id).collect { value = it }
        }
        val clientId = reminder?.clientId
        val client by produceState<Client?>(null, clientId) {
            if (clientId == null) value = null
            else dragonApp.clients.observe(clientId).collect { value = it }
        }

        AlarmScreen(
            reminder = reminder,
            clientName = client?.name,
            onStop = { stop(id) },
            onSnooze = { snooze(id) },
            onCall = { phone ->
                AlarmService.send(this, AlarmService.ACTION_STOP, id)
                reminder?.let { trackCall(it, phone, client?.name) }
                dial(phone)
            },
            onWhatsApp = { r, phone ->
                AlarmService.send(this, AlarmService.ACTION_STOP, id)
                whatsapp(phone, Contact.whatsappText(r, client?.name))
            },
        )
    }
}

@Composable
private fun AlarmScreen(
    reminder: Reminder?,
    clientName: String?,
    onStop: () -> Unit,
    onSnooze: () -> Unit,
    onCall: (String) -> Unit,
    onWhatsApp: (Reminder, String) -> Unit,
) {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scale",
    )
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1_000)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(DragonColors.Black, DragonColors.GreenDeep, DragonColors.Black)
                )
            )
            .systemBarsPadding()
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(Fmt.time(now), color = DragonColors.Text, fontSize = 52.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.height(18.dp))
            DragonLogo(size = 150.dp, modifier = Modifier.scale(scale))
            Spacer(Modifier.height(18.dp))

            if (reminder != null) {
                val type = reminder.reminderType()
                Text(
                    "${type.emoji} ${type.label}",
                    color = DragonColors.Gold,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    reminder.title,
                    color = DragonColors.Text,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                if (reminder.message.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        reminder.message,
                        color = DragonColors.TextDim,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "⏰ " + Fmt.dateTime(reminder.nextFireAt()),
                    color = DragonColors.GoldLight,
                    fontSize = 15.sp,
                )
                if (!clientName.isNullOrBlank()) {
                    Text("👤 $clientName", color = DragonColors.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
                reminder.amount?.let { amount ->
                    Text(
                        "💰 " + Money.format(amount),
                        color = DragonColors.Gold,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (reminder.hasPhone()) {
                    Text("📞 ${reminder.phone}", color = DragonColors.Text, fontSize = 16.sp)
                }
            } else {
                Text("DRAGON REMINDER", color = DragonColors.Gold, fontSize = 24.sp, fontWeight = FontWeight.Black)
            }

            Spacer(Modifier.height(36.dp))

            Button(
                onClick = onStop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DragonColors.Gold,
                    contentColor = DragonColors.Black,
                ),
            ) { Text("⏹  إيقاف التنبيه", fontSize = 20.sp, fontWeight = FontWeight.Bold) }

            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = onSnooze,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(2.dp, DragonColors.Gold),
            ) {
                Text(
                    "💤  غفوة ${reminder?.snoozeMinutes ?: 5} دقائق",
                    fontSize = 18.sp,
                    color = DragonColors.GoldLight,
                )
            }

            val phone = reminder?.phone
            if (reminder != null && !phone.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onCall(phone) },
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp),
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DragonColors.GreenBright,
                            contentColor = DragonColors.Text,
                        ),
                    ) { Text("📞 اتصال الآن", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = { onWhatsApp(reminder, phone) },
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp),
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WhatsAppGreen,
                            contentColor = Color.White,
                        ),
                    ) { Text("💬 واتساب", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

private val WhatsAppGreen = Color(0xFF1FA855)
