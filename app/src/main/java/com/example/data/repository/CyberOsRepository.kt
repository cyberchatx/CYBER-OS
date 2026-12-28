package com.example.data.repository

import android.content.Context
import com.example.data.crypto.CryptoSelfTestResult
import com.example.data.crypto.CyberCryptoEngine
import com.example.data.db.CallLogEntity
import com.example.data.db.ChatContactEntity
import com.example.data.db.CortexMessageEntity
import com.example.data.db.CyberOsDatabase
import com.example.data.db.EncryptedMessageEntity
import com.example.data.db.FirewallRuleEntity
import com.example.data.db.OsToggleEntity
import com.example.data.db.SeedData
import com.example.data.db.StoreAppEntity
import com.example.data.db.VaultNoteEntity
import com.example.data.system.DeviceTelemetry
import com.example.data.system.SystemAuditReport
import com.example.data.system.SystemTelemetryProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.UUID

data class DecryptedMessage(
    val entity: EncryptedMessageEntity,
    val plaintext: String
)

data class DecryptedVaultNote(
    val entity: VaultNoteEntity,
    val content: String
)

data class SandboxVerification(
    val exists: Boolean,
    val path: String,
    val sizeBytes: Long,
    val sha256Hex: String
)

class CyberOsRepository(
    private val db: CyberOsDatabase,
    val crypto: CyberCryptoEngine,
    private val telemetry: SystemTelemetryProvider
) {
    private val storeDao = db.storeAppDao()
    private val chatDao = db.chatDao()
    private val firewallDao = db.firewallDao()
    private val toggleDao = db.osToggleDao()
    private val cortexDao = db.cortexDao()
    private val vaultDao = db.vaultDao()
    private val callLogDao = db.callLogDao()

    val storeApps: Flow<List<StoreAppEntity>> = storeDao.observeAll()
    val pinnedApps: Flow<List<StoreAppEntity>> = storeDao.observePinnedInstalled()
    val contacts: Flow<List<ChatContactEntity>> = chatDao.observeContacts()
    val allEncryptedMessages: Flow<List<EncryptedMessageEntity>> = chatDao.observeAllMessages()
    val firewallRules: Flow<List<FirewallRuleEntity>> = firewallDao.observeRules()
    val osToggles: Flow<List<OsToggleEntity>> = toggleDao.observeToggles()
    val cortexMessages: Flow<List<CortexMessageEntity>> = cortexDao.observeHistory()
    val vaultNotes: Flow<List<VaultNoteEntity>> = vaultDao.observeNotes()
    val callLogs: Flow<List<CallLogEntity>> = callLogDao.observeAll()

    fun observeMessagesForContact(contactId: String): Flow<List<EncryptedMessageEntity>> =
        chatDao.observeMessages(contactId)

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (toggleDao.count() == 0) {
            toggleDao.insertAll(SeedData.osToggles())
        }
        // Remove any legacy fictional demo entries and keep only real built-in modules
        val existingApps = storeDao.getAllSnapshot()
        val realById = SeedData.storeApps().associateBy { it.id }
        for (old in existingApps) {
            if (old.id !in SeedData.REAL_APP_IDS) {
                storeDao.deleteById(old.id)
            }
        }
        val existingIds = existingApps.associateBy { it.id }
        val toUpsert = realById.values.map { fresh ->
            val prev = existingIds[fresh.id]
            if (prev != null) {
                fresh.copy(
                    isInstalled = true,
                    isPinned = prev.isPinned,
                    installTimestamp = if (prev.installTimestamp > 0L) prev.installTimestamp else fresh.installTimestamp
                )
            } else {
                fresh
            }
        }
        storeDao.insertAll(toUpsert)

        val currentRules = firewallDao.getAllSnapshot()
        if (currentRules.isEmpty() || currentRules.any { it.id in setOf("fw_krypta", "fw_nordic", "fw_store", "fw_nebel") }) {
            firewallDao.insertAll(SeedData.firewallRules())
        }
    }

    suspend fun addCallLog(phoneNumber: String, displayName: String, simLabel: String, mode: String) =
        withContext(Dispatchers.IO) {
            callLogDao.insert(
                CallLogEntity(
                    phoneNumber = phoneNumber,
                    displayName = displayName.ifBlank { phoneNumber },
                    simLabel = simLabel,
                    mode = mode,
                    timestamp = System.currentTimeMillis()
                )
            )
        }

    suspend fun deleteCallLog(id: Long) = withContext(Dispatchers.IO) {
        callLogDao.deleteById(id)
    }

    suspend fun clearCallLogs() = withContext(Dispatchers.IO) {
        callLogDao.clearAll()
    }

    fun getTelemetry(): DeviceTelemetry = telemetry.snapshot()

    suspend fun setOsToggle(id: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        toggleDao.setEnabled(id, enabled)
    }

    suspend fun provisionAppSandbox(context: Context, app: StoreAppEntity): SandboxVerification =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "cyber_sandboxes/${app.id}")
            if (!dir.exists()) dir.mkdirs()
            val manifestFile = File(dir, "manifest.json")
            val manifestJson = JSONObject().apply {
                put("appId", app.id)
                put("name", app.name)
                put("packageName", app.packageName)
                put("version", app.version)
                put("license", app.license)
                put("permissions", app.permissionsCsv)
                put("sourceHashPrefix", app.sourceHashPrefix)
                put("provisionedAt", System.currentTimeMillis())
                put("deviceFingerprint", crypto.deviceShortFingerprint)
            }.toString(2)
            val bytes = manifestJson.toByteArray(StandardCharsets.UTF_8)
            manifestFile.writeBytes(bytes)
            val hash = sha256Bytes(bytes)
            storeDao.updateInstallState(app.id, installed = true, pinned = app.isPinned, ts = System.currentTimeMillis())
            SandboxVerification(
                exists = manifestFile.exists(),
                path = manifestFile.absolutePath,
                sizeBytes = manifestFile.length(),
                sha256Hex = hash
            )
        }

    suspend fun verifyAppSandbox(context: Context, appId: String): SandboxVerification =
        withContext(Dispatchers.IO) {
            val manifestFile = File(context.filesDir, "cyber_sandboxes/$appId/manifest.json")
            if (!manifestFile.exists()) {
                return@withContext SandboxVerification(false, manifestFile.absolutePath, 0L, "")
            }
            val bytes = manifestFile.readBytes()
            SandboxVerification(
                exists = true,
                path = manifestFile.absolutePath,
                sizeBytes = bytes.size.toLong(),
                sha256Hex = sha256Bytes(bytes)
            )
        }

    suspend fun uninstallAppAndDeleteSandbox(context: Context, appId: String) = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "cyber_sandboxes/$appId")
        if (dir.exists()) dir.deleteRecursively()
        storeDao.updateInstallState(appId, installed = false, pinned = false, ts = 0L)
    }

    suspend fun setAppPinned(appId: String, pinned: Boolean) = withContext(Dispatchers.IO) {
        storeDao.updatePinned(appId, pinned)
    }

    suspend fun updateFirewallRule(rule: FirewallRuleEntity) = withContext(Dispatchers.IO) {
        firewallDao.updateRule(rule)
    }

    suspend fun runSystemSecurityAudit(
        unverifiedContactsCount: Int,
        activeTogglesCount: Int,
        totalTogglesCount: Int
    ): Pair<SystemAuditReport, CryptoSelfTestResult> = withContext(Dispatchers.IO) {
        val selfTest = crypto.runSelfTest()
        val report = telemetry.runRealSystemAudit(
            unverifiedContactsCount = unverifiedContactsCount,
            activeTogglesCount = activeTogglesCount,
            totalTogglesCount = totalTogglesCount,
            cryptoPassed = selfTest.passed
        )
        report to selfTest
    }

    private fun sha256Bytes(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    suspend fun createContact(name: String, roleLabel: String, peerPublicKeyBase64: String? = null): ChatContactEntity =
        withContext(Dispatchers.IO) {
            val cleanPub: String
            val safety: String
            val shortFp: String
            if (!peerPublicKeyBase64.isNullOrBlank()) {
                val peerBytes = android.util.Base64.decode(peerPublicKeyBase64.trim(), android.util.Base64.NO_WRAP)
                // Validate key format strictly via KeyFactory
                java.security.KeyFactory.getInstance("EC")
                    .generatePublic(java.security.spec.X509EncodedKeySpec(peerBytes))
                cleanPub = peerPublicKeyBase64.trim()
                safety = crypto.computeSafetyNumber(crypto.deviceKeyPair.public.encoded, peerBytes)
                shortFp = crypto.shortFingerprint(peerBytes)
            } else {
                val keys = crypto.createContactKeyMaterial()
                cleanPub = keys.publicKeyBase64
                safety = keys.safetyNumber
                shortFp = keys.shortFingerprint
            }
            val palette = listOf(0xFF00E5FF, 0xFF00F0A8, 0xFF7C8CFF, 0xFFFFB020, 0xFFFF5E7D)
            val contact = ChatContactEntity(
                id = "c_${UUID.randomUUID().toString().take(8)}",
                name = name.trim(),
                roleLabel = roleLabel.trim().ifBlank { "Verschlüsselter Kanal" },
                statusText = "E2EE-Schlüssel hinterlegt",
                peerPublicKeyBase64 = cleanPub,
                peerPrivateKeyBase64 = "",
                safetyNumber = safety,
                shortFingerprint = shortFp,
                isVerified = false,
                unreadCount = 0,
                lastTimestamp = System.currentTimeMillis(),
                accentHex = palette[(name.hashCode() and 0x7FFFFFFF) % palette.size]
            )
            chatDao.insertContact(contact)
            contact
        }

    suspend fun sendEncryptedMessage(
        contact: ChatContactEntity,
        plaintext: String,
        burnAfterSeconds: Int = 0
    ): EncryptedMessageEntity = withContext(Dispatchers.IO) {
        val enc = crypto.encryptForPeer(plaintext, contact.peerPublicKeyBase64)
        val now = System.currentTimeMillis()
        val entity = EncryptedMessageEntity(
            contactId = contact.id,
            isOutgoing = true,
            cipherTextBase64 = enc.cipherTextBase64,
            ivBase64 = enc.ivBase64,
            keyFingerprint = enc.keyFingerprint,
            algorithm = enc.algorithm,
            timestamp = now,
            burnAfterSeconds = burnAfterSeconds
        )
        val id = chatDao.insertMessage(entity)
        chatDao.updateContactMeta(contact.id, now, 0)
        entity.copy(id = id)
    }

    suspend fun storeIncomingEncryptedMessage(
        contactId: String,
        cipherTextBase64: String,
        ivBase64: String,
        keyFingerprint: String,
        algorithm: String,
        timestamp: Long,
        burnAfterSeconds: Int,
        incrementUnread: Boolean
    ) = withContext(Dispatchers.IO) {
        chatDao.insertMessage(
            EncryptedMessageEntity(
                contactId = contactId,
                isOutgoing = false,
                cipherTextBase64 = cipherTextBase64,
                ivBase64 = ivBase64,
                keyFingerprint = keyFingerprint,
                algorithm = algorithm,
                timestamp = timestamp,
                burnAfterSeconds = burnAfterSeconds
            )
        )
        val existing = chatDao.getContactsSnapshot().firstOrNull { it.id == contactId }
        val nextUnread = if (incrementUnread) (existing?.unreadCount ?: 0) + 1 else 0
        chatDao.updateContactMeta(contactId, maxOf(timestamp, existing?.lastTimestamp ?: 0L), nextUnread)
    }

    suspend fun findOrCreateContactByPublicKey(
        name: String,
        publicKeyBase64: String,
        fingerprint: String,
        roleLabel: String
    ): ChatContactEntity = withContext(Dispatchers.IO) {
        val existing = chatDao.getContactsSnapshot().firstOrNull {
            it.peerPublicKeyBase64 == publicKeyBase64
        }
        if (existing != null) return@withContext existing
        val peerBytes = android.util.Base64.decode(publicKeyBase64, android.util.Base64.NO_WRAP)
        java.security.KeyFactory.getInstance("EC")
            .generatePublic(java.security.spec.X509EncodedKeySpec(peerBytes))
        val safety = crypto.computeSafetyNumber(crypto.deviceKeyPair.public.encoded, peerBytes)
        val contact = ChatContactEntity(
            id = "e2e_${UUID.randomUUID().toString().take(8)}",
            name = name.trim().ifBlank { "Cyber-Kontakt" },
            roleLabel = roleLabel,
            statusText = "E2EE-Schlüssel empfangen",
            peerPublicKeyBase64 = publicKeyBase64,
            peerPrivateKeyBase64 = "",
            safetyNumber = safety,
            shortFingerprint = fingerprint.ifBlank { crypto.shortFingerprint(peerBytes) },
            isVerified = false,
            unreadCount = 0,
            lastTimestamp = System.currentTimeMillis(),
            accentHex = 0xFF00F0A8
        )
        chatDao.insertContact(contact)
        contact
    }

    suspend fun sweepExpiredMessages(): Int = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val expired = chatDao.getAllMessagesSnapshot().filter {
            it.burnAfterSeconds > 0 && now >= it.timestamp + (it.burnAfterSeconds * 1000L)
        }
        expired.forEach { chatDao.deleteMessageById(it.id) }
        expired.size
    }

    suspend fun markContactRead(contactId: String, lastTimestamp: Long) = withContext(Dispatchers.IO) {
        chatDao.updateContactMeta(contactId, lastTimestamp, 0)
    }

    suspend fun verifyContact(contactId: String, verified: Boolean) = withContext(Dispatchers.IO) {
        chatDao.setContactVerified(contactId, verified)
    }

    suspend fun clearConversation(contactId: String) = withContext(Dispatchers.IO) {
        chatDao.clearConversation(contactId)
    }

    suspend fun deleteMessage(messageId: Long) = withContext(Dispatchers.IO) {
        chatDao.deleteMessageById(messageId)
    }

    suspend fun deleteContact(contactId: String) = withContext(Dispatchers.IO) {
        chatDao.clearConversation(contactId)
        chatDao.deleteContact(contactId)
    }

    fun decryptMessage(contact: ChatContactEntity, entity: EncryptedMessageEntity): DecryptedMessage {
        val plaintext = crypto.decryptFromPeer(
            cipherTextBase64 = entity.cipherTextBase64,
            ivBase64 = entity.ivBase64,
            peerPublicKeyBase64 = contact.peerPublicKeyBase64
        )
        return DecryptedMessage(entity, plaintext)
    }

    suspend fun addVaultNote(title: String, body: String, category: String) = withContext(Dispatchers.IO) {
        val enc = crypto.encryptVaultNote(body.trim())
        vaultDao.insertNote(
            VaultNoteEntity(
                title = title.trim(),
                cipherTextBase64 = enc.cipherTextBase64,
                ivBase64 = enc.ivBase64,
                keyFingerprint = enc.keyFingerprint,
                category = category,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteVaultNote(id: Long) = withContext(Dispatchers.IO) {
        vaultDao.deleteNote(id)
    }

    fun decryptVaultNote(entity: VaultNoteEntity): DecryptedVaultNote {
        return DecryptedVaultNote(entity, crypto.decryptVaultNote(entity.cipherTextBase64, entity.ivBase64))
    }

    suspend fun addCortexMessage(
        isUser: Boolean,
        content: String,
        modelUsed: String = "",
        includedContext: Boolean = false
    ) = withContext(Dispatchers.IO) {
        cortexDao.insertMessage(
            CortexMessageEntity(
                isUser = isUser,
                content = content,
                modelUsed = modelUsed,
                includedContext = includedContext,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearCortexHistory() = withContext(Dispatchers.IO) {
        cortexDao.clearAll()
    }

    suspend fun runCryptoSelfTest(): CryptoSelfTestResult = withContext(Dispatchers.IO) {
        crypto.runSelfTest()
    }

    suspend fun addStoreApp(app: StoreAppEntity) = withContext(Dispatchers.IO) {
        storeDao.insertOne(app)
    }

    suspend fun importPairedContact(
        name: String,
        phoneNumber: String,
        peerPublicKeyBase64: String,
        fingerprint: String
    ): ChatContactEntity = withContext(Dispatchers.IO) {
        require(peerPublicKeyBase64.isNotBlank()) { "Öffentlicher Schlüssel des Partners fehlt." }
        val peerBytes = android.util.Base64.decode(peerPublicKeyBase64.trim(), android.util.Base64.NO_WRAP)
        java.security.KeyFactory.getInstance("EC")
            .generatePublic(java.security.spec.X509EncodedKeySpec(peerBytes))
        val safety = crypto.computeSafetyNumber(crypto.deviceKeyPair.public.encoded, peerBytes)
        val computedFp = fingerprint.ifBlank { crypto.shortFingerprint(peerBytes) }

        val existing = chatDao.getContactsSnapshot().firstOrNull { it.peerPublicKeyBase64 == peerPublicKeyBase64.trim() }
        val contact = ChatContactEntity(
            id = existing?.id ?: "bt_${UUID.randomUUID().toString().take(8)}",
            name = name.trim().ifBlank { "Cyber-Kontakt" },
            roleLabel = if (phoneNumber.isNotBlank()) "Tel: $phoneNumber • Cyber Pairing" else "Cyber Pairing (BT/NFC)",
            statusText = "Per Cyber Pairing gekoppelt",
            peerPublicKeyBase64 = peerPublicKeyBase64.trim(),
            peerPrivateKeyBase64 = "",
            safetyNumber = safety,
            shortFingerprint = computedFp,
            isVerified = true,
            unreadCount = existing?.unreadCount ?: 0,
            lastTimestamp = System.currentTimeMillis(),
            accentHex = 0xFF00F0A8
        )
        chatDao.insertContact(contact)
        contact
    }

    data class MigrationSummary(
        val contactsCount: Int,
        val messagesCount: Int,
        val vaultNotesCount: Int,
        val appsCount: Int,
        val firewallRulesCount: Int,
        val togglesCount: Int
    )

    suspend fun exportMigrationJson(): Pair<String, MigrationSummary> = withContext(Dispatchers.IO) {
        val apps = storeDao.getAllSnapshot()
        val toggles = toggleDao.getAllSnapshot()
        val rules = firewallDao.getAllSnapshot()
        val contacts = chatDao.getContactsSnapshot()
        val messages = chatDao.getAllMessagesSnapshot()
        val notes = vaultDao.getAllSnapshot()
        val cortex = cortexDao.getAllSnapshot()

        val root = org.json.JSONObject().apply {
            put("schemaVersion", 1)
            put("exportedAt", System.currentTimeMillis())
            put("apps", org.json.JSONArray().apply {
                apps.forEach { a ->
                    put(org.json.JSONObject().apply {
                        put("id", a.id); put("name", a.name); put("packageName", a.packageName)
                        put("category", a.category); put("developer", a.developer); put("license", a.license)
                        put("version", a.version); put("sizeMb", a.sizeMb.toDouble()); put("auditGrade", a.auditGrade)
                        put("trackersCount", a.trackersCount); put("sourceHashPrefix", a.sourceHashPrefix)
                        put("permissionsCsv", a.permissionsCsv); put("summary", a.summary); put("description", a.description)
                        put("accentHex", a.accentHex); put("iconKey", a.iconKey)
                        put("isInstalled", a.isInstalled); put("isPinned", a.isPinned); put("installTimestamp", a.installTimestamp)
                    })
                }
            })
            put("toggles", org.json.JSONArray().apply {
                toggles.forEach { t ->
                    put(org.json.JSONObject().apply {
                        put("id", t.id); put("title", t.title); put("subtitle", t.subtitle)
                        put("isEnabled", t.isEnabled); put("impactWeight", t.impactWeight)
                        put("iconKey", t.iconKey); put("sortOrder", t.sortOrder)
                    })
                }
            })
            put("firewallRules", org.json.JSONArray().apply {
                rules.forEach { r ->
                    put(org.json.JSONObject().apply {
                        put("id", r.id); put("moduleName", r.moduleName); put("moduleCategory", r.moduleCategory)
                        put("allowNetwork", r.allowNetwork); put("blockTrackers", r.blockTrackers)
                        put("allowMicrophone", r.allowMicrophone); put("allowCamera", r.allowCamera)
                        put("torRouting", r.torRouting); put("blockedRequestsCount", r.blockedRequestsCount)
                        put("allowedRequestsCount", r.allowedRequestsCount)
                    })
                }
            })
            put("contacts", org.json.JSONArray().apply {
                contacts.forEach { c ->
                    put(org.json.JSONObject().apply {
                        put("id", c.id); put("name", c.name); put("roleLabel", c.roleLabel)
                        put("statusText", c.statusText); put("peerPublicKeyBase64", c.peerPublicKeyBase64)
                        put("peerPrivateKeyBase64", c.peerPrivateKeyBase64); put("safetyNumber", c.safetyNumber)
                        put("shortFingerprint", c.shortFingerprint); put("isVerified", c.isVerified)
                        put("unreadCount", c.unreadCount); put("lastTimestamp", c.lastTimestamp); put("accentHex", c.accentHex)
                    })
                }
            })
            put("messages", org.json.JSONArray().apply {
                messages.forEach { m ->
                    put(org.json.JSONObject().apply {
                        put("contactId", m.contactId); put("isOutgoing", m.isOutgoing)
                        put("cipherTextBase64", m.cipherTextBase64); put("ivBase64", m.ivBase64)
                        put("keyFingerprint", m.keyFingerprint); put("algorithm", m.algorithm)
                        put("timestamp", m.timestamp); put("burnAfterSeconds", m.burnAfterSeconds)
                    })
                }
            })
            put("vaultNotes", org.json.JSONArray().apply {
                notes.forEach { n ->
                    put(org.json.JSONObject().apply {
                        put("title", n.title); put("cipherTextBase64", n.cipherTextBase64)
                        put("ivBase64", n.ivBase64); put("keyFingerprint", n.keyFingerprint)
                        put("category", n.category); put("updatedAt", n.updatedAt)
                    })
                }
            })
            put("cortexHistory", org.json.JSONArray().apply {
                cortex.forEach { x ->
                    put(org.json.JSONObject().apply {
                        put("isUser", x.isUser); put("content", x.content)
                        put("modelUsed", x.modelUsed); put("includedContext", x.includedContext); put("timestamp", x.timestamp)
                    })
                }
            })
        }
        val summary = MigrationSummary(
            contactsCount = contacts.size,
            messagesCount = messages.size,
            vaultNotesCount = notes.size,
            appsCount = apps.size,
            firewallRulesCount = rules.size,
            togglesCount = toggles.size
        )
        root.toString() to summary
    }

    suspend fun importMigrationJson(rawJson: String): MigrationSummary = withContext(Dispatchers.IO) {
        val root = org.json.JSONObject(rawJson)
        val appsArr = root.optJSONArray("apps")
        val appsList = buildList {
            if (appsArr != null) {
                for (i in 0 until appsArr.length()) {
                    val o = appsArr.getJSONObject(i)
                    add(
                        StoreAppEntity(
                            id = o.getString("id"), name = o.getString("name"),
                            packageName = o.getString("packageName"), category = o.getString("category"),
                            developer = o.getString("developer"), license = o.getString("license"),
                            version = o.getString("version"), sizeMb = o.getDouble("sizeMb").toFloat(),
                            auditGrade = o.getString("auditGrade"), trackersCount = o.getInt("trackersCount"),
                            sourceHashPrefix = o.getString("sourceHashPrefix"), permissionsCsv = o.getString("permissionsCsv"),
                            summary = o.getString("summary"), description = o.getString("description"),
                            accentHex = o.getLong("accentHex"), iconKey = o.getString("iconKey"),
                            isInstalled = o.getBoolean("isInstalled"), isPinned = o.getBoolean("isPinned"),
                            installTimestamp = o.optLong("installTimestamp", 0L)
                        )
                    )
                }
            }
        }
        if (appsList.isNotEmpty()) storeDao.insertAll(appsList)

        val togArr = root.optJSONArray("toggles")
        val togList = buildList {
            if (togArr != null) {
                for (i in 0 until togArr.length()) {
                    val o = togArr.getJSONObject(i)
                    add(
                        OsToggleEntity(
                            id = o.getString("id"), title = o.getString("title"),
                            subtitle = o.getString("subtitle"), isEnabled = o.getBoolean("isEnabled"),
                            impactWeight = o.getInt("impactWeight"), iconKey = o.getString("iconKey"),
                            sortOrder = o.getInt("sortOrder")
                        )
                    )
                }
            }
        }
        if (togList.isNotEmpty()) toggleDao.insertAll(togList)

        val fwArr = root.optJSONArray("firewallRules")
        val fwList = buildList {
            if (fwArr != null) {
                for (i in 0 until fwArr.length()) {
                    val o = fwArr.getJSONObject(i)
                    add(
                        FirewallRuleEntity(
                            id = o.getString("id"), moduleName = o.getString("moduleName"),
                            moduleCategory = o.getString("moduleCategory"), allowNetwork = o.getBoolean("allowNetwork"),
                            blockTrackers = o.getBoolean("blockTrackers"), allowMicrophone = o.getBoolean("allowMicrophone"),
                            allowCamera = o.getBoolean("allowCamera"), torRouting = o.getBoolean("torRouting"),
                            blockedRequestsCount = o.getInt("blockedRequestsCount"), allowedRequestsCount = o.getInt("allowedRequestsCount")
                        )
                    )
                }
            }
        }
        if (fwList.isNotEmpty()) firewallDao.insertAll(fwList)

        val cArr = root.optJSONArray("contacts")
        val cList = buildList {
            if (cArr != null) {
                for (i in 0 until cArr.length()) {
                    val o = cArr.getJSONObject(i)
                    add(
                        ChatContactEntity(
                            id = o.getString("id"), name = o.getString("name"),
                            roleLabel = o.getString("roleLabel"), statusText = o.getString("statusText"),
                            peerPublicKeyBase64 = o.getString("peerPublicKeyBase64"),
                            peerPrivateKeyBase64 = o.getString("peerPrivateKeyBase64"),
                            safetyNumber = o.getString("safetyNumber"), shortFingerprint = o.getString("shortFingerprint"),
                            isVerified = o.getBoolean("isVerified"), unreadCount = o.optInt("unreadCount", 0),
                            lastTimestamp = o.getLong("lastTimestamp"), accentHex = o.getLong("accentHex")
                        )
                    )
                }
            }
        }
        if (cList.isNotEmpty()) chatDao.insertContacts(cList)

        val mArr = root.optJSONArray("messages")
        val mList = buildList {
            if (mArr != null) {
                for (i in 0 until mArr.length()) {
                    val o = mArr.getJSONObject(i)
                    add(
                        EncryptedMessageEntity(
                            contactId = o.getString("contactId"), isOutgoing = o.getBoolean("isOutgoing"),
                            cipherTextBase64 = o.getString("cipherTextBase64"), ivBase64 = o.getString("ivBase64"),
                            keyFingerprint = o.getString("keyFingerprint"), algorithm = o.getString("algorithm"),
                            timestamp = o.getLong("timestamp"), burnAfterSeconds = o.optInt("burnAfterSeconds", 0)
                        )
                    )
                }
            }
        }
        if (mList.isNotEmpty()) chatDao.insertMessages(mList)

        val nArr = root.optJSONArray("vaultNotes")
        val nList = buildList {
            if (nArr != null) {
                for (i in 0 until nArr.length()) {
                    val o = nArr.getJSONObject(i)
                    add(
                        VaultNoteEntity(
                            title = o.getString("title"), cipherTextBase64 = o.getString("cipherTextBase64"),
                            ivBase64 = o.getString("ivBase64"), keyFingerprint = o.getString("keyFingerprint"),
                            category = o.getString("category"), updatedAt = o.getLong("updatedAt")
                        )
                    )
                }
            }
        }
        if (nList.isNotEmpty()) vaultDao.insertAll(nList)

        val xArr = root.optJSONArray("cortexHistory")
        val xList = buildList {
            if (xArr != null) {
                for (i in 0 until xArr.length()) {
                    val o = xArr.getJSONObject(i)
                    add(
                        CortexMessageEntity(
                            isUser = o.getBoolean("isUser"), content = o.getString("content"),
                            modelUsed = o.optString("modelUsed", ""), includedContext = o.optBoolean("includedContext", false),
                            timestamp = o.getLong("timestamp")
                        )
                    )
                }
            }
        }
        if (xList.isNotEmpty()) cortexDao.insertAll(xList)

        MigrationSummary(
            contactsCount = cList.size,
            messagesCount = mList.size,
            vaultNotesCount = nList.size,
            appsCount = appsList.size,
            firewallRulesCount = fwList.size,
            togglesCount = togList.size
        )
    }
}
