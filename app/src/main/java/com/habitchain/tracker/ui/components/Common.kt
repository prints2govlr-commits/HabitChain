@file:OptIn(ExperimentalMaterial3Api::class)

package com.habitchain.tracker.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.HorizontalDivider
import com.habitchain.tracker.data.Backup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.habitchain.tracker.data.Entry
import com.habitchain.tracker.data.Habit
import com.habitchain.tracker.data.stageLabel
import com.habitchain.tracker.export.Exporter
import com.habitchain.tracker.ui.AppViewModel
import com.habitchain.tracker.ui.FILTER_PERSONAL
import com.habitchain.tracker.ui.theme.stageFill
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
fun StatTile(
    title: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.padding(4.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.10f))
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = accent)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** "All · Personal · Amma · Ravi" chips for person-specific habits. */
@Composable
fun PersonFilterRow(persons: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    if (persons.isEmpty()) return
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("All") })
        FilterChip(
            selected = selected == FILTER_PERSONAL,
            onClick = { onSelect(FILTER_PERSONAL) },
            label = { Text("Personal") })
        persons.forEach { p ->
            FilterChip(
                selected = selected == p,
                onClick = { onSelect(p) },
                label = { Text("👤 $p") })
        }
    }
}

/** Save / load buttons for a full backup file. Shows its own confirm dialog before restoring. */
class BackupActions(val backup: () -> Unit, val restore: () -> Unit)

@Composable
fun rememberBackupActions(vm: AppViewModel): BackupActions {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<Backup.Contents?>(null) }
    val toast = { msg: String -> Toast.makeText(context, msg, Toast.LENGTH_LONG).show() }

    val createFile = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) vm.backupTo(uri, toast) }

    val openFile = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.readBackup(uri) { contents, error ->
            if (contents != null) pending = contents else toast(error ?: "Couldn't read that file.")
        }
    }

    pending?.let { c ->
        val current = vm.habits.value.size
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Restore this backup?") },
            text = {
                Text(
                    "The backup has ${c.habits.size} habits and ${c.entries.size} tracked days" +
                        (if (c.exportedAt.isNotBlank()) ", saved ${c.exportedAt.replace('T', ' ')}" else "") +
                        ".\n\n" +
                        if (current > 0) "It will REPLACE the $current habit${if (current == 1) "" else "s"} on this phone, with all their history."
                        else "Your habits will be loaded into the app."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.restore(c, toast)
                    pending = null
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } }
        )
    }

    return BackupActions(
        backup = { createFile.launch("habitchain-backup-${LocalDate.now()}.json") },
        restore = { openFile.launch(arrayOf("*/*")) },
    )
}

@Composable
fun ExportMenu(vm: AppViewModel) {
    val context = LocalContext.current
    val backups = rememberBackupActions(vm)
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(Icons.Filled.MoreVert, contentDescription = "Backup and export")
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        DropdownMenuItem(
            text = { Text("Back up all data…") },
            onClick = { open = false; backups.backup() })
        DropdownMenuItem(
            text = { Text("Restore from backup…") },
            onClick = { open = false; backups.restore() })
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text("Export CSV (full log)") },
            onClick = {
                open = false
                vm.export(pdf = false) { uri, mime -> context.startActivity(Exporter.shareIntent(uri, mime)) }
            })
        DropdownMenuItem(
            text = { Text("Export PDF report") },
            onClick = {
                open = false
                vm.export(pdf = true) { uri, mime -> context.startActivity(Exporter.shareIntent(uri, mime)) }
            })
    }
}

/** Long-press dialog: set the exact stage and answer the habit's reflection prompt. */
@Composable
fun DayNoteDialog(
    habit: Habit,
    day: Long,
    entry: Entry?,
    onDismiss: () -> Unit,
    onSave: (stage: Int, note: String) -> Unit,
) {
    var stage by remember(day) { mutableStateOf(entry?.stage ?: 0) }
    var note by remember(day) { mutableStateOf(entry?.note ?: "") }
    val color = Color(habit.color)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("EEEE, d MMM yyyy")))
        },
        text = {
            Column {
                Text(habit.name, style = MaterialTheme.typography.labelLarge, color = color)
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    (0..3).forEach { s ->
                        FilterChip(
                            selected = stage == s,
                            onClick = { stage = s },
                            label = { Text(if (s == 0) "None" else habit.stageLabel(s)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (s == 0) MaterialTheme.colorScheme.surfaceVariant
                                else stageFill(color, s).copy(alpha = maxOf(0.3f, stageFill(color, s).alpha))
                            )
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                val prompt = habit.reflectionPrompt?.takeIf { it.isNotBlank() }
                if (prompt != null) {
                    Text(prompt, fontStyle = FontStyle.Italic, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    placeholder = { Text("Quick note for this day…") }
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(stage, note) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
