package com.dragon.reminder.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "clients")
data class Client(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun hasPhone(): Boolean = !phone.isNullOrBlank()
}

@Dao
interface ClientDao {
    @Query("SELECT * FROM clients ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<Client>>

    @Query("SELECT * FROM clients WHERE id = :id")
    fun observe(id: Long): Flow<Client?>

    @Query("SELECT * FROM clients WHERE id = :id")
    suspend fun get(id: Long): Client?

    @Query("SELECT * FROM clients")
    suspend fun getAll(): List<Client>

    @Query("DELETE FROM clients")
    suspend fun deleteAll()

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<Client>)

    @Insert
    suspend fun insert(client: Client): Long

    @Update
    suspend fun update(client: Client)

    @Query("DELETE FROM clients WHERE id = :id")
    suspend fun delete(id: Long)
}
