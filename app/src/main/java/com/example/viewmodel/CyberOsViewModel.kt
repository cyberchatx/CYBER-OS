package com.example.viewmodel

import android.app.Application
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbDevice
import android.nfc.Tag
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiSecurityUpdateReport
import com.example.data.ai.CortexAiService
import com.example.data.crypto.CryptoSelfTestResult
import com.example.data.crypto.CyberCryptoEngine
import com.example.data.crypto.CyberTransferCrypto
import com.example.data.db.CallLogEntity
import com.example.data.db.ChatContactEntity
import com.example.data.db.CortexMessageEntity
import com.example.data.db.CyberOsDatabase
import com.example.data.db.FirewallRuleEntity
import com.example.data.db.OsToggleEntity
import com.example.data.db.StoreAppEntity
import com.example.data.firebase.FirebaseUpdatesRepository
import com.example.data.firebase.SecurityScanModel
import com.example.data.firebase.UpdateReleaseModel
import com.example.data.hardware.CallLaunchResult
import com.example.data.hardware.CyberPairingHelper
import com.example.data.hardware.CyberPairingPayload
import com.example.data.hardware.HardwarePairingStatus
import com.example.data.hardware.SimSlotInfo
import com.example.data.hardware.SimTelephonyHelper
import com.example.data.hardware.TelephonyStatus
import com.example.data.hardware.UsbDeviceSummary
import com.example.data.hardware.UsbReceiveResult
import com.example.data.hardware.UsbSerialHelper
import com.example.data.hardware.UsbTransferResult
import com.example.data.repository.CyberOsRepository
import com.example.data.repository.DecryptedMessage
import com.example.data.repository.DecryptedVaultNote
import com.example.data.repository.SandboxVerification
import com.example.data.system.DeviceTelemetry
import com.example.data.system.SystemAuditReport
import com.example.data.system.SystemTelemetryProvider
import com.google.firebase.Firebase
import com.google.firebase.ai.type.content
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val TAG = "CyberOsViewModel"
private const val OS_PREFS = "cyber_os_state_prefs"
private const val KEY_OS_VERSION = "os_version"
private const val KEY_CYCLE_INDEX = "update_cycle_index"
private const val KEY_LAST_UPDATE_MS = "last_update_ms"
private const val KEY_OWN_NAME = "pairing_own_name"
private const val KEY_OWN_PHONE = "pairing_own_phone"
private const val PEER_UID_PREFS = "cyber_os_peer_uids"
private const val PEER_PHONE_PREFS = "cyber_os_peer_phones"
private const val UPDATE_INTERVAL_DAYS = 30L

enum class CyberTab(val route: String, val label: String) {
    HOME("home", "OS"),
    CORTEX("cortex", "CORTEX"),
    MESSENGER("messenger", "Chat"),
    STORE("store", "Store"),
    PRIVACY("privacy", "Schild")
}

enum class OverlayScreen {
    NONE,
    UPDATES,
    USB_SERIAL,
    PAIRING,
    MIGRATION,
    PHONE,
    BROWSER,
    PASSTRESOR,
    NOTES
}

sealed interface CortexUiState {
    data object Idle : CortexUiState
    data object Loading : CortexUiState
    data class Streaming(val partialText: String) : CortexUiState
    data class Error(val message: String) : CortexUiState
}

sealed interface FirebaseSyncState {
    data object SignedOut : FirebaseSyncState
    data object Syncing : FirebaseSyncState
    data class Ready(
        val releases: List<UpdateReleaseModel>,
        val scans: List<SecurityScanModel>
    ) : FirebaseSyncState
    data class Error(val message: String) : FirebaseSyncState
}

data class InstallProgressState(
    val appId: String,
    val progress: Float,
    val stageLabel: String
)

data class UpdateCycleInfo(
    val currentVersion: String,
    val cycleIndex: Int,
    val daysUntilNextUpdate: Int,
    val lastUpdateTimestamp: Long
)

class CyberOsViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = appContext.getSharedPreferences(OS_PREFS, Context.MODE_PRIVATE)
    private val peerUidPrefs = appContext.getSharedPreferences(PEER_UID_PREFS, Context.MODE_PRIVATE)
    private val peerPhonePrefs = appContext.getSharedPreferences(PEER_PHONE_PREFS, Context.MODE_PRIVATE)
    private val crypto = CyberCryptoEngine(application)
    private val telemetryProvider = SystemTelemetryProvider(application)
    private val usbHelper = UsbSerialHelper(application)
    private val pairingHelper = CyberPairingHelper(application)
    private val simHelper = SimTelephonyHelper(application)
    private val repository = CyberOsRepository(
        db = CyberOsDatabase.getInstance(application),
        crypto = crypto,
        telemetry = telemetryProvider
    )
    private val cortexAi = CortexAiService()
    private val firebaseRepo by lazy { FirebaseUpdatesRepository(appContext) }

    private var firebaseReleasesJob: Job? = null
    private var firebaseScansJob: Job? = null
    private var firebaseInboxJob: Job? = null
    private var latestReleases: List<UpdateReleaseModel> = emptyList()
    private var latestScans: List<SecurityScanModel> = emptyList()
    private var usbReceiver: BroadcastReceiver? = null
    private var nfcWritePendingToken: String? = null

    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        val uid = auth.currentUser?.uid
        _signedInUid.value = uid
        refreshPairingToken()
        if (!uid.isNullOrBlank()) {
            onFirebaseUserSignedIn(uid)
        } else {
            onFirebaseUserSignedOut()
        }
    }

    private val _signedInUid = MutableStateFlow(runCatching { Firebase.auth.currentUser?.uid }.getOrNull())
    val signedInUid: StateFlow<String?> = _signedInUid.asStateFlow()

    private val _selectedTab = MutableStateFlow(CyberTab.HOME)
    val selectedTab: StateFlow<CyberTab> = _selectedTab.asStateFlow()

    private val _overlayScreen = MutableStateFlow(OverlayScreen.NONE)
    val overlayScreen: StateFlow<OverlayScreen> = _overlayScreen.asStateFlow()

    private val _activeContactId = MutableStateFlow<String?>(null)
    val activeContactId: StateFlow<String?> = _activeContactId.asStateFlow()

    private val _telemetry = MutableStateFlow(telemetryProvider.snapshot())
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    private val _auditReport = MutableStateFlow<SystemAuditReport?>(null)
    val auditReport: StateFlow<SystemAuditReport?> = _auditReport.asStateFlow()

    private val _cortexState = MutableStateFlow<CortexUiState>(CortexUiState.Idle)
    val cortexState: StateFlow<CortexUiState> = _cortexState.asStateFlow()

    private val _cortexCodingMode = MutableStateFlow(false)
    val cortexCodingMode: StateFlow<Boolean> = _cortexCodingMode.asStateFlow()

    private val _selectedCodingLanguage = MutableStateFlow("Kotlin")
    val selectedCodingLanguage: StateFlow<String> = _selectedCodingLanguage.asStateFlow()

    private val _includePrivacyContextInAi = MutableStateFlow(false)
    val includePrivacyContextInAi: StateFlow<Boolean> = _includePrivacyContextInAi.asStateFlow()

    private val _showCiphertextMode = MutableStateFlow(false)
    val showCiphertextMode: StateFlow<Boolean> = _showCiphertextMode.asStateFlow()

    private val _storeSearchQuery = MutableStateFlow("")
    val storeSearchQuery: StateFlow<String> = _storeSearchQuery.asStateFlow()

    private val _storeCategory = MutableStateFlow("Alle")
    val storeCategory: StateFlow<String> = _storeCategory.asStateFlow()

    private val _installProgress = MutableStateFlow<InstallProgressState?>(null)
    val installProgress: StateFlow<InstallProgressState?> = _installProgress.asStateFlow()

    private val _launchedApp = MutableStateFlow<StoreAppEntity?>(null)
    val launchedApp: StateFlow<StoreAppEntity?> = _launchedApp.asStateFlow()

    private val _launchedSandbox = MutableStateFlow<SandboxVerification?>(null)
    val launchedSandbox: StateFlow<SandboxVerification?> = _launchedSandbox.asStateFlow()

    private val _selfTestResult = MutableStateFlow<CryptoSelfTestResult?>(null)
    val selfTestResult: StateFlow<CryptoSelfTestResult?> = _selfTestResult.asStateFlow()

    private val _isRunningAudit = MutableStateFlow(false)
    val isRunningAudit: StateFlow<Boolean> = _isRunningAudit.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    // --- 30-Day Updates & AI Vulnerability Guard ---
    private val _updateCycle = MutableStateFlow(loadUpdateCycle())
    val updateCycle: StateFlow<UpdateCycleInfo> = _updateCycle.asStateFlow()

    private val _aiSecurityReport = MutableStateFlow<AiSecurityUpdateReport?>(null)
    val aiSecurityReport: StateFlow<AiSecurityUpdateReport?> = _aiSecurityReport.asStateFlow()

    private val _isScanningSecurity = MutableStateFlow(false)
    val isScanningSecurity: StateFlow<Boolean> = _isScanningSecurity.asStateFlow()

    private val _securityScanError = MutableStateFlow<String?>(null)
    val securityScanError: StateFlow<String?> = _securityScanError.asStateFlow()

    private val _firebaseSyncState = MutableStateFlow<FirebaseSyncState>(FirebaseSyncState.SignedOut)
    val firebaseSyncState: StateFlow<FirebaseSyncState> = _firebaseSyncState.asStateFlow()

    // --- USB Serial ---
    private val _usbDevices = MutableStateFlow<List<UsbDeviceSummary>>(emptyList())
    val usbDevices: StateFlow<List<UsbDeviceSummary>> = _usbDevices.asStateFlow()
    val isUsbHostSupported: Boolean get() = usbHelper.isUsbHostSupported

    // --- Cyber Pairing ---
    private val _pairingStatus = MutableStateFlow(pairingHelper.inspectStatus())
    val pairingStatus: StateFlow<HardwarePairingStatus> = _pairingStatus.asStateFlow()

    private val _ownPairingName = MutableStateFlow(prefs.getString(KEY_OWN_NAME, "Cyber-Gerät") ?: "Cyber-Gerät")
    val ownPairingName: StateFlow<String> = _ownPairingName.asStateFlow()

    private val _ownPairingPhone = MutableStateFlow(prefs.getString(KEY_OWN_PHONE, "") ?: "")
    val ownPairingPhone: StateFlow<String> = _ownPairingPhone.asStateFlow()

    private val _pairingToken = MutableStateFlow("")
    val pairingToken: StateFlow<String> = _pairingToken.asStateFlow()

    private val _isBtPairingListening = MutableStateFlow(false)
    val isBtPairingListening: StateFlow<Boolean> = _isBtPairingListening.asStateFlow()

    private val _isNfcWriteArmed = MutableStateFlow(false)
    val isNfcWriteArmed: StateFlow<Boolean> = _isNfcWriteArmed.asStateFlow()

    private val _isBtMigrationListening = MutableStateFlow(false)
    val isBtMigrationListening: StateFlow<Boolean> = _isBtMigrationListening.asStateFlow()

    // --- CyberFon SIM Telephony ---
    private val _telephonyStatus = MutableStateFlow(simHelper.inspectStatus())
    val telephonyStatus: StateFlow<TelephonyStatus> = _telephonyStatus.asStateFlow()

    private val _pendingDialNumber = MutableStateFlow("")
    val pendingDialNumber: StateFlow<String> = _pendingDialNumber.asStateFlow()

    private val _contactPhones = MutableStateFlow<Map<String, String>>(loadAllPeerPhones())
    val contactPhones: StateFlow<Map<String, String>> = _contactPhones.asStateFlow()

    val deviceFingerprint: String get() = crypto.deviceShortFingerprint

    val osToggles: StateFlow<List<OsToggleEntity>> = repository.osToggles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val storeApps: StateFlow<List<StoreAppEntity>> = repository.storeApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pinnedApps: StateFlow<List<StoreAppEntity>> = repository.pinnedApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredStoreApps: StateFlow<List<StoreAppEntity>> = combine(
        repository.storeApps,
        _storeSearchQuery,
        _storeCategory
    ) { apps, query, cat ->
        val q = query.trim().lowercase()
        apps.filter { app ->
            val matchesCat = cat == "Alle" || app.category == cat
            val matchesQuery = q.isEmpty() ||
                app.name.lowercase().contains(q) ||
                app.summary.lowercase().contains(q) ||
                app.license.lowercase().contains(q) ||
                app.developer.lowercase().contains(q)
            matchesCat && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val contacts: StateFlow<List<ChatContactEntity>> = repository.contacts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeContact: StateFlow<ChatContactEntity?> = combine(
        contacts,
        _activeContactId
    ) { list, id ->
        if (id == null) null else list.firstOrNull { it.id == id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeMessages: StateFlow<List<DecryptedMessage>> = activeContact
        .flatMapLatest { contact ->
            if (contact == null) flowOf(emptyList())
            else repository.observeMessagesForContact(contact.id).map { list ->
                list.map { repository.decryptMessage(contact, it) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val firewallRules: StateFlow<List<FirewallRuleEntity>> = repository.firewallRules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cortexHistory: StateFlow<List<CortexMessageEntity>> = repository.cortexMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultNotes: StateFlow<List<DecryptedVaultNote>> = repository.vaultNotes
        .map { list -> list.map { repository.decryptVaultNote(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val callLogs: StateFlow<List<CallLogEntity>> = repository.callLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val privacyScore: StateFlow<Int> = combine(osToggles, firewallRules) { toggles, rules ->
        val toggleTotal = toggles.sumOf { it.impactWeight }.coerceAtLeast(1)
        val toggleActive = toggles.filter { it.isEnabled }.sumOf { it.impactWeight }
        val toggleScore = (toggleActive.toFloat() / toggleTotal.toFloat()) * 70f
        val ruleScore = if (rules.isEmpty()) 30f else {
            val trackerRatio = rules.count { it.blockTrackers }.toFloat() / rules.size.toFloat()
            val torRatio = rules.count { it.torRouting }.toFloat() / rules.size.toFloat()
            (trackerRatio * 20f) + (torRatio * 10f)
        }
        (toggleScore + ruleScore).toInt().coerceIn(0, 100)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val totalBlockedTrackers: StateFlow<Int> = firewallRules
        .map { list -> list.count { it.blockTrackers } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val totalUnreadMessages: StateFlow<Int> = contacts
        .map { list -> list.sumOf { it.unreadCount } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val lastMessagePreviews: StateFlow<Map<String, String>> = combine(
        contacts,
        repository.allEncryptedMessages
    ) { contactList, allMsgs ->
        val byId = contactList.associateBy { it.id }
        val result = mutableMapOf<String, String>()
        for (msg in allMsgs) {
            if (!result.containsKey(msg.contactId)) {
                val c = byId[msg.contactId]
                if (c != null) result[msg.contactId] = repository.decryptMessage(c, msg).plaintext
            }
        }
        result
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    init {
        runCatching { Firebase.auth.addAuthStateListener(authStateListener) }
        usbReceiver = usbHelper.registerEventsReceiver { _, msg ->
            refreshUsbDevices()
            if (!msg.isNullOrBlank()) _snackbarMessage.value = msg
        }

        viewModelScope.launch {
            repository.ensureSeeded()
            _telemetry.value = telemetryProvider.snapshot()
            refreshPairingToken()
            refreshUsbDevices()
        }
        // Live real telemetry polling + real burn-after-reading expiration sweep
        viewModelScope.launch {
            while (true) {
                delay(5_000L)
                _telemetry.value = telemetryProvider.snapshot()
                repository.sweepExpiredMessages()
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { Firebase.auth.removeAuthStateListener(authStateListener) }
        stopFirebaseObservers()
        usbHelper.unregisterReceiver(usbReceiver)
        usbReceiver = null
        pairingHelper.cancelPairingServer()
        pairingHelper.cancelMigrationServer()
    }

    // --- Navigation ---
    fun selectTab(tab: CyberTab) {
        _selectedTab.value = tab
        _overlayScreen.value = OverlayScreen.NONE
        if (tab != CyberTab.MESSENGER) _activeContactId.value = null
    }

    fun openOverlay(screen: OverlayScreen) {
        _overlayScreen.value = screen
        when (screen) {
            OverlayScreen.USB_SERIAL -> refreshUsbDevices()
            OverlayScreen.PAIRING -> refreshPairingStatus()
            OverlayScreen.PHONE -> refreshTelephonyStatus()
            else -> Unit
        }
    }

    fun closeOverlay() {
        _overlayScreen.value = OverlayScreen.NONE
        _isNfcWriteArmed.value = false
        nfcWritePendingToken = null
        _pendingDialNumber.value = ""
    }

    fun consumeSnackbar() { _snackbarMessage.value = null }
    fun notify(message: String) { _snackbarMessage.value = message }
    fun refreshTelemetry() { _telemetry.value = telemetryProvider.snapshot() }

    fun getPeerCloudUid(contactId: String): String =
        peerUidPrefs.getString(contactId, "").orEmpty()

    private fun savePeerCloudUid(contactId: String, uid: String) {
        if (uid.isNotBlank()) {
            peerUidPrefs.edit().putString(contactId, uid.trim()).apply()
        }
    }

    private fun loadAllPeerPhones(): Map<String, String> =
        peerPhonePrefs.all.entries
            .mapNotNull { (k, v) -> (v as? String)?.takeIf { it.isNotBlank() }?.let { k to it } }
            .toMap()

    fun getContactPhone(contactId: String): String =
        _contactPhones.value[contactId].orEmpty()

    fun saveContactPhone(contactId: String, rawPhone: String) {
        val cleaned = rawPhone.trim()
        if (cleaned.isEmpty()) {
            peerPhonePrefs.edit().remove(contactId).apply()
            _contactPhones.value = _contactPhones.value - contactId
        } else {
            peerPhonePrefs.edit().putString(contactId, cleaned).apply()
            _contactPhones.value = _contactPhones.value + (contactId to cleaned)
        }
    }

    // --- CyberFon SIM Telephony Actions ---
    fun refreshTelephonyStatus() {
        _telephonyStatus.value = simHelper.inspectStatus()
    }

    fun openPhoneWithNumber(rawNumber: String) {
        _pendingDialNumber.value = rawNumber.trim()
        refreshTelephonyStatus()
        _overlayScreen.value = OverlayScreen.PHONE
    }

    fun placeSimCall(rawNumber: String, displayName: String, simSlot: SimSlotInfo?) {
        val target = rawNumber.trim()
        if (target.isEmpty()) {
            _snackbarMessage.value = "Bitte gib eine Telefonnummer ein."
            return
        }
        val result = simHelper.placeDirectCall(target, simSlot)
        when (result) {
            is CallLaunchResult.Placed -> {
                viewModelScope.launch {
                    repository.addCallLog(
                        phoneNumber = result.number,
                        displayName = displayName,
                        simLabel = result.simLabel,
                        mode = result.mode
                    )
                }
                _snackbarMessage.value = when (result.mode) {
                    "NOTRUF" -> "Notruf sicher über System-Dialer geöffnet."
                    "DIALER" -> "Nummer im System-Dialer geöffnet."
                    else -> "SIM-Anruf an ${result.number} gestartet."
                }
            }
            is CallLaunchResult.Failed -> {
                _snackbarMessage.value = result.reason
            }
        }
    }

    fun openSystemDialer(rawNumber: String, displayName: String) {
        val target = rawNumber.trim()
        if (target.isEmpty()) {
            _snackbarMessage.value = "Bitte gib eine Telefonnummer ein."
            return
        }
        val result = simHelper.openSystemDialer(target)
        when (result) {
            is CallLaunchResult.Placed -> {
                viewModelScope.launch {
                    repository.addCallLog(
                        phoneNumber = result.number,
                        displayName = displayName,
                        simLabel = result.simLabel,
                        mode = result.mode
                    )
                }
            }
            is CallLaunchResult.Failed -> _snackbarMessage.value = result.reason
        }
    }

    fun deleteCallLog(id: Long) {
        viewModelScope.launch { repository.deleteCallLog(id) }
    }

    fun clearCallLogs() {
        viewModelScope.launch {
            repository.clearCallLogs()
            _snackbarMessage.value = "Lokaler Anrufverlauf gelöscht."
        }
    }

    // --- Firebase Auth-Scoped Sync (Updates + Real E2EE Cloud Inbox) ---
    fun onFirebaseUserSignedIn(uid: String) {
        if (uid.isBlank()) return
        stopFirebaseObservers()
        _firebaseSyncState.value = FirebaseSyncState.Syncing

        firebaseReleasesJob = viewModelScope.launch {
            firebaseRepo.observeReleases()
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    _firebaseSyncState.value = FirebaseSyncState.Error(
                        fsErr?.message ?: error.message ?: "Firebase-Update-Sync fehlgeschlagen."
                    )
                }
                .collect { releases ->
                    latestReleases = releases
                    _firebaseSyncState.value = FirebaseSyncState.Ready(latestReleases, latestScans)
                }
        }

        firebaseScansJob = viewModelScope.launch {
            firebaseRepo.observeSecurityScans()
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    _firebaseSyncState.value = FirebaseSyncState.Error(
                        fsErr?.message ?: error.message ?: "Sicherheitsscan-Sync fehlgeschlagen."
                    )
                }
                .collect { scans ->
                    latestScans = scans
                    _firebaseSyncState.value = FirebaseSyncState.Ready(latestReleases, latestScans)
                }
        }

        // Real-time E2EE Inbox listener: pulls incoming ciphertext envelopes, decrypts locally via ECDH-P256, deletes from relay
        firebaseInboxJob = viewModelScope.launch {
            firebaseRepo.observeInboxMessages()
                .catch { error ->
                    Log.w(TAG, "Inbox listener stopped: ${error.message}")
                }
                .collect { envelopes ->
                    for (env in envelopes) {
                        if (env.id.isBlank() || env.senderPublicKeyBase64.isBlank()) continue
                        runCatching {
                            val contact = repository.findOrCreateContactByPublicKey(
                                name = env.senderName,
                                publicKeyBase64 = env.senderPublicKeyBase64,
                                fingerprint = env.senderFingerprint,
                                roleLabel = "E2EE Cloud-Kanal"
                            )
                            savePeerCloudUid(contact.id, env.senderUid)
                            val isActive = _activeContactId.value == contact.id && _selectedTab.value == CyberTab.MESSENGER
                            repository.storeIncomingEncryptedMessage(
                                contactId = contact.id,
                                cipherTextBase64 = env.cipherTextBase64,
                                ivBase64 = env.ivBase64,
                                keyFingerprint = env.senderFingerprint,
                                algorithm = env.algorithm,
                                timestamp = env.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                                burnAfterSeconds = env.burnAfterSeconds.toInt(),
                                incrementUnread = !isActive
                            )
                            // Remove relayed ciphertext from cloud inbox once stored locally
                            firebaseRepo.deleteInboxMessage(env.id)
                            if (!isActive) {
                                _snackbarMessage.value = "Neue E2EE-Nachricht von ${contact.name}"
                            }
                        }.onFailure { err ->
                            Log.e(TAG, "Failed to process incoming inbox message ${env.id}", err)
                        }
                    }
                }
        }
    }

    fun onFirebaseUserSignedOut() {
        stopFirebaseObservers()
        latestReleases = emptyList()
        latestScans = emptyList()
        _firebaseSyncState.value = FirebaseSyncState.SignedOut
    }

    private fun stopFirebaseObservers() {
        firebaseReleasesJob?.cancel()
        firebaseScansJob?.cancel()
        firebaseInboxJob?.cancel()
        firebaseReleasesJob = null
        firebaseScansJob = null
        firebaseInboxJob = null
    }

    // --- 30-Day Update Cycle & Proactive AI Vulnerability Scanner ---
    private fun loadUpdateCycle(): UpdateCycleInfo {
        val version = prefs.getString(KEY_OS_VERSION, "4.2.0") ?: "4.2.0"
        val cycleIdx = prefs.getInt(KEY_CYCLE_INDEX, 1)
        val lastMs = prefs.getLong(KEY_LAST_UPDATE_MS, System.currentTimeMillis())
        val elapsedDays = TimeUnit.MILLISECONDS.toDays((System.currentTimeMillis() - lastMs).coerceAtLeast(0L))
        val remaining = (UPDATE_INTERVAL_DAYS - elapsedDays).coerceIn(0L, UPDATE_INTERVAL_DAYS).toInt()
        return UpdateCycleInfo(version, cycleIdx, remaining, lastMs)
    }

    fun runAiVulnerabilityScan(saveToFirebaseIfSignedIn: Boolean) {
        if (_isScanningSecurity.value) return
        _isScanningSecurity.value = true
        _securityScanError.value = null
        viewModelScope.launch {
            try {
                val t = telemetryProvider.snapshot()
                val togglesOff = osToggles.value.filter { !it.isEnabled }.joinToString(", ") { it.title }.ifBlank { "keine" }
                val unverifiedCount = contacts.value.count { !it.isVerified }
                val openTrackerApps = firewallRules.value.count { !it.blockTrackers }
                val installedCount = storeApps.value.count { it.isInstalled }
                val cycle = _updateCycle.value
                val nextVersion = bumpMinorVersion(cycle.currentVersion)

                val prompt = """
                Analysiere den folgenden echten, anonymisierten Sicherheitszustand von Cyber OS (keine privaten Daten):
                - Aktuelle Cyber-OS-Version: ${cycle.currentVersion} (Ziel-Update: $nextVersion, 30-Tage-Zyklus #${cycle.cycleIndex + 1})
                - Host-API: ${t.hostApiLevel}, Sicherheitspatch: ${t.securityPatch} (${t.securityPatchAgeDays} Tage alt), Architektur: ${t.cpuAbi}
                - Private DNS (DoT): ${if (t.isPrivateDnsActive) "Aktiv (${t.privateDnsServer})" else "Inaktiv"}
                - System-VPN: ${if (t.isVpnActive) "Aktiv" else "Inaktiv"}
                - RAM: ${t.ramPercent}%, Speicher: ${t.storagePercent}%, Netz: ${t.networkTransport}, Eigen-Traffic: ${t.uidRxKb}KB↓ / ${t.uidTxKb}KB↑
                - Deaktivierte Schutzschalter: $togglesOff
                - Unverifizierte E2EE-Kontakte: $unverifiedCount
                - Module mit offenem Tracker-Filter: $openTrackerApps
                - Installierte Open-Source-Apps: $installedCount
                Erstelle eine präventive Schwachstellenanalyse bevor Angreifer sie ausnutzen, konkrete Sicherheitspatches, ein 30-Tage-Update-Paket und schlage genau eine neue Open-Source-App vor.
                """.trimIndent()

                val report = cortexAi.analyzeVulnerabilitiesAndUpdate(prompt)
                _aiSecurityReport.value = report

                if (saveToFirebaseIfSignedIn && _firebaseSyncState.value !is FirebaseSyncState.SignedOut) {
                    firebaseRepo.saveSecurityScan(
                        riskLevel = report.riskLevel,
                        score = privacyScore.value,
                        headline = report.headline,
                        reportText = "${report.reportSummary}\n\nPatches:\n• " + report.patches.joinToString("\n• "),
                        findingsCount = report.patches.size
                    )
                    firebaseRepo.saveRelease(
                        version = nextVersion,
                        title = report.releaseTitle,
                        summary = report.releaseSummary,
                        cycleIndex = cycle.cycleIndex + 1,
                        newAppsCount = 1,
                        patchesCount = report.patches.size,
                        applied = false
                    )
                }
                _snackbarMessage.value = "KI-Schwachstellenanalyse fertig (${report.riskLevel})."
            } catch (e: TimeoutCancellationException) {
                _securityScanError.value = "Zeitüberschreitung beim Sicherheits-Scan. Bitte erneut versuchen."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI security scan failed", e)
                _securityScanError.value = e.localizedMessage ?: "KI-Analyse fehlgeschlagen."
            } finally {
                _isScanningSecurity.value = false
            }
        }
    }

    fun applyPendingAiUpdate(releaseToMarkApplied: UpdateReleaseModel? = null) {
        val nextVersion = releaseToMarkApplied?.version ?: bumpMinorVersion(_updateCycle.value.currentVersion)
        val nextCycle = _updateCycle.value.cycleIndex + 1
        val now = System.currentTimeMillis()

        viewModelScope.launch {
            repository.setOsToggle("tracker_shield", true)
            repository.setOsToggle("zero_trace", true)
            firewallRules.value.filter { !it.blockTrackers }.forEach {
                repository.updateFirewallRule(it.copy(blockTrackers = true))
            }

            if (releaseToMarkApplied != null && releaseToMarkApplied.id.isNotBlank() && _firebaseSyncState.value !is FirebaseSyncState.SignedOut) {
                firebaseRepo.markReleaseApplied(releaseToMarkApplied.id)
            }

            prefs.edit()
                .putString(KEY_OS_VERSION, nextVersion)
                .putInt(KEY_CYCLE_INDEX, nextCycle)
                .putLong(KEY_LAST_UPDATE_MS, now)
                .apply()

            _updateCycle.value = loadUpdateCycle()
            _snackbarMessage.value = "Cyber OS $nextVersion angewendet • Schutzregeln & Firewall gehärtet."
        }
    }

    private fun bumpMinorVersion(current: String): String {
        val parts = current.split(".")
        val major = parts.getOrNull(0)?.toIntOrNull() ?: 4
        val minor = parts.getOrNull(1)?.toIntOrNull() ?: 2
        return "$major.${minor + 1}.0"
    }

    // --- OS Quick Toggles ---
    fun toggleOsControl(toggle: OsToggleEntity) {
        viewModelScope.launch { repository.setOsToggle(toggle.id, !toggle.isEnabled) }
    }

    fun launchRealApp(app: StoreAppEntity) {
        when (app.id) {
            "cyber_fon" -> openOverlay(OverlayScreen.PHONE)
            "cyber_crypt" -> selectTab(CyberTab.MESSENGER)
            "cortex_ai" -> selectTab(CyberTab.CORTEX)
            "vektor_browser" -> openOverlay(OverlayScreen.BROWSER)
            "passtresor" -> openOverlay(OverlayScreen.PASSTRESOR)
            "chronik_notizen" -> openOverlay(OverlayScreen.NOTES)
            "datei_tresor" -> openOverlay(OverlayScreen.USB_SERIAL)
            "cyber_pairing" -> openOverlay(OverlayScreen.PAIRING)
            "cyber_migration" -> openOverlay(OverlayScreen.MIGRATION)
            "system_schild" -> selectTab(CyberTab.PRIVACY)
            else -> launchAppSandbox(app)
        }
    }

    fun launchAppSandbox(app: StoreAppEntity) {
        _launchedApp.value = app
        viewModelScope.launch {
            _launchedSandbox.value = repository.verifyAppSandbox(appContext, app.id)
        }
    }

    fun reverifyLaunchedSandbox() {
        val app = _launchedApp.value ?: return
        viewModelScope.launch {
            val res = repository.provisionAppSandbox(appContext, app)
            _launchedSandbox.value = res
            _snackbarMessage.value = "Sandbox-Manifest neu verifiziert (SHA-256 ${res.sha256Hex.take(10).uppercase()}…)."
        }
    }

    fun closeAppSandbox() {
        _launchedApp.value = null
        _launchedSandbox.value = null
    }

    // --- Store (Real local sandbox provisioning & SHA-256 verification) ---
    fun updateStoreSearch(query: String) { _storeSearchQuery.value = query }
    fun selectStoreCategory(category: String) { _storeCategory.value = category }

    fun installStoreApp(app: StoreAppEntity) {
        if (_installProgress.value != null) return
        viewModelScope.launch {
            _installProgress.value = InstallProgressState(app.id, 0.5f, "Sandbox-Manifest & SHA-256 erstellen…")
            val result = repository.provisionAppSandbox(appContext, app)
            _installProgress.value = null
            _snackbarMessage.value = "${app.name} verifiziert installiert (SHA-256 ${result.sha256Hex.take(10).uppercase()}…)."
        }
    }

    fun uninstallStoreApp(app: StoreAppEntity) {
        viewModelScope.launch {
            repository.uninstallAppAndDeleteSandbox(appContext, app.id)
            _snackbarMessage.value = "${app.name} inklusive lokalem Sandbox-Ordner gelöscht."
        }
    }

    fun togglePinApp(app: StoreAppEntity) {
        viewModelScope.launch {
            repository.setAppPinned(app.id, !app.isPinned)
            _snackbarMessage.value = if (!app.isPinned) "${app.name} im OS-Dock angeheftet." else "${app.name} vom OS-Dock gelöst."
        }
    }

    // --- Messenger (Real E2EE: Cloud Inbox Relay + Offline cybermsg:// Envelopes) ---
    fun openContact(contact: ChatContactEntity) {
        _activeContactId.value = contact.id
        _selectedTab.value = CyberTab.MESSENGER
        _overlayScreen.value = OverlayScreen.NONE
        if (contact.unreadCount > 0) {
            viewModelScope.launch { repository.markContactRead(contact.id, contact.lastTimestamp) }
        }
    }

    fun closeContact() { _activeContactId.value = null }
    fun toggleCiphertextMode() { _showCiphertextMode.value = !_showCiphertextMode.value }

    fun createEncryptedContact(name: String, role: String, peerPublicKeyBase64: String? = null) {
        if (name.isBlank()) return
        viewModelScope.launch {
            runCatching {
                repository.createContact(name, role, peerPublicKeyBase64)
            }.onSuccess { contact ->
                _snackbarMessage.value = "ECDH-Kanal für ${contact.name} erstellt."
                _activeContactId.value = contact.id
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Ungültiger öffentlicher EC-P256-Schlüssel."
            }
        }
    }

    fun sendEncryptedMessage(text: String, burnAfterSeconds: Int) {
        val contact = activeContact.value ?: return
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val saved = repository.sendEncryptedMessage(contact, clean, burnAfterSeconds)
            val peerUid = getPeerCloudUid(contact.id)
            if (peerUid.isNotBlank() && _signedInUid.value != null) {
                firebaseRepo.sendEncryptedInboxMessage(
                    recipientUid = peerUid,
                    senderName = _ownPairingName.value,
                    senderPublicKeyBase64 = crypto.devicePublicKeyBase64,
                    senderFingerprint = crypto.deviceShortFingerprint,
                    cipherTextBase64 = saved.cipherTextBase64,
                    ivBase64 = saved.ivBase64,
                    algorithm = saved.algorithm,
                    burnAfterSeconds = burnAfterSeconds
                ).onSuccess {
                    _snackbarMessage.value = "E2EE-Nachricht verschlüsselt über Relay gesendet."
                }.onFailure {
                    _snackbarMessage.value = "Lokal gespeichert • Relay-Zustellung fehlgeschlagen."
                }
            }
        }
    }

    fun exportMessageEnvelope(message: DecryptedMessage): String {
        val payload = com.example.data.crypto.EncryptedPayload(
            cipherTextBase64 = message.entity.cipherTextBase64,
            ivBase64 = message.entity.ivBase64,
            keyFingerprint = message.entity.keyFingerprint,
            algorithm = message.entity.algorithm
        )
        return crypto.encodeMessageEnvelope(payload, message.entity.burnAfterSeconds)
    }

    fun importEncryptedEnvelope(rawEnvelope: String) {
        viewModelScope.launch {
            runCatching {
                val env = crypto.decodeMessageEnvelope(rawEnvelope)
                val target = activeContact.value
                val contact = if (target != null && target.peerPublicKeyBase64 == env.senderPublicKeyBase64) {
                    target
                } else {
                    repository.findOrCreateContactByPublicKey(
                        name = target?.name ?: "E2EE-Absender ${env.senderFingerprint.take(5)}",
                        publicKeyBase64 = env.senderPublicKeyBase64,
                        fingerprint = env.senderFingerprint,
                        roleLabel = "Direktes cybermsg://-Token"
                    )
                }
                repository.storeIncomingEncryptedMessage(
                    contactId = contact.id,
                    cipherTextBase64 = env.cipherTextBase64,
                    ivBase64 = env.ivBase64,
                    keyFingerprint = env.senderFingerprint,
                    algorithm = env.algorithm,
                    timestamp = env.timestamp,
                    burnAfterSeconds = env.burnAfterSeconds,
                    incrementUnread = false
                )
                _activeContactId.value = contact.id
            }.onSuccess {
                _snackbarMessage.value = "Chiffretext lokal per ECDH-P256 entschlüsselt & gespeichert."
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Ungültiges cybermsg://-Paket."
            }
        }
    }

    fun toggleContactVerified(contact: ChatContactEntity) {
        viewModelScope.launch {
            repository.verifyContact(contact.id, !contact.isVerified)
            _snackbarMessage.value = if (!contact.isVerified) "Safety Number für ${contact.name} verifiziert." else "Verifizierung zurückgesetzt."
        }
    }

    fun deleteEncryptedMessage(messageId: Long) {
        viewModelScope.launch { repository.deleteMessage(messageId) }
    }

    fun clearActiveConversation() {
        val contact = activeContact.value ?: return
        viewModelScope.launch {
            repository.clearConversation(contact.id)
            _snackbarMessage.value = "Verschlüsselter Verlauf gelöscht."
        }
    }

    fun deleteActiveContact() {
        val contact = activeContact.value ?: return
        viewModelScope.launch {
            _activeContactId.value = null
            peerUidPrefs.edit().remove(contact.id).apply()
            peerPhonePrefs.edit().remove(contact.id).apply()
            _contactPhones.value = _contactPhones.value - contact.id
            repository.deleteContact(contact.id)
            _snackbarMessage.value = "Kontakt & Schlüssel entfernt."
        }
    }

    // --- Privacy Center / Firewall / Vault (100% Real System Audit) ---
    fun updateFirewallRule(rule: FirewallRuleEntity) {
        viewModelScope.launch { repository.updateFirewallRule(rule) }
    }

    fun runPrivacyAudit() {
        if (_isRunningAudit.value) return
        viewModelScope.launch {
            _isRunningAudit.value = true
            val unverified = contacts.value.count { !it.isVerified }
            val activeToggles = osToggles.value.count { it.isEnabled }
            val totalToggles = osToggles.value.size
            val (report, selfTest) = repository.runSystemSecurityAudit(
                unverifiedContactsCount = unverified,
                activeTogglesCount = activeToggles,
                totalTogglesCount = totalToggles
            )
            _auditReport.value = report
            _selfTestResult.value = selfTest
            _telemetry.value = telemetryProvider.snapshot()
            _isRunningAudit.value = false
            _snackbarMessage.value = "System-Audit: ${report.passedCount}/${report.totalCount} Prüfungen bestanden."
        }
    }

    fun runCryptoSelfTest() {
        viewModelScope.launch { _selfTestResult.value = repository.runCryptoSelfTest() }
    }

    fun addVaultNote(title: String, body: String, category: String) {
        if (title.isBlank() || body.isBlank()) return
        viewModelScope.launch {
            repository.addVaultNote(title, body, category)
            _snackbarMessage.value = "Notiz mit AES-256-GCM im Tresor verschlüsselt."
        }
    }

    fun deleteVaultNote(id: Long) {
        viewModelScope.launch {
            repository.deleteVaultNote(id)
            _snackbarMessage.value = "Tresor-Eintrag sicher entfernt."
        }
    }

    // --- Serial-USB & Encrypted File Transfer (Send + Receive) ---
    fun refreshUsbDevices() {
        _usbDevices.value = usbHelper.listAttachedDevices()
    }

    fun requestUsbPermission(device: UsbDevice) {
        usbHelper.requestPermission(device)
        _snackbarMessage.value = "USB-Zugriff angefragt…"
    }

    suspend fun sealFileForTransfer(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        pin: String
    ): Result<CyberTransferCrypto.SealedEnvelopeInfo> = withContext(Dispatchers.Default) {
        runCatching { CyberTransferCrypto.sealBytes(bytes, pin, fileName, mimeType, kind = "FILE") }
    }

    suspend fun unsealFileFromTransfer(
        envelopeJson: String,
        pin: String
    ): Result<CyberTransferCrypto.UnsealedEnvelope> = withContext(Dispatchers.Default) {
        runCatching { CyberTransferCrypto.unsealBytes(envelopeJson, pin) }
    }

    suspend fun sendEncryptedEnvelopeOverUsb(
        device: UsbDevice,
        envelopeJson: String
    ): UsbTransferResult = withContext(Dispatchers.IO) {
        usbHelper.sendEncryptedBytes(device, envelopeJson.toByteArray(StandardCharsets.UTF_8))
    }

    suspend fun receiveEncryptedEnvelopeOverUsb(
        device: UsbDevice
    ): UsbReceiveResult = withContext(Dispatchers.IO) {
        usbHelper.receiveEncryptedBytes(device)
    }

    // --- Cyber Pairing (Real Bluetooth RFCOMM + Real NFC NDEF Read/Write) ---
    fun refreshPairingStatus() {
        _pairingStatus.value = pairingHelper.inspectStatus()
        refreshPairingToken()
    }

    fun savePairingIdentity(name: String, phone: String) {
        val cleanName = name.trim().ifBlank { "Cyber-Gerät" }
        val cleanPhone = phone.trim()
        prefs.edit().putString(KEY_OWN_NAME, cleanName).putString(KEY_OWN_PHONE, cleanPhone).apply()
        _ownPairingName.value = cleanName
        _ownPairingPhone.value = cleanPhone
        refreshPairingToken()
        _snackbarMessage.value = "Cyber-Pairing-Profil aktualisiert."
    }

    private fun refreshPairingToken() {
        val payload = CyberPairingPayload(
            name = _ownPairingName.value,
            phoneNumber = _ownPairingPhone.value,
            publicKeyBase64 = crypto.devicePublicKeyBase64,
            fingerprint = crypto.deviceShortFingerprint,
            timestamp = System.currentTimeMillis(),
            ownerUid = _signedInUid.value.orEmpty()
        )
        _pairingToken.value = pairingHelper.encodePairingToken(payload)
    }

    fun importPairingToken(rawToken: String) {
        viewModelScope.launch {
            runCatching { pairingHelper.decodePairingToken(rawToken) }
                .onSuccess { decoded ->
                    val contact = repository.importPairedContact(
                        name = decoded.name,
                        phoneNumber = decoded.phoneNumber,
                        peerPublicKeyBase64 = decoded.publicKeyBase64,
                        fingerprint = decoded.fingerprint
                    )
                    if (decoded.ownerUid.isNotBlank()) {
                        savePeerCloudUid(contact.id, decoded.ownerUid)
                    }
                    if (decoded.phoneNumber.isNotBlank()) {
                        saveContactPhone(contact.id, decoded.phoneNumber)
                    }
                    val cloudNote = if (decoded.ownerUid.isNotBlank()) " (Cloud-E2EE aktiv)" else ""
                    _snackbarMessage.value = "${contact.name} per Cyber Pairing verifiziert$cloudNote!"
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Ungültiges Cyber-Pairing-Token."
                }
        }
    }

    fun sendPairingOverBluetooth(device: BluetoothDevice) {
        viewModelScope.launch(Dispatchers.IO) {
            refreshPairingToken()
            val result = pairingHelper.sendPairingTokenOverBluetooth(device, _pairingToken.value)
            withContext(Dispatchers.Main) {
                result.onSuccess { replyToken ->
                    if (replyToken.startsWith("cyberpair://")) {
                        importPairingToken(replyToken)
                    } else {
                        _snackbarMessage.value = "Pairing-Karte per Bluetooth gesendet."
                    }
                }.onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Bluetooth-Pairing fehlgeschlagen."
                }
            }
        }
    }

    fun toggleBluetoothPairingServer() {
        if (_isBtPairingListening.value) {
            pairingHelper.cancelPairingServer()
            _isBtPairingListening.value = false
            return
        }
        _isBtPairingListening.value = true
        refreshPairingToken()
        val reply = _pairingToken.value
        viewModelScope.launch(Dispatchers.IO) {
            val res = pairingHelper.listenForPairingToken(reply)
            withContext(Dispatchers.Main) {
                _isBtPairingListening.value = false
                res.onSuccess { incoming ->
                    importPairingToken(incoming)
                }.onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "BT-Empfang beendet."
                }
            }
        }
    }

    fun armNfcTagWrite() {
        refreshPairingToken()
        nfcWritePendingToken = _pairingToken.value
        _isNfcWriteArmed.value = true
        _snackbarMessage.value = "NFC-Tag jetzt an die Rückseite des Handys halten…"
    }

    fun cancelNfcTagWrite() {
        nfcWritePendingToken = null
        _isNfcWriteArmed.value = false
    }

    fun handleNfcIntent(intent: Intent?) {
        val token = pairingHelper.extractTokenFromIntent(intent)
        if (!token.isNullOrBlank()) {
            importPairingToken(token)
        }
    }

    fun handleNfcTag(tag: Tag) {
        val pendingWrite = nfcWritePendingToken
        if (!pendingWrite.isNullOrBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                val writeRes = pairingHelper.writeTokenToTag(tag, pendingWrite)
                withContext(Dispatchers.Main) {
                    nfcWritePendingToken = null
                    _isNfcWriteArmed.value = false
                    writeRes.onSuccess {
                        _snackbarMessage.value = "Cyber-Pairing-Karte erfolgreich auf NFC-Tag geschrieben!"
                    }.onFailure { err ->
                        _snackbarMessage.value = err.localizedMessage ?: "NFC-Schreibfehler."
                    }
                }
            }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val token = pairingHelper.extractTokenFromTag(tag)
            withContext(Dispatchers.Main) {
                if (!token.isNullOrBlank()) {
                    importPairingToken(token)
                }
            }
        }
    }

    // --- Cyber To New Cyber Full Encrypted Migration (Cable + Real Bluetooth RFCOMM) ---
    suspend fun buildEncryptedMigrationBundle(pin: String): Result<Pair<CyberTransferCrypto.SealedEnvelopeInfo, CyberOsRepository.MigrationSummary>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (json, summary) = repository.exportMigrationJson()
                val sealed = CyberTransferCrypto.sealBytes(
                    rawBytes = json.toByteArray(StandardCharsets.UTF_8),
                    passphrase = pin,
                    fileName = "cyber_os_migration.cyberbak",
                    mimeType = "application/json",
                    kind = "MIGRATION_BUNDLE"
                )
                sealed to summary
            }
        }

    suspend fun restoreEncryptedMigrationBundle(
        envelopeJson: String,
        pin: String
    ): Result<CyberOsRepository.MigrationSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val unsealed = CyberTransferCrypto.unsealBytes(envelopeJson, pin)
            require(unsealed.kind == "MIGRATION_BUNDLE") { "Diese Datei ist kein Cyber-To-New-Cyber-Backup." }
            val json = String(unsealed.dataBytes, StandardCharsets.UTF_8)
            repository.importMigrationJson(json)
        }
    }

    suspend fun sendMigrationOverBluetooth(device: BluetoothDevice, envelopeJson: String): Result<Int> =
        withContext(Dispatchers.IO) {
            pairingHelper.sendMigrationBundleOverBluetooth(device, envelopeJson)
        }

    fun startBluetoothMigrationReceive(pin: String, onDone: (Result<CyberOsRepository.MigrationSummary>) -> Unit) {
        if (_isBtMigrationListening.value) {
            pairingHelper.cancelMigrationServer()
            _isBtMigrationListening.value = false
            return
        }
        _isBtMigrationListening.value = true
        viewModelScope.launch(Dispatchers.IO) {
            val receiveRes = pairingHelper.listenForMigrationBundle()
            val finalRes = receiveRes.mapCatching { envelopeJson ->
                restoreEncryptedMigrationBundle(envelopeJson, pin).getOrThrow()
            }
            withContext(Dispatchers.Main) {
                _isBtMigrationListening.value = false
                onDone(finalRes)
            }
        }
    }

    fun cancelBluetoothMigrationReceive() {
        pairingHelper.cancelMigrationServer()
        _isBtMigrationListening.value = false
    }

    // --- CORTEX & DEV-CORE Coding AI ---
    fun setCortexCodingMode(enabled: Boolean) {
        _cortexCodingMode.value = enabled
    }

    fun selectCodingLanguage(lang: String) {
        _selectedCodingLanguage.value = lang
    }

    fun toggleIncludePrivacyContext() {
        _includePrivacyContextInAi.value = !_includePrivacyContextInAi.value
    }

    fun sendCortexPrompt(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _cortexState.value is CortexUiState.Loading || _cortexState.value is CortexUiState.Streaming) {
            return
        }

        val isCoding = _cortexCodingMode.value
        val includeCtx = _includePrivacyContextInAi.value && !isCoding
        val existingHistory = cortexHistory.value.takeLast(10).map { msg ->
            content(role = if (msg.isUser) "user" else "model") { text(msg.content) }
        }

        val composedPrompt = when {
            isCoding -> "[Sprache: ${_selectedCodingLanguage.value}]\n$prompt"
            includeCtx -> {
                val t = _telemetry.value
                val score = privacyScore.value
                val blocked = totalBlockedTrackers.value
                val installedCount = storeApps.value.count { it.isInstalled }
                val activeToggles = osToggles.value.filter { it.isEnabled }.joinToString(", ") { it.title }
                "[Opt-in Cyber OS Systemkontext (ohne private Nachrichten): Schutz-Score=$score%, Aktive Tracker-Blocker=$blocked, Installierte Apps=$installedCount, PrivateDNS=${t.isPrivateDnsActive}, VPN=${t.isVpnActive}, Aktive Schutzschalter=[$activeToggles], RAM=${t.ramPercent}%, Speicher=${t.storagePercent}%, Akku=${t.batteryPercent}%, Netz=${t.networkTransport}]\nNutzeranfrage: $prompt"
            }
            else -> prompt
        }

        viewModelScope.launch {
            repository.addCortexMessage(
                isUser = true,
                content = if (isCoding) "[DEV-CORE • ${_selectedCodingLanguage.value}] $prompt" else prompt,
                includedContext = includeCtx
            )
            _cortexState.value = CortexUiState.Loading
            try {
                val result = cortexAi.streamReply(
                    history = existingHistory,
                    userPrompt = composedPrompt,
                    codingMode = isCoding,
                    onChunk = { accumulated -> _cortexState.value = CortexUiState.Streaming(accumulated) }
                )
                if (result.text.isNotBlank()) {
                    repository.addCortexMessage(
                        isUser = false,
                        content = result.text,
                        modelUsed = if (isCoding) "DEV-CORE • ${result.modelUsed}" else result.modelUsed,
                        includedContext = includeCtx
                    )
                    _cortexState.value = CortexUiState.Idle
                } else {
                    _cortexState.value = CortexUiState.Error("CORTEX hat eine leere Antwort zurückgegeben.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "CORTEX streaming timed out", e)
                _cortexState.value = CortexUiState.Error("Zeitüberschreitung bei der KI-Antwort. Bitte erneut versuchen.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "CORTEX generation failed", e)
                _cortexState.value = CortexUiState.Error(e.localizedMessage ?: "KI-Antwort fehlgeschlagen.")
            }
        }
    }

    fun clearCortexError() {
        if (_cortexState.value is CortexUiState.Error) _cortexState.value = CortexUiState.Idle
    }

    fun clearCortexHistory() {
        viewModelScope.launch {
            repository.clearCortexHistory()
            _cortexState.value = CortexUiState.Idle
            _snackbarMessage.value = "CORTEX-Verlauf lokal gelöscht."
        }
    }
}
