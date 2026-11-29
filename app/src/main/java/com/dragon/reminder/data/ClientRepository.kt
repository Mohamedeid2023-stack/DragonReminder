package com.dragon.reminder.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

class ClientRepository(context: Context) {
    private val db = AppDatabase.get(context)
    private val dao = db.clientDao()

    fun observeAll(): Flow<List<Client>> = dao.observeAll()
    fun observe(id: Long): Flow<Client?> = dao.observe(id)
    suspend fun get(id: Long): Client? = dao.get(id)
    fun observeCalls(clientId: Long): Flow<List<CallLog>> = db.callLogDao().observeByClient(clientId)

    /** Insert or update. Returns the client id. */
    suspend fun save(client: Client): Long =
        if (client.id == 0L) dao.insert(client) else {
            dao.update(client); client.id
        }

    /** Deletes the client; its reminders are kept but no longer linked. */
    suspend fun delete(id: Long) {
        db.reminderDao().unlinkClient(id)
        db.callLogDao().unlinkClient(id)
        dao.delete(id)
    }
}
