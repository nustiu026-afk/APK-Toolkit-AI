package ro.apktoolkit.ai

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import java.io.File
import java.io.FileOutputStream

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ToolkitScreen() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolkitScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectedName by remember { mutableStateOf("Niciun APK selectat") }
    var status by remember { mutableStateOf("Pregătit. Selectează un APK pentru analiză.") }
    var savedPath by remember { mutableStateOf("") }
    var chat by remember { mutableStateOf("") }
    val logs = remember { mutableStateListOf("APK Toolkit AI pornit.") }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val name = queryDisplayName(context, uri) ?: "aplicatie.apk"
                val target = File(context.filesDir, "imports").apply { mkdirs() }
                val out = File(target, name.substringAfterLast('/'))
                context.contentResolver.openInputStream(uri).use { input ->
                    requireNotNull(input) { "Nu pot citi fișierul selectat." }
                    FileOutputStream(out).use { output -> input.copyTo(output) }
                }
                selectedName = name
                savedPath = out.absolutePath
                status = "APK importat în spațiul privat al aplicației."
                logs.add("Import reușit: $name (${out.length()} bytes)")
            } catch (e: Exception) {
                status = "Eroare la import: ${e.message}"
                logs.add(status)
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("APK TOOLKIT AI", fontWeight = FontWeight.Bold)
                            Text("Android • proiect starter 0.1.0", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Centrul de lucru", style = MaterialTheme.typography.titleLarge)
                            Text("Importă un APK, păstrează o copie și pregătește analiza locală.")
                            Button(onClick = { picker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream")) },
                                modifier = Modifier.fillMaxWidth()) {
                                Text("Selectează APK din telefon")
                            }
                            Text(selectedName, fontWeight = FontWeight.SemiBold)
                            if (savedPath.isNotBlank()) Text("Copie internă: ${File(savedPath).length()} bytes", style = MaterialTheme.typography.bodySmall)
                            Text(status, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item {
                    Text("Module", style = MaterialTheme.typography.titleLarge)
                }
                items(listOf(
                    "APK Manager" to "Import și organizare APK-uri",
                    "JADX / Apktool" to "Pregătire pentru decompilare și reconstruire",
                    "Security Scanner" to "Analiză statică și verificări de permisiuni",
                    "Mod Lab" to "Teste locale pentru aplicații proprii sau autorizate",
                    "APK Builder" to "Compilare și semnare prin pipeline cloud",
                    "AI Assistant" to "Asistent pentru planificare și depanare"
                )) { module ->
                    Card {
                        Column(Modifier.padding(14.dp)) {
                            Text(module.first, fontWeight = FontWeight.Bold)
                            Text(module.second, style = MaterialTheme.typography.bodySmall)
                            Text("Modul în dezvoltare", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                item {
                    Card {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Asistent AI", style = MaterialTheme.typography.titleLarge)
                            OutlinedTextField(
                                value = chat, onValueChange = { chat = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Descrie ce vrei să construiești sau să analizezi") }
                            )
                            Button(onClick = {
                                if (chat.isNotBlank()) {
                                    logs.add("Comandă înregistrată pentru planificare: $chat")
                                    status = "Comanda a fost salvată local. Conectarea AI/cloud urmează să fie configurată."
                                    chat = ""
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text("Trimite comanda") }
                        }
                    }
                }
                item {
                    Card {
                        Column(Modifier.padding(16.dp)) {
                            Text("Jurnal", style = MaterialTheme.typography.titleLarge)
                            logs.takeLast(8).forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
                item {
                    Text(
                        "Siguranță: instrumentul este pentru aplicații proprii sau testate cu permisiune. Nu falsifică achiziții, licențe, monede pe server și nu ocolește anti-cheat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (index >= 0) return cursor.getString(index)
            }
        }
    return null
}
