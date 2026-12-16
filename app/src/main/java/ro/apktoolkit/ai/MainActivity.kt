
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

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
    var extractedFolder by remember { mutableStateOf<File?>(null) }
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
                            requireNotNull(input) {
                                "Nu s-a putut deschide APK-ul."
                            }
                            FileOutputStream(file).use { output ->
                                input.copyTo(output)
                            }
                        }

                        require(file.length() > 0) {
                            "Fișierul importat este gol."
                        }

                        file
                    }

                    apk = result
                    name = result.name
                    files = emptyList()
                    extractedFolder = null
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

    val exportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        val folder = extractedFolder

        if (uri != null && folder != null) {
            scope.launch {
                busy = true
                try {
                    val count = withContext(Dispatchers.IO) {
                        require(folder.exists() && folder.isDirectory) {
                            "Folderul extras nu mai există."
                        }

                        val output = context.contentResolver.openOutputStream(uri)
                        requireNotNull(output) {
                            "Nu s-a putut crea arhiva ZIP."
                        }

                        var written = 0

                        output.use { stream ->
                            ZipOutputStream(stream).use { zip ->
                                folder.walkTopDown()
                                    .filter { it.isFile }
                                    .forEach { file ->
                                        val relative = folder.toPath()
                                            .relativize(file.toPath())
                                            .toString()
                                            .replace(File.separatorChar, '/')

                                        require(
                                            relative.isNotBlank() &&
                                            !relative.startsWith("/")
                                        ) {
                                            "Cale de fișier invalidă."
                                        }

                                        zip.putNextEntry(
                                            java.util.zip.ZipEntry(relative)
                                        )

                                        file.inputStream().use { input ->
                                            input.copyTo(zip)
                                        }

                                        zip.closeEntry()
                                        written++
                                    }
                            }
                        }

                        written
                    }

                    status = "Export reușit: $count fișiere în arhiva ZIP."

                } catch (e: Exception) {
                    status = "Eroare export: ${e.message}"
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
                                    "application/octet-stream",
                                    "*/*"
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

                                        if (folder.exists()) {
                                            folder.deleteRecursively()
                                        }

                                        require(folder.mkdirs()) {
                                            "Nu s-a putut crea folderul de extragere."
                                        }

                                        val extracted = mutableListOf<String>()

                                        try {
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
                                                        "Intrare ZIP nesigură: ${entry.name}"
                                                    }

                                                    if (entry.isDirectory) {
                                                        output.mkdirs()
                                                    } else {
                                                        output.parentFile?.mkdirs()

                                                        zip.getInputStream(entry).use { input ->
                                                            FileOutputStream(output).use { out ->
                                                                input.copyTo(out)
                                                            }
                                                        }

                                                        extracted.add(entry.name)
                                                    }
                                                }
                                            }
                                        } catch (e: Exception) {
                                            folder.deleteRecursively()
                                            throw e
                                        }

                                        folder to extracted.sorted()
                                    }

                                    extractedFolder = result.first
                                    files = result.second

                                    status = "Extrase ${files.size} fișiere cu succes."

                                } catch (e: Exception) {
                                    files = emptyList()
                                    extractedFolder = null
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
                    Button(
                        onClick = {
                            exportPicker.launch(
                                "${name.substringBeforeLast(".")}_extracted.zip"
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = extractedFolder != null &&
                            files.isNotEmpty() &&
                            !busy
                    ) {
                        Text("EXPORTĂ FIȘIERELE ZIP")
                    }
                }

                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Text(status)
                    }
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
                    Text(
                        file,
                        style = MaterialTheme.typography.bodySmall
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}
