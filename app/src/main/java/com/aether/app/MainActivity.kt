package com.aether.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Bundle
import android.os.StatFs
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val Void = Color(0xFF050A12)
private val Panel = Color(0xFF0B1724)
private val PanelAlt = Color(0xFF102338)
private val Cyan = Color(0xFF43D9F5)
private val Blue = Color(0xFF1976D2)
private val Amber = Color(0xFFFFC46B)
private val Muted = Color(0xFF8BA4B8)
private val White = Color(0xFFEAF7FF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = AetherDatabase(this)
        setContent { AetherApp(this, db) }
    }
}

@Composable
private fun AetherApp(context: Context, db: AetherDatabase) {
    var page by remember { mutableStateOf("CORE") }
    var missions by remember { mutableStateOf(db.missions()) }
    var notes by remember { mutableStateOf(db.notes()) }
    var missionDialog by remember { mutableStateOf(false) }
    var noteDialog by remember { mutableStateOf(false) }
    var aiSettings by remember { mutableStateOf(false) }
    val prefs = remember { context.getSharedPreferences("aether_config", Context.MODE_PRIVATE) }
    var endpoint by remember { mutableStateOf(prefs.getString("endpoint", "") ?: "") }
    var model by remember { mutableStateOf(prefs.getString("model", "") ?: "") }
    var apiKey by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("AETHER intelligence is standing by. Configure an optional provider to enable remote AI. Your offline modules are ready.") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val voiceResult = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) { prompt = spoken; page = "INTELLIGENCE" }
    }
    val voicePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchSpeech(context, voiceResult::launch)
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Void, surface = Panel, primary = Cyan, secondary = Amber,
        onBackground = White, onSurface = White, onPrimary = Void
    )) {
        Surface(Modifier.fillMaxSize(), color = Void) {
            Column(Modifier.fillMaxSize()) {
                Header()
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (page) {
                    "CORE" -> Dashboard(missions, notes,
                        onMissions = { page = "MISSIONS" },
                        onVault = { page = "VAULT" },
                        onAI = { page = "INTELLIGENCE" },
                        onVoice = { voicePermission.launch(Manifest.permission.RECORD_AUDIO) })
                    "MISSIONS" -> MissionsScreen(missions,
                        onAdd = { missionDialog = true },
                        onToggle = { item -> db.toggleMission(item.id, !item.done); missions = db.missions() },
                        onDelete = { item -> db.deleteMission(item.id); missions = db.missions() })
                    "VAULT" -> VaultScreen(notes,
                        onAdd = { noteDialog = true },
                        onDelete = { item -> db.deleteNote(item.id); notes = db.notes() })
                    "DEVICE" -> DeviceScreen(context)
                    else -> IntelligenceScreen(endpoint, model, prompt, answer, busy,
                        onPrompt = { prompt = it },
                        onSettings = { aiSettings = true },
                        onSend = {
                            if (endpoint.isBlank() || model.isBlank()) {
                                answer = "No AI provider is configured. Open AI SETTINGS and enter an HTTPS OpenAI-compatible endpoint and model. No paid service is selected automatically."
                            } else if (prompt.isNotBlank() && !busy) {
                                val question = prompt
                                busy = true
                                scope.launch {
                                    answer = try {
                                        withContext(Dispatchers.IO) { IntelligenceClient.chat(endpoint, model, apiKey, question) }
                                    } catch (e: Exception) {
                                        "Request failed: " + (e.message ?: "Unknown provider error")
                                    }
                                    busy = false
                                }
                            }
                        })
                }
                    }
                }
                BottomNav(page) { page = it }
            }
        }
    }

    if (missionDialog) {
        EntryDialog("NEW MISSION", "Mission title", "Objective or next action", "CREATE",
            onSave = { title, detail ->
                if (title.isNotBlank()) { db.addMission(title, detail); missions = db.missions() }
                missionDialog = false
            }, onDismiss = { missionDialog = false })
    }
    if (noteDialog) {
        EntryDialog("NEW VAULT ENTRY", "Title", "Save an idea, note or useful detail...", "SAVE",
            onSave = { title, body ->
                if (title.isNotBlank() && body.isNotBlank()) { db.addNote(title, body); notes = db.notes() }
                noteDialog = false
            }, onDismiss = { noteDialog = false })
    }
    if (aiSettings) {
        var e by remember { mutableStateOf(endpoint) }
        var m by remember { mutableStateOf(model) }
        var k by remember { mutableStateOf(apiKey) }
        AlertDialog(
            onDismissRequest = { aiSettings = false },
            containerColor = Panel,
            title = { Text("AI CONNECTION", color = Cyan, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Optional. Enter a trusted HTTPS OpenAI-compatible endpoint. Check the provider's costs and free-tier limits. Nothing is preconfigured.", color = Muted, fontSize = 12.sp)
                    OutlinedTextField(e, { e = it }, label = { Text("Base endpoint") }, placeholder = { Text("https://provider.example/v1") }, singleLine = true)
                    OutlinedTextField(m, { m = it }, label = { Text("Model ID") }, singleLine = true)
                    OutlinedTextField(k, { k = it }, label = { Text("API key, session only") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    endpoint = e.trim(); model = m.trim(); apiKey = k
                    prefs.edit().putString("endpoint", endpoint).putString("model", model).apply()
                    aiSettings = false
                }) { Text("SAVE", color = Cyan) }
            },
            dismissButton = { TextButton(onClick = { aiSettings = false }) { Text("CANCEL", color = Muted) } }
        )
    }
}

private fun launchSpeech(context: Context, launch: (Intent) -> Unit) {
    if (!SpeechRecognizer.isRecognitionAvailable(context)) return
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to AETHER")
    }
    runCatching { launch(intent) }
}

@Composable
private fun Header() {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("A E T H E R", color = White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 4.sp)
            Text("PERSONAL COMMAND SYSTEM  /  LOCAL CORE", color = Cyan, fontSize = 9.sp, letterSpacing = 1.sp)
        }
        Box(Modifier.size(9.dp).clip(CircleShape).background(Cyan))
        Spacer(Modifier.width(7.dp))
        Text("READY", color = Muted, fontSize = 9.sp)
    }
    HorizontalDivider(color = Cyan.copy(alpha = .20f))
}

@Composable
private fun Dashboard(missions: List<Mission>, notes: List<VaultNote>, onMissions: () -> Unit, onVault: () -> Unit, onAI: () -> Unit, onVoice: () -> Unit) {
    val finished = missions.count { it.done }
    val progress = if (missions.isEmpty()) 0f else finished.toFloat() / missions.size
    LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 15.dp), contentPadding = PaddingValues(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("SYSTEM OVERVIEW", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                Text("OFFLINE CAPABLE", color = Cyan, fontSize = 9.sp)
            }
        }
        item {
            HudCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Reactor(Modifier.size(145.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("AETHER CORE", color = Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("All local systems standing by.", color = White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(7.dp))
                        Text("MISSIONS  •  VAULT  •  DEVICE", color = Muted, fontSize = 9.sp)
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Metric("MISSIONS", missions.size.toString(), "$finished completed", Modifier.weight(1f))
                Metric("VAULT", notes.size.toString(), "saved entries", Modifier.weight(1f))
            }
        }
        item {
            HudCard {
                Text("MISSION PROGRESS", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(9.dp))
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape), color = Cyan, trackColor = PanelAlt)
                Spacer(Modifier.height(6.dp))
                Text("$finished of " + missions.size + " objectives complete", color = Muted, fontSize = 11.sp)
                Spacer(Modifier.height(9.dp))
                HudAction("OPEN MISSION CONTROL", onMissions)
            }
        }
        item {
            HudCard {
                Text("QUICK ACCESS", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(9.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickTile("INTELLIGENCE", Modifier.weight(1f), onAI)
                    QuickTile("KNOWLEDGE VAULT", Modifier.weight(1f), onVault)
                }
                Spacer(Modifier.height(8.dp))
                HudAction("VOICE INPUT  /  SPEAK TO AETHER", onVoice)
            }
        }
        item { Text("RECENT OBJECTIVES", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp) }
        if (missions.isEmpty()) item { EmptyHint("No active missions. Open Mission Control to create your first objective.") }
        items(missions.take(3), key = { it.id }) { item ->
            HudCard { Text((if (item.done) "✓  " else "○  ") + item.title, color = if (item.done) Muted else White, fontSize = 12.sp) }
        }
    }
}

@Composable
private fun Reactor(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "reactor")
    val rotation by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart), label = "spin")
    val pulse by transition.animateFloat(.88f, 1.04f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "pulse")
    Canvas(modifier) {
        val center = Offset(size.width / 2, size.height / 2)
        val radius = size.minDimension * .42f
        drawCircle(Cyan.copy(alpha = .07f), radius * 1.18f, center)
        drawCircle(Cyan.copy(alpha = .45f), radius, center, style = Stroke(2.dp.toPx()))
        drawCircle(Blue.copy(alpha = .9f), radius * .77f, center, style = Stroke(7.dp.toPx()))
        drawCircle(Cyan.copy(alpha = .8f), radius * .58f, center, style = Stroke(2.dp.toPx()))
        drawCircle(Cyan.copy(alpha = .12f), radius * .39f * pulse, center)
        drawArc(Cyan, rotation, 105f, false, Offset(center.x-radius*.9f, center.y-radius*.9f), Size(radius*1.8f, radius*1.8f), style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
        drawArc(Amber, rotation + 170f, 50f, false, Offset(center.x-radius*.70f, center.y-radius*.70f), Size(radius*1.4f, radius*1.4f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        for (i in 0 until 8) {
            val angle = Math.toRadians(rotation.toDouble() + i * 45.0)
            val inner = radius * .63f
            val outer = radius * .73f
            val start = Offset(center.x + kotlin.math.cos(angle).toFloat() * inner, center.y + kotlin.math.sin(angle).toFloat() * inner)
            val end = Offset(center.x + kotlin.math.cos(angle).toFloat() * outer, center.y + kotlin.math.sin(angle).toFloat() * outer)
            drawLine(Cyan, start, end, 3.dp.toPx(), cap = StrokeCap.Round)
        }
        drawCircle(White, radius * .12f, center)
    }
}

@Composable
private fun MissionsScreen(missions: List<Mission>, onAdd: () -> Unit, onToggle: (Mission) -> Unit, onDelete: (Mission) -> Unit) {
    Column(Modifier.fillMaxSize().padding(15.dp)) {
        PageTitle("MISSION CONTROL", "OBJECTIVES / EXECUTION / PROGRESS")
        HudAction("+  CREATE MISSION", onAdd)
        Spacer(Modifier.height(12.dp))
        if (missions.isEmpty()) EmptyHint("Your mission board is clear. Add an objective to begin.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(missions, key = { it.id }) { item ->
                HudCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(item.done, { onToggle(item) }, colors = CheckboxDefaults.colors(checkedColor = Cyan, uncheckedColor = Muted))
                        Column(Modifier.weight(1f)) {
                            Text(item.title, color = if (item.done) Muted else White, fontWeight = FontWeight.SemiBold)
                            if (item.detail.isNotBlank()) Text(item.detail, color = Muted, fontSize = 12.sp)
                        }
                        TextButton(onClick = { onDelete(item) }) { Text("REMOVE", color = Amber, fontSize = 9.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultScreen(notes: List<VaultNote>, onAdd: () -> Unit, onDelete: (VaultNote) -> Unit) {
    Column(Modifier.fillMaxSize().padding(15.dp)) {
        PageTitle("KNOWLEDGE VAULT", "LOCAL NOTES / PRIVATE STORAGE")
        HudAction("+  SAVE KNOWLEDGE", onAdd)
        Spacer(Modifier.height(12.dp))
        if (notes.isEmpty()) EmptyHint("Nothing stored yet. Save ideas, references and useful notes here.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(notes, key = { it.id }) { note ->
                HudCard {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text(note.title, color = Cyan, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(5.dp))
                            Text(note.body, color = White, fontSize = 13.sp)
                        }
                        TextButton(onClick = { onDelete(note) }) { Text("DELETE", color = Amber, fontSize = 9.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceScreen(context: Context) {
    val battery = remember {
        val manager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
    }
    val storage = remember {
        runCatching {
            val stat = StatFs(context.filesDir.absolutePath)
            val free = stat.availableBytes / (1024.0 * 1024 * 1024)
            val total = stat.totalBytes / (1024.0 * 1024 * 1024)
            String.format(Locale.US, "%.1f GB free / %.1f GB", free, total)
        }.getOrDefault("Unavailable")
    }
    Column(Modifier.fillMaxSize().padding(15.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        PageTitle("DEVICE CORE", "LOCAL DEVICE SNAPSHOT")
        Metric("BATTERY", "$battery%", "Android battery reading", Modifier.fillMaxWidth())
        Metric("APP STORAGE VOLUME", storage, "Storage volume visible to this app", Modifier.fillMaxWidth())
        HudCard {
            Text("PRIVACY STATUS", color = Cyan, fontWeight = FontWeight.Bold)
            Text("Mission and Vault data are stored locally in the app database. They are not uploaded. AI requests are only sent after you configure a provider and press Send.", color = Muted, fontSize = 12.sp)
        }
        HudCard {
            Text("DIAGNOSTIC SCOPE", color = Cyan, fontWeight = FontWeight.Bold)
            Text("These are basic Android API readings, not a full hardware, network-speed or battery-health diagnostic.", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun IntelligenceScreen(endpoint: String, model: String, prompt: String, answer: String, busy: Boolean,
                               onPrompt: (String) -> Unit, onSettings: () -> Unit, onSend: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PageTitle("INTELLIGENCE", "OPTIONAL REMOTE AI / USER CONTROLLED")
        HudCard {
            Text(if (endpoint.isBlank() || model.isBlank()) "LOCAL CORE / NO AI PROVIDER" else "PROVIDER CONFIGURED  /  $model", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(7.dp))
            Text(answer, color = White, fontSize = 13.sp)
            if (busy) { Spacer(Modifier.height(8.dp)); LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Cyan) }
        }
        OutlinedTextField(prompt, onPrompt, modifier = Modifier.fillMaxWidth(), label = { Text("Message AETHER") }, minLines = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onSend, enabled = !busy && prompt.isNotBlank(), modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Void)) { Text(if (busy) "WORKING..." else "SEND") }
            OutlinedButton(onClick = onSettings) { Text("AI SETTINGS", color = Cyan) }
        }
        Text("AETHER has no bundled hosted model. Connect a provider you trust. Provider fees, quotas and data rules apply.", color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun EntryDialog(title: String, titleHint: String, bodyHint: String, action: String,
                        onSave: (String, String) -> Unit, onDismiss: () -> Unit) {
    var heading by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text(title, color = Cyan, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(heading, { heading = it }, label = { Text(titleHint) }, singleLine = true)
                OutlinedTextField(body, { body = it }, label = { Text(bodyHint) }, minLines = 3)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(heading, body) }) { Text(action, color = Cyan) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL", color = Muted) } }
    )
}

@Composable
private fun BottomNav(current: String, onSelect: (String) -> Unit) {
    val tabs = listOf("CORE", "MISSIONS", "VAULT", "DEVICE", "INTEL")
    Row(Modifier.fillMaxWidth().background(Panel).padding(horizontal = 5.dp, vertical = 7.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        tabs.forEach { tab ->
            val target = if (tab == "INTEL") "INTELLIGENCE" else tab
            Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { onSelect(target) }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(when (tab) { "CORE" -> "⌂"; "MISSIONS" -> "◎"; "VAULT" -> "▤"; "DEVICE" -> "◈"; else -> "✧" },
                    color = if (current == target) Cyan else Muted, fontSize = 17.sp)
                Text(tab, color = if (current == target) Cyan else Muted, fontSize = 8.sp, letterSpacing = .5.sp)
            }
        }
    }
}

@Composable
private fun PageTitle(title: String, subtitle: String) {
    Column(Modifier.padding(bottom = 8.dp)) {
        Text(title, color = White, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, letterSpacing = 1.4.sp)
        Text(subtitle, color = Cyan, fontSize = 9.sp, letterSpacing = 1.sp)
    }
}

@Composable
private fun HudCard(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Panel)
        .border(1.dp, Cyan.copy(alpha = .18f), RoundedCornerShape(15.dp)).padding(13.dp), content = content)
}

@Composable
private fun Metric(title: String, value: String, caption: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Panel)
        .border(1.dp, Cyan.copy(alpha = .16f), RoundedCornerShape(14.dp)).padding(13.dp)) {
        Text(title, color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
        Spacer(Modifier.height(6.dp))
        Text(value, color = Cyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(caption, color = Muted, fontSize = 9.sp)
    }
}

@Composable
private fun HudAction(label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth(),
        border = androidx.compose.foundation.BorderStroke(1.dp, Cyan.copy(alpha = .5f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Cyan)) {
        Text(label, fontSize = 10.sp, letterSpacing = 1.sp)
    }
}

@Composable
private fun QuickTile(label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(9.dp)).background(PanelAlt).clickable { onClick() }.padding(vertical = 15.dp),
        contentAlignment = Alignment.Center) {
        Text(label, color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EmptyHint(message: String) {
    HudCard { Text(message, color = Muted, fontSize = 12.sp) }
}
