package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.DecryptedVaultNote
import com.example.ui.components.CyberGlassCard
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.CyberRed
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberTextMuted
import com.example.ui.theme.CyberTextPrimary
import com.example.ui.theme.CyberTextSecondary
import com.example.ui.theme.CyberVoid

@Composable
fun NotesScreen(
    notes: List<DecryptedVaultNote>,
    onBack: () -> Unit,
    onAddNote: (title: String, body: String, category: String) -> Unit,
    onDeleteNote: (Long) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var search by rememberSaveable { mutableStateOf("") }
    var showCipher by rememberSaveable { mutableStateOf(false) }
    var showDialog by remember { mutableStateOf(false) }

    val filtered = remember(notes, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) notes
        else notes.filter {
            it.entity.title.lowercase().contains(q) ||
                it.content.lowercase().contains(q) ||
                it.entity.category.lowercase().contains(q)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 860.dp)) {
            Surface(color = CyberSurface, border = BorderStroke(1.dp, CyberBorder)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("notes_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = CyberTextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Chronik Notizen", style = MaterialTheme.typography.titleLarge, color = CyberTextPrimary)
                        Text("Lokal verschlüsselt • AES-256-GCM", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                    }
                    IconButton(onClick = { showCipher = !showCipher }) {
                        Icon(Icons.Rounded.Code, contentDescription = stringResource(R.string.cd_toggle_cipher), tint = if (showCipher) CyberCyan else CyberTextSecondary)
                    }
                }
            }

            Column(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.cd_search), tint = CyberCyan) },
                    placeholder = { Text("Notizen durchsuchen…", color = CyberTextMuted) },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyberCyan,
                        unfocusedBorderColor = CyberBorder,
                        focusedContainerColor = CyberSurface,
                        unfocusedContainerColor = CyberSurface,
                        focusedTextColor = CyberTextPrimary,
                        unfocusedTextColor = CyberTextPrimary
                    )
                )

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.EditNote, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(32.dp))
                                    Text("Keine Notizen gefunden", style = MaterialTheme.typography.titleSmall, color = CyberTextPrimary)
                                    Text("Erstelle über + eine neue verschlüsselte Notiz.", style = MaterialTheme.typography.bodySmall, color = CyberTextSecondary)
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.entity.id }) { note ->
                            CyberGlassCard(highlighted = showCipher, accentColor = CyberCyan, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(note.entity.title, style = MaterialTheme.typography.titleMedium, color = CyberTextPrimary)
                                            Text(note.entity.category, style = MaterialTheme.typography.labelSmall, color = CyberEmerald)
                                        }
                                        IconButton(
                                            onClick = {
                                                val share = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_SUBJECT, note.entity.title)
                                                    putExtra(Intent.EXTRA_TEXT, note.content)
                                                }
                                                context.startActivity(Intent.createChooser(share, "Notiz teilen"))
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Share, contentDescription = "Teilen", tint = CyberCyan)
                                        }
                                        IconButton(onClick = { onDeleteNote(note.entity.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = CyberRed)
                                        }
                                    }
                                    Text(
                                        text = if (showCipher) note.entity.cipherTextBase64 else note.content,
                                        style = if (showCipher) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
                                        color = if (showCipher) CyberCyan else CyberTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showDialog = true },
            containerColor = CyberCyan,
            contentColor = CyberVoid,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp)
                .testTag("notes_add_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_add_note))
        }
    }

    if (showDialog) {
        var title by rememberSaveable { mutableStateOf("") }
        var body by rememberSaveable { mutableStateOf("") }
        var category by rememberSaveable { mutableStateOf("Privat") }
        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = CyberSurface,
            title = { Text("Neue verschlüsselte Notiz", color = CyberTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Titel") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberCyan,
                            unfocusedBorderColor = CyberBorder,
                            focusedTextColor = CyberTextPrimary,
                            unfocusedTextColor = CyberTextPrimary
                        )
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Inhalt") },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberCyan,
                            unfocusedBorderColor = CyberBorder,
                            focusedTextColor = CyberTextPrimary,
                            unfocusedTextColor = CyberTextPrimary
                        )
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Privat", "Arbeit", "Sicherheit").forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank() && body.isNotBlank()) {
                            onAddNote(title, body, category)
                            showDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyberEmerald, contentColor = CyberVoid)
                ) {
                    Text("Verschlüsselt speichern", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Abbrechen", color = CyberTextSecondary)
                }
            }
        )
    }
}
