@file:OptIn(ExperimentalMaterial3Api::class)

package com.habitchain.tracker.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.habitchain.tracker.data.GoalType
import com.habitchain.tracker.data.goal
import com.habitchain.tracker.ui.AppViewModel
import com.habitchain.tracker.ui.components.ChainDay
import com.habitchain.tracker.ui.theme.HabitPalette
import com.habitchain.tracker.ui.theme.colorName

@Composable
fun EditHabitScreen(
    vm: AppViewModel,
    habitId: Long,
    onDone: () -> Unit,
    onDeleted: () -> Unit,
) {
    val context = LocalContext.current
    val isNew = habitId <= 0L
    val allHabits by vm.habits.collectAsStateWithLifecycle()
    val knownPersons = allHabits.mapNotNull { it.personName?.takeIf { p -> p.isNotBlank() } }.distinct()

    var initialized by rememberSaveable { mutableStateOf(isNew) }
    var name by rememberSaveable { mutableStateOf("") }
    var color by rememberSaveable { mutableStateOf(HabitPalette[3].argb) }
    var goal by rememberSaveable { mutableStateOf(GoalType.CONTINUOUS) }
    var target by rememberSaveable { mutableStateOf(30) }
    var customTarget by rememberSaveable { mutableStateOf("") }
    var person by rememberSaveable { mutableStateOf("") }
    var prompt by rememberSaveable { mutableStateOf("") }
    var s1 by rememberSaveable { mutableStateOf("") }
    var s2 by rememberSaveable { mutableStateOf("") }
    var s3 by rememberSaveable { mutableStateOf("") }
    var reminderOn by rememberSaveable { mutableStateOf(false) }
    var reminderMin by rememberSaveable { mutableStateOf(20 * 60) }
    var hue by remember { mutableFloatStateOf(200f) }
    var confirmDelete by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf(false) }

    LaunchedEffect(habitId) {
        if (!initialized) {
            vm.getHabit(habitId)?.let { h ->
                name = h.name
                color = h.color
                goal = h.goal
                if (h.targetDays > 0) target = h.targetDays
                if (target !in TargetPresets) customTarget = target.toString()
                person = h.personName.orEmpty()
                prompt = h.reflectionPrompt.orEmpty()
                s1 = h.stage1Label.orEmpty(); s2 = h.stage2Label.orEmpty(); s3 = h.stage3Label.orEmpty()
                reminderOn = h.reminderEnabled
                reminderMin = h.reminderMinutes
            }
            initialized = true
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            reminderOn = false
            Toast.makeText(context, "Allow notifications in Settings to get reminders", Toast.LENGTH_LONG).show()
        }
    }

    fun save() {
        if (name.isBlank()) {
            nameError = true; return
        }
        val finalTarget = customTarget.toIntOrNull()?.takeIf { it in 1..3650 } ?: target
        vm.saveHabit(habitId, { base ->
            base.copy(
                name = name.trim(),
                color = color,
                goalType = goal.name,
                targetDays = if (goal == GoalType.CHALLENGE) finalTarget else 0,
                personName = if (goal == GoalType.PERSON) person.trim().ifBlank { null } else null,
                reflectionPrompt = prompt.trim().ifBlank { null },
                stage1Label = s1.trim().ifBlank { null },
                stage2Label = s2.trim().ifBlank { null },
                stage3Label = s3.trim().ifBlank { null },
                reminderEnabled = reminderOn,
                reminderMinutes = reminderMin,
            )
        }, onDone)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "New habit" else "Edit habit") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (!isNew) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete habit")
                        }
                    }
                    TextButton(onClick = { save() }) { Text("SAVE") }
                }
            )
        }
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; nameError = false },
                label = { Text("Habit name") },
                placeholder = { Text("e.g. Read Balance Sheet") },
                isError = nameError,
                supportingText = { if (nameError) Text("Give your habit a name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // ---------------- Colour ----------------
            SectionLabel("Colour · ${colorName(color)}")
            HabitPalette.chunked(6).forEach { row ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    row.forEach { nc ->
                        val selected = nc.argb == color
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(nc.argb))
                                .then(
                                    if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickable { color = nc.argb },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) Icon(Icons.Filled.Check, contentDescription = nc.name, tint = Color.White)
                        }
                    }
                }
            }
            Text("Or pick any hue", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
            Slider(
                value = hue,
                onValueChange = {
                    hue = it
                    color = Color.hsv(it, 0.72f, 0.82f).toArgb()
                },
                valueRange = 0f..359f,
                colors = SliderDefaults.colors(
                    thumbColor = Color(color),
                    activeTrackColor = Color(color),
                    inactiveTrackColor = Color(color).copy(alpha = 0.25f)
                )
            )
            Text("Preview: tap stages and success chain", style = MaterialTheme.typography.labelMedium)
            Row(Modifier.fillMaxWidth()) {
                listOf(0, 1, 2, 3, 3, 3).forEachIndexed { i, st ->
                    ChainDay(
                        label = "${i + 1}",
                        stage = st,
                        color = Color(color),
                        chainLeft = st == 3 && i > 3,
                        chainRight = st == 3 && i < 5,
                        modifier = Modifier.weight(1f),
                        circleSize = 38.dp,
                    )
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 12.dp))

            // ---------------- Goal type ----------------
            SectionLabel("Goal type")
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(goal == GoalType.CONTINUOUS, { goal = GoalType.CONTINUOUS }, { Text("∞ Ongoing") })
                FilterChip(goal == GoalType.CHALLENGE, { goal = GoalType.CHALLENGE }, { Text("🎯 Fixed challenge") })
                FilterChip(goal == GoalType.PERSON, { goal = GoalType.PERSON }, { Text("👤 With a person") })
            }

            when (goal) {
                GoalType.CHALLENGE -> {
                    Spacer(Modifier.height(8.dp))
                    Text("Challenge length", style = MaterialTheme.typography.labelMedium)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TargetPresets.forEach { t ->
                            FilterChip(
                                selected = customTarget.isBlank() && target == t,
                                onClick = { target = t; customTarget = "" },
                                label = { Text("$t days") })
                        }
                    }
                    OutlinedTextField(
                        value = customTarget,
                        onValueChange = { v -> customTarget = v.filter { it.isDigit() }.take(4) },
                        label = { Text("Custom number of days") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                GoalType.PERSON -> {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = person,
                        onValueChange = { person = it },
                        label = { Text("Person's name") },
                        placeholder = { Text("e.g. Amma, Ravi, study partner") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (knownPersons.isNotEmpty()) {
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            knownPersons.forEach { p ->
                                FilterChip(person == p, { person = p }, { Text(p) })
                            }
                        }
                    }
                }

                GoalType.CONTINUOUS -> Unit
            }

            HorizontalDivider(Modifier.padding(vertical = 12.dp))

            // ---------------- Stage meanings ----------------
            SectionLabel("What each tap means (optional)")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(s1, { s1 = it }, Modifier.weight(1f), label = { Text("33%") }, placeholder = { Text("4 pages") }, singleLine = true)
                OutlinedTextField(s2, { s2 = it }, Modifier.weight(1f), label = { Text("66%") }, placeholder = { Text("8 pages") }, singleLine = true)
                OutlinedTextField(s3, { s3 = it }, Modifier.weight(1f), label = { Text("100%") }, placeholder = { Text("10 pages") }, singleLine = true)
            }

            // ---------------- Reflection ----------------
            SectionLabel("Daily check-in question (optional)")
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                placeholder = { Text("What key insight did you learn today?") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider(Modifier.padding(vertical = 12.dp))

            // ---------------- Reminder ----------------
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Smart daily reminder", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Adapts to your streak; skipped once today is complete.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = reminderOn, onCheckedChange = { on ->
                    reminderOn = on
                    if (on && Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                })
            }
            if (reminderOn) {
                TextButton(onClick = {
                    TimePickerDialog(context, { _, h, m -> reminderMin = h * 60 + m }, reminderMin / 60, reminderMin % 60, false).show()
                }) {
                    Text("Remind me at ${formatTime(reminderMin)}  (change)")
                }
            }

            Spacer(Modifier.height(20.dp))
            Button(onClick = { save() }, modifier = Modifier.fillMaxWidth()) {
                Text(if (isNew) "Create habit" else "Save changes")
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete \"$name\"?") },
            text = { Text("This permanently removes the habit and its whole history. It can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteHabit(habitId, onDeleted)
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}

private val TargetPresets = listOf(21, 25, 30, 40, 66, 90)

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 12.dp, bottom = 6.dp)
    )
}

fun formatTime(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    val h12 = if (h % 12 == 0) 12 else h % 12
    return "%d:%02d %s".format(h12, m, if (h < 12) "AM" else "PM")
}
