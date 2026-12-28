package com.example.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "CortexAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private val SYSTEM_PROMPT = """
Du bist CORTEX, der intelligente System-Assistent von Cyber OS.
Antworte immer präzise, klar, freundlich und kompetent auf Deutsch (sofern der Nutzer nicht in einer anderen Sprache schreibt).
Deine Schwerpunkte:
- Datenschutz, Zero-Trust-Sicherheit, Tracker-Vermeidung & Open-Source-Alternativen
- Kryptografie (ECDH, AES-256-GCM, OpenPGP, Safety Numbers, Passwort-Hygiene)
- Intelligente Alltags-Assistenz, Planung, Zusammenfassungen, Code & Systemanalyse
Sei ehrlich und transparent über Sicherheitsarchitektur: Erkläre bei Bedarf sachlich, welche Daten lokal bleiben und wie Verschlüsselung schützt.
Formatiere Antworten übersichtlich in kurzen Absätzen oder kompakten Stichpunkten ohne übertriebenes Markdown.
""".trimIndent()

private val CODING_SYSTEM_PROMPT = """
Du bist DEV-CORE, die spezialisierte Programmier- und Sicherheits-KI von Cyber OS.
Du schreibst sauberen, modernen, produktionsreifen und sicherheitsgeprüften Code (Kotlin, Python, Rust, C, Bash, JavaScript/TypeScript, SQL).
Antworte immer auf Deutsch mit klarer Struktur:
1. Kurze Erklärung des Lösungsansatzes (1–2 Sätze)
2. Vollständiger, direkt ausführbarer Codeblock
3. Sicherheits- & Best-Practice-Hinweise (z. B. Input-Validierung, Krypto-IVs, keine hartkodierten Secrets, USB/Bluetooth Berechtigungen)
Verwende klare Codeblöcke mit dreifachen Backticks und Sprachbezeichnung.
""".trimIndent()

private val SECURITY_UPDATE_SCHEMA = Schema.obj(
    properties = mapOf(
        "riskLevel" to Schema.enumeration(
            values = listOf("NIEDRIG", "MITTEL", "HOCH", "KRITISCH"),
            description = "Gesamtrisikostufe des Geräts"
        ),
        "headline" to Schema.string(description = "Kurze deutsche Überschrift des Sicherheitsberichts"),
        "reportSummary" to Schema.string(description = "Ausführliche deutsche Analyse potenzieller Schwachstellen bevor Angreifer sie nutzen"),
        "patches" to Schema.array(
            items = Schema.string(),
            description = "Konkrete präventive Sicherheitspatches und Schutzmaßnahmen (3 bis 5 Punkte)"
        ),
        "releaseTitle" to Schema.string(description = "Titel des 30-Tage Cyber OS Updates"),
        "releaseSummary" to Schema.string(description = "Kurzbeschreibung neuer OS-Funktionen und Sicherheitsverbesserungen"),
        "newAppName" to Schema.string(description = "Name einer neuen empfohlenen Open-Source-Datenschutz-App für den Cyber Vault Store"),
        "newAppCategory" to Schema.enumeration(
            values = listOf("Sicherheit", "Kommunikation", "Netzwerk", "Werkzeuge", "Medien", "Wissen"),
            description = "Kategorie der neuen App"
        ),
        "newAppSummary" to Schema.string(description = "Einzeilige Beschreibung der neuen App (max 70 Zeichen)"),
        "newAppDescription" to Schema.string(description = "Ausführliche Beschreibung der neuen Open-Source-App")
    )
)

data class CortexStreamResult(
    val text: String,
    val modelUsed: String
)

data class AiSecurityUpdateReport(
    val riskLevel: String,
    val headline: String,
    val reportSummary: String,
    val patches: List<String>,
    val releaseTitle: String,
    val releaseSummary: String,
    val newAppName: String,
    val newAppCategory: String,
    val newAppSummary: String,
    val newAppDescription: String,
    val modelUsed: String
)

class CortexAiService {

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content { text(systemPrompt) }
    )

    private fun createSecurityJsonModel(
        modelName: String,
        level: ThinkingLevel
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = SECURITY_UPDATE_SCHEMA
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content {
            text("Du bist der Cyber-OS-Sicherheitswächter. Analysiere Gerätemetadaten präventiv auf mögliche Schwachstellen und schlage ein konkretes 30-Tage-Update mit Sicherheitspatches und einer neuen Open-Source-App vor.")
        }
    )

    private val primaryAssistantModel by lazy { createTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, SYSTEM_PROMPT) }
    private val fallbackAssistantModel by lazy { createTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, SYSTEM_PROMPT) }

    private val primaryCodingModel by lazy { createTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, CODING_SYSTEM_PROMPT) }
    private val fallbackCodingModel by lazy { createTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, CODING_SYSTEM_PROMPT) }

    private val primarySecurityModel by lazy { createSecurityJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackSecurityModel by lazy { createSecurityJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, PRIMARY_MODEL) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; switching to fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; switching to fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, FALLBACK_MODEL) }
    }

    suspend fun streamReply(
        history: List<Content>,
        userPrompt: String,
        codingMode: Boolean = false,
        onChunk: (String) -> Unit
    ): CortexStreamResult {
        val primary = if (codingMode) primaryCodingModel else primaryAssistantModel
        val fallback = if (codingMode) fallbackCodingModel else fallbackAssistantModel
        return runWithFallback(primary, fallback) { model, usedName ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            CortexStreamResult(text = buffer.toString(), modelUsed = usedName)
        }
    }

    suspend fun analyzeVulnerabilitiesAndUpdate(
        securityPosturePrompt: String
    ): AiSecurityUpdateReport {
        val (jsonString, usedModel) = runWithFallback(primarySecurityModel, fallbackSecurityModel) { model, usedName ->
            val buffer = StringBuilder()
            model.generateContentStream(securityPosturePrompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString() to usedName
        }
        if (jsonString.isBlank()) {
            throw IllegalStateException("KI-Sicherheitswächter hat eine leere Analyse geliefert.")
        }
        val json = JSONObject(jsonString)
        val patchesArr = json.optJSONArray("patches")
        val patches = buildList {
            if (patchesArr != null) {
                for (i in 0 until patchesArr.length()) {
                    add(patchesArr.optString(i))
                }
            }
        }
        return AiSecurityUpdateReport(
            riskLevel = json.optString("riskLevel", "MITTEL"),
            headline = json.optString("headline", "Präventive Cyber-OS-Sicherheitsprüfung"),
            reportSummary = json.optString("reportSummary", "Systemkonfiguration wurde ausgewertet."),
            patches = patches.ifEmpty { listOf("Tracker-Blocker aktiv halten", "Unverifizierte E2E-Kontakte prüfen") },
            releaseTitle = json.optString("releaseTitle", "Cyber OS 30-Tage Sicherheits-Update"),
            releaseSummary = json.optString("releaseSummary", "Neue Schutzfunktionen und Open-Source-Erweiterung."),
            newAppName = json.optString("newAppName", "Wächter IDS"),
            newAppCategory = json.optString("newAppCategory", "Sicherheit"),
            newAppSummary = json.optString("newAppSummary", "Lokaler Angriffs- & Anomalie-Monitor."),
            newAppDescription = json.optString(
                "newAppDescription",
                "Analysiert verdächtige Verbindungs- und Berechtigungsmuster lokal und warnt vor möglichen Angriffsvektoren."
            ),
            modelUsed = usedModel
        )
    }
}
