package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.CortexMessageEntity
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberLocalImage
import com.example.ui.components.CyberStatusPill
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberCard
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.CyberRed
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberTextMuted
import com.example.ui.theme.CyberTextPrimary
import com.example.ui.theme.CyberTextSecondary
import com.example.ui.theme.CyberVoid
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.CortexUiState

private val QUICK_PROMPTS = listOf(
    "Datenschutz-Check erstellen",
    "Google-Alternativen für den Alltag",
    "Erkläre ECDH & AES-256-GCM einfach",
    "Starkes Passwort-Konzept",
    "Fokus-Tagesplan entwerfen"
)

private val CODING_LANGUAGES = listOf("Kotlin", "Python", "Rust", "C", "Bash", "JS/TS")

private val CODING_PROMPTS = listOf(
    "AES-256-GCM Datei-Verschlüsselung schreiben",
    "Sicheren REST-Client mit Timeout bauen",
    "Serial-USB Paket-Frame-Parser erstellen",
    "Passwort-Generator mit hoher Entropie",
    "Code auf Schwachstellen prüfen"
)

@Composable
fun CortexScreen(
    history: List<CortexMessageEntity>,
    uiState: CortexUiState,
    includeContext: Boolean,
    privacyScore: Int,
    codingMode: Boolean,
    selectedLanguage: String,
    onSetCodingMode: (Boolean) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onToggleContext: () -> Unit,
    onSendPrompt: (String) -> Unit,
    onSaveToVault: (title: String, body: String) -> Unit,
    onNotify: (String) -> Unit,
    onClearError: () -> Unit,
    onClearHistory: () -> Unit
) {
    val context = LocalContext.current
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val isBusy = uiState is CortexUiState.Loading || uiState is CortexUiState.Streaming
    val accent = if (codingMode) CyberEmerald else CyberCyan

    LaunchedEffect(history.size, uiState) {
        val totalItems = history.size + if (uiState is CortexUiState.Streaming || uiState is CortexUiState.Loading) 1 else 0
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems)
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "cortex_pulse")
    val orbScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isBusy) 1.1f else 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isBusy) 700 else 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_scale"
    )

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .scale(orbScale)
                            .clip(CircleShape)
                            .border(1.5.dp, if (isBusy) CyberEmerald else accent.copy(alpha = 0.7f), CircleShape)
                    ) {
                        CyberLocalImage(
                            drawableRes = R.drawable.img_cortex_core,
                            contentDescription = stringResource(R.string.cd_cortex_core),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column {
                        Text(
                            text = if (codingMode) "DEV-CORE KI" else "CORTEX KI",
                            style = MaterialTheme.typography.headlineSmall,
                            color = CyberTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                isBusy && codingMode -> "Schreibt $selectedLanguage-Code…"
                                isBusy -> "Verarbeitet Anfrage…"
                                codingMode -> "Code-Generator & Sicherheits-Review"
                                else -> "Intelligenter Cyber-OS-Assistent"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isBusy) CyberEmerald else accent
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (history.isNotEmpty()) {
                        IconButton(
                            onClick = onClearHistory,
                            modifier = Modifier.testTag("cortex_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_clear_chat),
                                tint = CyberTextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Mode Segmented Toggle: Assistent | DEV-CORE Code
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !codingMode,
                    onClick = { onSetCodingMode(false) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("cortex_mode_assistant"),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = CyberCyan.copy(alpha = 0.2f),
                        activeContentColor = CyberCyan,
                        inactiveContainerColor = CyberCard,
                        inactiveContentColor = CyberTextSecondary,
                        activeBorderColor = CyberCyan.copy(alpha = 0.65f),
                        inactiveBorderColor = CyberBorder
                    ),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                ) {
                    Text("Assistent", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
                SegmentedButton(
                    selected = codingMode,
                    onClick = { onSetCodingMode(true) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("cortex_mode_coding"),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = CyberEmerald.copy(alpha = 0.2f),
                        activeContentColor = CyberEmerald,
                        inactiveContainerColor = CyberCard,
                        inactiveContentColor = CyberTextSecondary,
                        activeBorderColor = CyberEmerald.copy(alpha = 0.65f),
                        inactiveBorderColor = CyberBorder
                    ),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                ) {
                    Text("DEV-CORE Code", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (codingMode) {
                // Programming language selector chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(CODING_LANGUAGES) { lang ->
                        val active = lang == selectedLanguage
                        FilterChip(
                            selected = active,
                            onClick = { onSelectLanguage(lang) },
                            modifier = Modifier.testTag("cortex_lang_${lang.lowercase().replace("/", "_")}"),
                            label = {
                                Text(
                                    text = lang,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMonoFamily
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Terminal,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = if (active) CyberEmerald else CyberTextMuted
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberEmerald.copy(alpha = 0.2f),
                                selectedLabelColor = CyberEmerald,
                                containerColor = CyberCard,
                                labelColor = CyberTextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = active,
                                borderColor = CyberBorder,
                                selectedBorderColor = CyberEmerald.copy(alpha = 0.7f)
                            )
                        )
                    }
                }
            } else {
                // Transparent Privacy Mode Banner + Opt-in Context Toggle
                CyberGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    highlighted = includeContext,
                    accentColor = CyberEmerald,
                    cornerRadius = 16.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = if (includeContext) CyberEmerald else CyberCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Verlauf bleibt lokal • Opt-in Telemetrie",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CyberTextPrimary
                                )
                                Text(
                                    text = if (includeContext) "System-Score ($privacyScore%) wird als Kontext angefügt" else "Nur dein Text wird an die KI übergeben",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CyberTextMuted
                                )
                            }
                        }
                        Switch(
                            checked = includeContext,
                            onCheckedChange = { onToggleContext() },
                            modifier = Modifier.testTag("cortex_context_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CyberVoid,
                                checkedTrackColor = CyberEmerald
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Messages area
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                if (history.isEmpty() && uiState is CortexUiState.Idle) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp, bottom = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(124.dp)
                                    .scale(orbScale)
                                    .clip(CircleShape)
                                    .border(1.5.dp, accent.copy(alpha = 0.45f), CircleShape)
                            ) {
                                CyberLocalImage(
                                    drawableRes = R.drawable.img_cortex_core,
                                    contentDescription = stringResource(R.string.cd_cortex_core),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Text(
                                text = if (codingMode) "DEV-CORE bereit ($selectedLanguage)" else "Bereit für deine Anfrage",
                                style = MaterialTheme.typography.headlineSmall,
                                color = CyberTextPrimary
                            )
                            Text(
                                text = if (codingMode) {
                                    "Lass Code schreiben, Sicherheitslücken analysieren oder Protokolle für Serial-USB & E2EE entwerfen. Codeblöcke kannst du direkt kopieren oder verschlüsselt im Tresor sichern."
                                } else {
                                    "Frag CORTEX nach Datenschutz-Tipps, Kryptografie, Open-Source-Apps, Code oder Alltagsplanung. Dein Verlauf wird nur lokal auf diesem Gerät gespeichert."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = CyberTextSecondary
                            )
                            CyberStatusPill(
                                label = if (codingMode) "DEV-CORE • $selectedLanguage Sandbox-Prompt" else "KI-Engine • Gemini via App Check (ohne API-Key)",
                                accent = accent
                            )
                        }
                    }
                }

                items(history, key = { it.id }) { msg ->
                    CortexBubble(
                        isUser = msg.isUser,
                        text = msg.content,
                        badge = if (!msg.isUser && msg.modelUsed.isNotBlank()) msg.modelUsed else if (msg.includedContext) "mit Systemkontext" else null,
                        onCopyCode = { code ->
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("DEV-CORE Code", code))
                            onNotify("Code in die Zwischenablage kopiert.")
                        },
                        onSaveCode = { lang, code ->
                            onSaveToVault("Code-Snippet ($lang)", code)
                        }
                    )
                }

                if (uiState is CortexUiState.Loading) {
                    item {
                        CyberGlassCard(
                            modifier = Modifier.fillMaxWidth(0.75f),
                            accentColor = accent,
                            highlighted = true
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = accent
                                )
                                Text(
                                    text = if (codingMode) "DEV-CORE generiert Code…" else "CORTEX denkt nach…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = accent
                                )
                            }
                        }
                    }
                }

                if (uiState is CortexUiState.Streaming) {
                    item {
                        CortexBubble(
                            isUser = false,
                            text = uiState.partialText,
                            badge = "Stream aktiv…",
                            onCopyCode = { code ->
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("DEV-CORE Code", code))
                                onNotify("Code in die Zwischenablage kopiert.")
                            },
                            onSaveCode = { lang, code ->
                                onSaveToVault("Code-Snippet ($lang)", code)
                            }
                        )
                    }
                }

                if (uiState is CortexUiState.Error) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CyberRed.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, CyberRed.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cortex_error_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = CyberRed)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Fehler bei der KI-Antwort",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = CyberRed
                                    )
                                    Text(
                                        text = uiState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CyberTextPrimary
                                    )
                                }
                                IconButton(onClick = onClearError) {
                                    Icon(Icons.Rounded.Info, contentDescription = stringResource(R.string.cd_close), tint = CyberTextSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // Quick prompts
            val prompts = if (codingMode) CODING_PROMPTS else QUICK_PROMPTS
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                items(prompts) { prompt ->
                    FilterChip(
                        selected = false,
                        onClick = { if (!isBusy) onSendPrompt(prompt) },
                        label = {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        leadingIcon = {
                            Icon(
                                if (codingMode) Icons.Rounded.Code else Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = accent
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CyberCard,
                            labelColor = CyberTextPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = false,
                            borderColor = CyberBorder
                        )
                    )
                }
            }

            // Input bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("cortex_prompt_input"),
                    placeholder = {
                        Text(
                            if (codingMode) "$selectedLanguage-Aufgabe an DEV-CORE…" else "Nachricht an CORTEX…",
                            color = CyberTextMuted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    shape = RoundedCornerShape(18.dp),
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = CyberBorder,
                        focusedContainerColor = CyberSurface,
                        unfocusedContainerColor = CyberSurface,
                        focusedTextColor = CyberTextPrimary,
                        unfocusedTextColor = CyberTextPrimary
                    )
                )
                Surface(
                    onClick = {
                        if (input.isNotBlank() && !isBusy) {
                            onSendPrompt(input)
                            input = ""
                        }
                    },
                    enabled = input.isNotBlank() && !isBusy,
                    shape = CircleShape,
                    color = if (input.isNotBlank() && !isBusy) accent else CyberCard,
                    border = BorderStroke(1.dp, if (input.isNotBlank() && !isBusy) accent else CyberBorder),
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("cortex_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.cd_send),
                            tint = if (input.isNotBlank() && !isBusy) CyberVoid else CyberTextMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

private sealed interface MessageSegment {
    data class Plain(val text: String) : MessageSegment
    data class Code(val language: String, val code: String) : MessageSegment
}

private fun parseMessageSegments(raw: String): List<MessageSegment> {
    val regex = Regex("```([a-zA-Z0-9_+#.-]*)\\s*\\n([\\s\\S]*?)```")
    val segments = mutableListOf<MessageSegment>()
    var cursor = 0
    for (match in regex.findAll(raw)) {
        if (match.range.first > cursor) {
            val plain = raw.substring(cursor, match.range.first).trim()
            if (plain.isNotEmpty()) segments.add(MessageSegment.Plain(plain))
        }
        val lang = match.groupValues[1].ifBlank { "code" }
        val code = match.groupValues[2].trimEnd()
        segments.add(MessageSegment.Code(lang, code))
        cursor = match.range.last + 1
    }
    if (cursor < raw.length) {
        val tail = raw.substring(cursor).trim()
        if (tail.isNotEmpty()) segments.add(MessageSegment.Plain(tail))
    }
    return if (segments.isEmpty()) listOf(MessageSegment.Plain(raw)) else segments
}

@Composable
private fun CortexBubble(
    isUser: Boolean,
    text: String,
    badge: String?,
    onCopyCode: (String) -> Unit,
    onSaveCode: (lang: String, code: String) -> Unit
) {
    val isDevCore = badge?.startsWith("DEV-CORE") == true || text.startsWith("[DEV-CORE")
    val bubbleAccent = if (isDevCore) CyberEmerald else CyberCyan
    val segments = if (!isUser) parseMessageSegments(text) else listOf(MessageSegment.Plain(text))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = if (isUser) bubbleAccent.copy(alpha = 0.16f) else CyberCard.copy(alpha = 0.94f),
            border = BorderStroke(
                1.dp,
                if (isUser) bubbleAccent.copy(alpha = 0.48f) else CyberBorder
            ),
            modifier = Modifier.widthIn(max = if (!isUser && segments.any { it is MessageSegment.Code }) 360.dp else 330.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isUser) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isDevCore) Icons.Rounded.Code else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = bubbleAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isDevCore) "DEV-CORE" else "CORTEX",
                            style = MaterialTheme.typography.labelSmall,
                            color = bubbleAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                segments.forEach { seg ->
                    when (seg) {
                        is MessageSegment.Plain -> {
                            Text(
                                text = seg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CyberTextPrimary
                            )
                        }
                        is MessageSegment.Code -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CyberVoid.copy(alpha = 0.92f))
                                    .border(1.dp, CyberEmerald.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(CyberSurface.copy(alpha = 0.9f))
                                        .padding(start = 10.dp, end = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = seg.language.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyberEmerald,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { onCopyCode(seg.code) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Code kopieren",
                                                tint = CyberCyan,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(onClick = { onSaveCode(seg.language, seg.code) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.BookmarkAdd,
                                                contentDescription = "Code im Tresor sichern",
                                                tint = CyberEmerald,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = seg.code,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = CyberTextPrimary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(10.dp)
                                )
                            }
                        }
                    }
                }
                if (!badge.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = CyberEmerald,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberTextMuted
                        )
                    }
                }
            }
        }
    }
}
