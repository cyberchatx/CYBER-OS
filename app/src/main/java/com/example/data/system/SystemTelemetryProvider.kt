package com.example.data.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.StatFs
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

data class DeviceTelemetry(
    val ramUsedMb: Long,
    val ramTotalMb: Long,
    val ramPercent: Int,
    val storageUsedGb: Float,
    val storageTotalGb: Float,
    val storagePercent: Int,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val batteryTempC: Float,
    val networkTransport: String,
    val isVpnActive: Boolean,
    val isPrivateDnsActive: Boolean,
    val privateDnsServer: String,
    val isNetworkValidated: Boolean,
    val isMetered: Boolean,
    val uidRxKb: Long,
    val uidTxKb: Long,
    val deviceModel: String,
    val cpuAbi: String,
    val hostApiLevel: Int,
    val securityPatch: String,
    val securityPatchAgeDays: Int,
    val installedUserAppsCount: Int
)

data class SecurityAuditFinding(
    val title: String,
    val detail: String,
    val passed: Boolean
)

data class SystemAuditReport(
    val timestamp: Long,
    val findings: List<SecurityAuditFinding>,
    val passedCount: Int,
    val totalCount: Int
)

class SystemTelemetryProvider(private val context: Context) {

    fun snapshot(): DeviceTelemetry {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)
        val usedRamMb = (totalRamMb - availRamMb).coerceAtLeast(0L)
        val ramPct = ((usedRamMb * 100L) / totalRamMb).toInt().coerceIn(0, 100)

        val stat = StatFs(Environment.getDataDirectory().path)
        val totalBytes = stat.totalBytes.coerceAtLeast(1L)
        val availBytes = stat.availableBytes
        val usedBytes = (totalBytes - availBytes).coerceAtLeast(0L)
        val totalGb = totalBytes / (1024f * 1024f * 1024f)
        val usedGb = usedBytes / (1024f * 1024f * 1024f)
        val storagePct = ((usedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val tempRaw = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = if (tempRaw > 0) tempRaw / 10f else 0f

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val active = cm?.activeNetwork
        val caps = active?.let { cm.getNetworkCapabilities(it) }
        val linkProps = active?.let { cm.getLinkProperties(it) }

        val isVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        val isValidated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val isMetered = cm?.isActiveNetworkMetered == true
        val isPrivateDns = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            linkProps?.isPrivateDnsActive == true
        } else false
        val privateDnsServer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            linkProps?.privateDnsServerName.orEmpty()
        } else ""

        val transport = when {
            caps == null -> "Offline"
            isVpn -> "VPN-Tunnel"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WLAN"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobilfunk"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Aktiv"
        }

        val uid = Process.myUid()
        val rxBytes = TrafficStats.getUidRxBytes(uid)
        val txBytes = TrafficStats.getUidTxBytes(uid)
        val rxKb = if (rxBytes >= 0L) rxBytes / 1024L else 0L
        val txKb = if (txBytes >= 0L) txBytes / 1024L else 0L

        val patch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Build.VERSION.SECURITY_PATCH else "Unbekannt"
        val patchAge = computePatchAgeDays(patch)

        val userAppsCount = runCatching {
            context.packageManager.getInstalledApplications(0).size
        }.getOrDefault(0)

        return DeviceTelemetry(
            ramUsedMb = usedRamMb,
            ramTotalMb = totalRamMb,
            ramPercent = ramPct,
            storageUsedGb = usedGb,
            storageTotalGb = totalGb,
            storagePercent = storagePct,
            batteryPercent = batteryPct,
            isCharging = isCharging,
            batteryTempC = tempC,
            networkTransport = transport,
            isVpnActive = isVpn,
            isPrivateDnsActive = isPrivateDns,
            privateDnsServer = privateDnsServer,
            isNetworkValidated = isValidated,
            isMetered = isMetered,
            uidRxKb = rxKb,
            uidTxKb = txKb,
            deviceModel = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
            cpuAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unbekannt",
            hostApiLevel = Build.VERSION.SDK_INT,
            securityPatch = patch,
            securityPatchAgeDays = patchAge,
            installedUserAppsCount = userAppsCount
        )
    }

    fun runRealSystemAudit(
        unverifiedContactsCount: Int,
        activeTogglesCount: Int,
        totalTogglesCount: Int,
        cryptoPassed: Boolean
    ): SystemAuditReport {
        val t = snapshot()
        val findings = listOf(
            SecurityAuditFinding(
                title = "Private DNS (DNS-over-TLS)",
                detail = if (t.isPrivateDnsActive) {
                    if (t.privateDnsServer.isNotBlank()) "Aktiv: ${t.privateDnsServer}" else "Automatisch aktiv"
                } else {
                    "Nicht aktiv – in Android-Einstellungen unter Netzwerk empfehlbar"
                },
                passed = t.isPrivateDnsActive
            ),
            SecurityAuditFinding(
                title = "VPN-Transport",
                detail = if (t.isVpnActive) "System-VPN-Tunnel erkannt" else "Kein aktives System-VPN erkannt (${t.networkTransport})",
                passed = t.isVpnActive
            ),
            SecurityAuditFinding(
                title = "Android-Sicherheitspatch",
                detail = if (t.securityPatchAgeDays >= 0) {
                    "Stand ${t.securityPatch} (${t.securityPatchAgeDays} Tage alt)"
                } else {
                    "Stand ${t.securityPatch}"
                },
                passed = t.securityPatchAgeDays in 0..90
            ),
            SecurityAuditFinding(
                title = "ECDH-P256 + AES-256-GCM Selbsttest",
                detail = if (cryptoPassed) "Verschlüsselung & Entschlüsselung live verifiziert" else "Selbsttest fehlgeschlagen",
                passed = cryptoPassed
            ),
            SecurityAuditFinding(
                title = "E2EE-Kontakte verifiziert",
                detail = if (unverifiedContactsCount == 0) "Keine unverifizierten Kontakte vorhanden" else "$unverifiedContactsCount Kontakt(e) ohne bestätigte Safety Number",
                passed = unverifiedContactsCount == 0
            ),
            SecurityAuditFinding(
                title = "Schutz-Kontrollzentrum",
                detail = "$activeTogglesCount von $totalTogglesCount Schutzprofilen aktiviert",
                passed = activeTogglesCount >= (totalTogglesCount * 0.6f).toInt().coerceAtLeast(1)
            ),
            SecurityAuditFinding(
                title = "Speicher- & RAM-Reserve",
                detail = "RAM ${t.ramPercent}% belegt • Speicher ${t.storagePercent}% belegt • Eigen-Traffic ${t.uidRxKb} KB↓ / ${t.uidTxKb} KB↑",
                passed = t.storagePercent < 90 && t.ramPercent < 92
            )
        )
        return SystemAuditReport(
            timestamp = System.currentTimeMillis(),
            findings = findings,
            passedCount = findings.count { it.passed },
            totalCount = findings.size
        )
    }

    private fun computePatchAgeDays(patch: String): Int {
        return runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = fmt.parse(patch) ?: return -1
            val diffMs = (System.currentTimeMillis() - date.time).coerceAtLeast(0L)
            TimeUnit.MILLISECONDS.toDays(diffMs).toInt()
        }.getOrDefault(-1)
    }
}
