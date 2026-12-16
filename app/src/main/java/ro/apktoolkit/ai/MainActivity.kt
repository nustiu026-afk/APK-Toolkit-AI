
package ro.apktoolkit.ai

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
                        "EDITOR APK",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text("Instrument local pentru APK-uri offline.")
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
                                try {
                                    files = withContext(Dispatchers.IO) {
                                        ZipFile(selected).use { zip ->
                                            val entries = zip.entries()
                                            buildList {
                                                while (entries.hasMoreElements()) {
                                                    add(entries.nextElement().name)
                                                }
                                            }
                                        }
                                    }

                                    status = "Analiză terminată: ${files.size} fișiere."

                                } catch (e: Exception) {
                                    status = "Eroare: ${e.message}"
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
                                    val destination = withContext(Dispatchers.IO) {
                                        val folder = File(
                                            context.filesDir,
                                            "extracted/${selected.nameWithoutExtension}"
                                        )
                                        folder.mkdirs()

                                        ZipFile(selected).use { zip ->
                                            val entries = zip.entries()

                                            while (entries.hasMoreElements()) {
                                                val entry = entries.nextElement()
                                                val output = File(folder, entry.name)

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

                                    status = "Fișiere extrase: ${destination.name}"

                                } catch (e: Exception) {
                                    status = "Extragere eșuată: ${e.message}"
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = apk != null && !busy
                    ) {
                        Text("EXTRAGE FIȘIERELE APK")
                    }
                }

                item {
                    if (busy) {
                        CircularProgressIndicator()
                    }
                    Text(status)
                }

                item {
                    Text(
                        "CONȚINUT APK (${files.size} fișiere)",
                        style = MaterialTheme.typography.titleLarge
                    )
                }

                items(files.size) { index ->
                    Text(
                        files[index],
                        style = MaterialTheme.typography.bodySmall
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}
