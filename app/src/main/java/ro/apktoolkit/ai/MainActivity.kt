
package ro.apktoolkit.ai

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipFile

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ToolkitScreen()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolkitScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var apk by remember { mutableStateOf<File?>(null) }
    var name by remember { mutableStateOf("Niciun APK selectat") }
    var status by remember { mutableStateOf("Selectează un APK.") }
    var files by remember { mutableStateOf<List<String>>(emptyList()) }
    var report by remember { mutableStateOf<ApkReport?>(null) }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                busy = true
                try {
                    val result = withContext(Dispatchers.IO) {
                        val folder = File(context.filesDir, "imports")
                        folder.mkdirs()

                        val file = File(folder, "selected.apk")

                        context.contentResolver.openInputStream(uri).use { input ->
                            requireNotNull(input)
                            FileOutputStream(file).use { output ->
                                input.copyTo(output)
                            }
                        }
                        file
                    }

                    apk = result
                    name = result.name
                    files = emptyList()
                    report = null
                    status = "APK importat: ${result.length()} bytes"

                } catch (e: Exception) {
                    status = "Eroare import: ${e.message}"
                } finally {
                    busy = false
                }
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("APK TOOLKIT") }
                )
            }
        ) { padding ->

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                item {
                    Text(
                        "ANALIZĂ APK",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text("Importă și analizează structura aplicațiilor.")
                }

                item {
                    Button(
                        onClick = {
                            picker.launch(
                                arrayOf(
                                    "application/vnd.android.package-archive",
                                    "application/octet-stream"
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy
                    ) {
                        Text("IMPORTĂ APK")
                    }

                    Text(name)
                }

                item {
                    Button(
                        onClick = {
                            val selected = apk ?: return@Button

                            scope.launch {
                                busy = true
                                report = null
                                files = emptyList()

                                try {
                                    val result = withContext(Dispatchers.IO) {
                                        ApkAnalyzer.analyze(
                                            selected,
                                            context.packageManager
                                        )
                                    }

                                    report = result
                                    status = "Analiză terminată cu succes."

                                } catch (e: Exception) {
                                    status = "Eroare analiză: ${e.message}"
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = apk != null && !busy
                    ) {
                        Text("ANALIZEAZĂ APK")
                    }
                }

                item {
                    Button(
                        onClick = {
                            val selected = apk ?: return@Button

                            scope.launch {
                                busy = true
                                try {
                                    val result = withContext(Dispatchers.IO) {
                                        val folder = File(
                                            context.filesDir,
                                            "extracted/${selected.nameWithoutExtension}"
                                        ).canonicalFile

                                        folder.mkdirs()

                                        ZipFile(selected).use { zip ->
                                            val entries = zip.entries()

                                            while (entries.hasMoreElements()) {
                                                val entry = entries.nextElement()
                                                val output = File(
                                                    folder,
                                                    entry.name
                                                ).canonicalFile

                                                require(
                                                    output.toPath().startsWith(
                                                        folder.toPath()
                                                    )
                                                ) {
                                                    "Intrare ZIP nesigură."
                                                }

                                                if (entry.isDirectory) {
                                                    output.mkdirs()
                                                } else {
                                                    output.parentFile?.mkdirs()

                                                    zip.getInputStream(entry).use { input ->
                                                        FileOutputStream(output).use {
                                                            input.copyTo(it)
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        folder
                                    }

                                    status = "Fișiere extrase în ${result.name}"

                                } catch (e: Exception) {
                                    status = "Eroare extragere: ${e.message}"
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = apk != null && !busy
                    ) {
                        Text("EXTRAGE FIȘIERELE")
                    }
                }

                item {
                    if (busy) {
                        CircularProgressIndicator()
                    }
                    Text(status)
                }

                report?.let { result ->
                    item {
                        HorizontalDivider()

                        Text(
                            "RAPORT APK",
                            style = MaterialTheme.typography.titleLarge
                        )

                        Text("Pachet: ${result.packageName}")
                        Text("Versiune: ${result.versionName}")
                        Text("Cod versiune: ${result.versionCode}")
                        Text("Număr fișiere: ${result.fileCount}")
                    }

                    item {
                        Text(
                            "PERMISIUNI (${result.permissions.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    items(result.permissions) { permission ->
                        Text("• $permission")
                    }

                    item {
                        Text(
                            "ACTIVITĂȚI (${result.activities.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    items(result.activities) { activity ->
                        Text("• $activity")
                    }

                    item {
                        Text(
                            "SERVICII (${result.services.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    items(result.services) { service ->
                        Text("• $service")
                    }

                    item {
                        Text(
                            "RECEPTOARE (${result.receivers.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    items(result.receivers) { receiver ->
                        Text("• $receiver")
                    }

                    item {
                        Text(
                            "PROVIDER-E (${result.providers.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    items(result.providers) { provider ->
                        Text("• $provider")
                    }

                    item {
                        Text(
                            "INDICII DETECTATE",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }

                    items(result.findings) { finding ->
                        Text("• $finding")
                    }
                }

                item {
                    HorizontalDivider()
                    Text(
                        "FIȘIERE APK (${files.size})",
                        style = MaterialTheme.typography.titleLarge
                    )
                }

                items(files) { file ->
                    Text(file, style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                }
            }
        }
    }
}
