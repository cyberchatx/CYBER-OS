package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "store_apps")
data class StoreAppEntity(
    @PrimaryKey val id: String,
    val name: String,
    val packageName: String,
    val category: String,
    val developer: String,
    val license: String,
    val version: String,
    val sizeMb: Float,
    val auditGrade: String,
    val trackersCount: Int,
    val sourceHashPrefix: String,
    val permissionsCsv: String,
    val summary: String,
    val description: String,
    val accentHex: Long,
    val iconKey: String,
    val isInstalled: Boolean,
    val isPinned: Boolean,
    val isVerifiedSource: Boolean = true,
    val installTimestamp: Long = 0L
)

@Entity(tableName = "chat_contacts")
data class ChatContactEntity(
    @PrimaryKey val id: String,
    val name: String,
    val roleLabel: String,
    val statusText: String,
    val peerPublicKeyBase64: String,
    val peerPrivateKeyBase64: String, // Stored strictly locally to allow live round-trip ECDH demo verification
    val safetyNumber: String,
    val shortFingerprint: String,
    val isVerified: Boolean,
    val unreadCount: Int,
    val lastTimestamp: Long,
    val accentHex: Long
)

@Entity(tableName = "encrypted_messages")
data class EncryptedMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val contactId: String,
    val isOutgoing: Boolean,
    val cipherTextBase64: String,
    val ivBase64: String,
    val keyFingerprint: String,
    val algorithm: String,
    val timestamp: Long,
    val burnAfterSeconds: Int = 0
)

@Entity(tableName = "firewall_rules")
data class FirewallRuleEntity(
    @PrimaryKey val id: String,
    val moduleName: String,
    val moduleCategory: String,
    val allowNetwork: Boolean,
    val blockTrackers: Boolean,
    val allowMicrophone: Boolean,
    val allowCamera: Boolean,
    val torRouting: Boolean,
    val blockedRequestsCount: Int,
    val allowedRequestsCount: Int
)

@Entity(tableName = "os_toggles")
data class OsToggleEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subtitle: String,
    val isEnabled: Boolean,
    val impactWeight: Int,
    val iconKey: String,
    val sortOrder: Int
)

@Entity(tableName = "cortex_messages")
data class CortexMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val isUser: Boolean,
    val content: String,
    val modelUsed: String = "",
    val includedContext: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "vault_notes")
data class VaultNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val cipherTextBase64: String,
    val ivBase64: String,
    val keyFingerprint: String,
    val category: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "call_logs")
data class CallLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val phoneNumber: String,
    val displayName: String,
    val simLabel: String,
    val mode: String, // "DIREKT" or "DIALER"
    val timestamp: Long = System.currentTimeMillis()
)
