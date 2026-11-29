package com.dragon.reminder

import android.app.Application
import android.content.Context
import com.dragon.reminder.alarm.Notifications
import com.dragon.reminder.data.BackupManager
import com.dragon.reminder.data.ClientRepository
import com.dragon.reminder.data.FarmRepository
import com.dragon.reminder.data.ReminderRepository
import com.dragon.reminder.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class DragonApp : Application() {
    lateinit var repository: ReminderRepository
        private set
    lateinit var settings: SettingsStore
        private set
    lateinit var clients: ClientRepository
        private set
    lateinit var backup: BackupManager
        private set
    lateinit var farm: FarmRepository
        private set

    /** Survives activities/services so DB writes are never cancelled half-way. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        settings = SettingsStore(this)
        repository = ReminderRepository(this)
        clients = ClientRepository(this)
        backup = BackupManager(this)
        farm = FarmRepository(this)
        Notifications.createChannels(this)
    }
}

val Context.dragonApp: DragonApp
    get() = applicationContext as DragonApp
