package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StoreAppDao {
    @Query("SELECT * FROM store_apps ORDER BY isInstalled DESC, isPinned DESC, name ASC")
    fun observeAll(): Flow<List<StoreAppEntity>>

    @Query("SELECT * FROM store_apps WHERE isPinned = 1 AND isInstalled = 1 ORDER BY name ASC")
    fun observePinnedInstalled(): Flow<List<StoreAppEntity>>

    @Query("SELECT * FROM store_apps")
    suspend fun getAllSnapshot(): List<StoreAppEntity>

    @Query("SELECT COUNT(*) FROM store_apps")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(apps: List<StoreAppEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOne(app: StoreAppEntity)

    @Query("UPDATE store_apps SET isInstalled = :installed, isPinned = :pinned, installTimestamp = :ts WHERE id = :id")
    suspend fun updateInstallState(id: String, installed: Boolean, pinned: Boolean, ts: Long)

    @Query("UPDATE store_apps SET isPinned = :pinned WHERE id = :id")
    suspend fun updatePinned(id: String, pinned: Boolean)

    @Query("DELETE FROM store_apps WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_contacts ORDER BY lastTimestamp DESC")
    fun observeContacts(): Flow<List<ChatContactEntity>>

    @Query("SELECT COUNT(*) FROM chat_contacts")
    suspend fun contactCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContacts(contacts: List<ChatContactEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: ChatContactEntity)

    @Query("UPDATE chat_contacts SET isVerified = :verified WHERE id = :contactId")
    suspend fun setContactVerified(contactId: String, verified: Boolean)

    @Query("UPDATE chat_contacts SET lastTimestamp = :ts, unreadCount = :unread WHERE id = :contactId")
    suspend fun updateContactMeta(contactId: String, ts: Long, unread: Int)

    @Query("SELECT * FROM encrypted_messages WHERE contactId = :contactId ORDER BY timestamp ASC")
    fun observeMessages(contactId: String): Flow<List<EncryptedMessageEntity>>

    @Query("SELECT * FROM chat_contacts")
    suspend fun getContactsSnapshot(): List<ChatContactEntity>

    @Query("SELECT * FROM encrypted_messages")
    suspend fun getAllMessagesSnapshot(): List<EncryptedMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<EncryptedMessageEntity>)

    @Query("SELECT * FROM encrypted_messages ORDER BY timestamp DESC")
    fun observeAllMessages(): Flow<List<EncryptedMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: EncryptedMessageEntity): Long

    @Query("DELETE FROM encrypted_messages WHERE id = :id")
    suspend fun deleteMessageById(id: Long)

    @Query("DELETE FROM encrypted_messages WHERE contactId = :contactId")
    suspend fun clearConversation(contactId: String)

    @Query("DELETE FROM chat_contacts WHERE id = :contactId")
    suspend fun deleteContact(contactId: String)
}

@Dao
interface FirewallDao {
    @Query("SELECT * FROM firewall_rules ORDER BY moduleName ASC")
    fun observeRules(): Flow<List<FirewallRuleEntity>>

    @Query("SELECT * FROM firewall_rules")
    suspend fun getAllSnapshot(): List<FirewallRuleEntity>

    @Query("SELECT COUNT(*) FROM firewall_rules")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rules: List<FirewallRuleEntity>)

    @Update
    suspend fun updateRule(rule: FirewallRuleEntity)
}

@Dao
interface OsToggleDao {
    @Query("SELECT * FROM os_toggles ORDER BY sortOrder ASC")
    fun observeToggles(): Flow<List<OsToggleEntity>>

    @Query("SELECT * FROM os_toggles")
    suspend fun getAllSnapshot(): List<OsToggleEntity>

    @Query("SELECT COUNT(*) FROM os_toggles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(toggles: List<OsToggleEntity>)

    @Query("UPDATE os_toggles SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)
}

@Dao
interface CortexDao {
    @Query("SELECT * FROM cortex_messages ORDER BY timestamp ASC, id ASC")
    fun observeHistory(): Flow<List<CortexMessageEntity>>

    @Query("SELECT * FROM cortex_messages ORDER BY timestamp ASC, id ASC")
    suspend fun getAllSnapshot(): List<CortexMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(msgs: List<CortexMessageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(msg: CortexMessageEntity): Long

    @Query("DELETE FROM cortex_messages")
    suspend fun clearAll()
}

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_notes ORDER BY updatedAt DESC")
    fun observeNotes(): Flow<List<VaultNoteEntity>>

    @Query("SELECT * FROM vault_notes")
    suspend fun getAllSnapshot(): List<VaultNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(notes: List<VaultNoteEntity>)

    @Query("SELECT COUNT(*) FROM vault_notes")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: VaultNoteEntity): Long

    @Query("DELETE FROM vault_notes WHERE id = :id")
    suspend fun deleteNote(id: Long)
}

@Dao
interface CallLogDao {
    @Query("SELECT * FROM call_logs ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<CallLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: CallLogEntity): Long

    @Query("DELETE FROM call_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM call_logs")
    suspend fun clearAll()
}
