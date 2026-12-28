package com.example.data.hardware

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

data class SimSlotInfo(
    val subscriptionId: Int,
    val slotIndex: Int,
    val carrierName: String,
    val displayName: String,
    val phoneNumberLabel: String,
    val isRoaming: Boolean,
    val accountHandle: PhoneAccountHandle?
)

data class TelephonyStatus(
    val hasTelephonyFeature: Boolean,
    val hasPhoneStatePermission: Boolean,
    val hasCallPermission: Boolean,
    val simStateLabel: String,
    val isSimReady: Boolean,
    val operatorName: String,
    val networkTypeLabel: String,
    val isAirplaneMode: Boolean,
    val sims: List<SimSlotInfo>
)

sealed interface CallLaunchResult {
    data class Placed(val number: String, val mode: String, val simLabel: String) : CallLaunchResult
    data class Failed(val reason: String) : CallLaunchResult
}

class SimTelephonyHelper(private val context: Context) {

    private val telephonyManager: TelephonyManager? =
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    private val subscriptionManager: SubscriptionManager? =
        context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
    private val telecomManager: TelecomManager? =
        context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager

    fun hasPhoneStatePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED

    fun hasCallPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission", "HardwareIds")
    fun inspectStatus(): TelephonyStatus {
        val hasFeature = context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        val hasPhoneState = hasPhoneStatePermission()
        val hasCall = hasCallPermission()
        val airplaneMode = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
        }.getOrDefault(false)

        val tm = telephonyManager
        val simState = tm?.simState ?: TelephonyManager.SIM_STATE_UNKNOWN
        val isReady = simState == TelephonyManager.SIM_STATE_READY
        val simStateLabel = when {
            airplaneMode -> "Flugmodus aktiv"
            !hasFeature || tm == null -> "Kein Mobilfunkmodul"
            simState == TelephonyManager.SIM_STATE_READY -> "SIM bereit"
            simState == TelephonyManager.SIM_STATE_ABSENT -> "Keine SIM-Karte"
            simState == TelephonyManager.SIM_STATE_PIN_REQUIRED -> "SIM-PIN erforderlich"
            simState == TelephonyManager.SIM_STATE_PUK_REQUIRED -> "SIM-PUK erforderlich"
            simState == TelephonyManager.SIM_STATE_NETWORK_LOCKED -> "Netzsperre aktiv"
            else -> "Status unbekannt"
        }

        val operator = runCatching {
            val net = tm?.networkOperatorName.orEmpty().trim()
            val sim = tm?.simOperatorName.orEmpty().trim()
            net.ifBlank { sim }.ifBlank { "Kein Netz" }
        }.getOrDefault("Unbekannt")

        val networkTypeLabel = if (hasPhoneState && tm != null && isReady && !airplaneMode) {
            runCatching {
                val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    tm.dataNetworkType
                } else {
                    @Suppress("DEPRECATION")
                    tm.networkType
                }
                when (type) {
                    TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
                    TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
                    TelephonyManager.NETWORK_TYPE_HSPAP,
                    TelephonyManager.NETWORK_TYPE_HSPA,
                    TelephonyManager.NETWORK_TYPE_HSDPA,
                    TelephonyManager.NETWORK_TYPE_HSUPA,
                    TelephonyManager.NETWORK_TYPE_UMTS -> "3G UMTS"
                    TelephonyManager.NETWORK_TYPE_EDGE,
                    TelephonyManager.NETWORK_TYPE_GPRS,
                    TelephonyManager.NETWORK_TYPE_GSM -> "2G GSM"
                    else -> if (operator != "Kein Netz") "Mobilfunk" else "Keine Verbindung"
                }
            }.getOrDefault("Mobilfunk")
        } else if (airplaneMode) {
            "Offline"
        } else {
            if (hasPhoneState) "Kein Signal" else "Freigabe nötig"
        }

        val tcm = telecomManager
        val callAccounts: List<PhoneAccountHandle> = if (hasPhoneState && tcm != null) {
            runCatching { tcm.callCapablePhoneAccounts.orEmpty() }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val sm = subscriptionManager
        val sims = if (hasPhoneState && sm != null) {
            runCatching {
                sm.activeSubscriptionInfoList.orEmpty().mapIndexed { idx, info ->
                    val rawNumber = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        runCatching { sm.getPhoneNumber(info.subscriptionId) }.getOrDefault("")
                    } else {
                        @Suppress("DEPRECATION")
                        info.number.orEmpty()
                    }
                    val carrier = info.carrierName?.toString().orEmpty().ifBlank { operator }
                    val display = info.displayName?.toString().orEmpty().ifBlank { "SIM ${info.simSlotIndex + 1}" }
                    SimSlotInfo(
                        subscriptionId = info.subscriptionId,
                        slotIndex = info.simSlotIndex,
                        carrierName = carrier,
                        displayName = display,
                        phoneNumberLabel = rawNumber.ifBlank { "Nummer nicht übermittelt" },
                        isRoaming = info.dataRoaming == SubscriptionManager.DATA_ROAMING_ENABLE,
                        accountHandle = callAccounts.getOrNull(idx)
                    )
                }
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        return TelephonyStatus(
            hasTelephonyFeature = hasFeature,
            hasPhoneStatePermission = hasPhoneState,
            hasCallPermission = hasCall,
            simStateLabel = simStateLabel,
            isSimReady = isReady,
            operatorName = operator,
            networkTypeLabel = networkTypeLabel,
            isAirplaneMode = airplaneMode,
            sims = sims
        )
    }

    fun sanitizeNumber(raw: String): String =
        raw.filter { it.isDigit() || it == '+' || it == '*' || it == '#' || it == ',' || it == ';' }.trim()

    fun isEmergencyNumber(number: String): Boolean {
        val digits = number.filter { it.isDigit() }
        return digits in setOf("112", "110", "911", "999", "000", "08", "118")
    }

    @SuppressLint("MissingPermission")
    fun placeDirectCall(rawNumber: String, simSlot: SimSlotInfo?): CallLaunchResult {
        val cleaned = sanitizeNumber(rawNumber)
        if (cleaned.isEmpty()) {
            return CallLaunchResult.Failed("Bitte eine gültige Telefonnummer eingeben.")
        }
        val status = inspectStatus()
        if (!status.hasTelephonyFeature) {
            return openSystemDialer(cleaned)
        }
        if (status.isAirplaneMode && !isEmergencyNumber(cleaned)) {
            return CallLaunchResult.Failed("Flugmodus ist aktiv. Bitte für SIM-Anrufe deaktivieren.")
        }
        // Android mandates ACTION_DIAL for emergency numbers
        if (isEmergencyNumber(cleaned) || !hasCallPermission()) {
            return openSystemDialer(cleaned)
        }

        val uri = Uri.fromParts("tel", cleaned, null)
        val simLabel = simSlot?.let { "SIM ${it.slotIndex + 1} (${it.carrierName})" }
            ?: status.operatorName.ifBlank { "Standard-SIM" }

        return runCatching {
            val handle = simSlot?.accountHandle
            if (handle != null && telecomManager != null) {
                val extras = Bundle().apply {
                    putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handle)
                }
                telecomManager.placeCall(uri, extras)
            } else {
                val intent = Intent(Intent.ACTION_CALL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
            CallLaunchResult.Placed(cleaned, mode = "DIREKT", simLabel = simLabel)
        }.getOrElse { err ->
            // Fallback to dialer if carrier/OS blocks direct call intent
            openSystemDialer(cleaned).let { fallback ->
                if (fallback is CallLaunchResult.Placed) fallback
                else CallLaunchResult.Failed(err.localizedMessage ?: "Anruf konnte nicht gestartet werden.")
            }
        }
    }

    fun openSystemDialer(rawNumber: String): CallLaunchResult {
        val cleaned = sanitizeNumber(rawNumber)
        if (cleaned.isEmpty()) {
            return CallLaunchResult.Failed("Bitte eine gültige Telefonnummer eingeben.")
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", cleaned, null)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            val mode = if (isEmergencyNumber(cleaned)) "NOTRUF" else "DIALER"
            CallLaunchResult.Placed(cleaned, mode = mode, simLabel = "System-Dialer")
        }.getOrElse { err ->
            CallLaunchResult.Failed(err.localizedMessage ?: "Keine Telefon-App auf diesem Gerät verfügbar.")
        }
    }
}
