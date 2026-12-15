
package ro.apktoolkit.ai

import android.net.Uri
import android.os.Bundle
import android.content.Context
import android.content.pm.PackageManager
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipFile
import org.json.JSONObject

private const val AI_SERVER_URL =
    "https://script.google.com/macros/s/AKfycbyNcxayeEX1JRbrv5Q6l3lol05BEe_-ZaWp5uPh0AAUV-pUwqLJu3IShNCWt86mCT49/exec"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ToolkitScreen() }
    }
}

data class ApkReport(
    val packageName: String,
    val version: String,
    val appName: String,
    val size: String,
    val sha256: String,
    val permissions: List<String>,
    val dexFiles: List<String>,
    val nativeLibraries: List<String>,
    val otherFiles: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolkitScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedName by remember { mutableStateOf("Niciun APK selectat") }
    var savedPath by remember { mutableStateOf("") }
    var command by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Selectează un APK pentru analiză.") }
    var report by remember { mutableStateOf<ApkReport?>(null) }
    var aiAnswer by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    val logs = remember {
        mutableStateListOf("APK Toolkit AI pornit.")
    }

    fun analyze() {
        if (savedPath.isBlank()) {
            status = "Selectează mai întâi un APK."
            logs.add(status)
            return
        }

        scope.launch {
            busy = true
            status = "Analizez APK-ul..."
            try {
                val result = withContext(Dispatchers.IO) {
                    analyzeApk(context, savedPath)
                }
                report = result
                status = "Analiză terminată cu succes."
                logs.add("Analiză finalizată: ${result.packageName}")
            } catch (e: Exception) {
                status = "Eroare: ${e.message}"
                logs.add(status)
            } finally {
                busy = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    busy = true
                    val name = queryDisplayName(context, uri) ?: "aplicatie.apk"
                    val file = withContext(Dispatchers.IO) {
                        val folder = File(context.filesDir, "imports")
                        folder.mkdirs()
                        val target = File(
                            folder,
                            "imported_${System.currentTimeMillis()}.apk"
                        )
                        context.contentResolver.openInputStream(uri).use { input ->
                            requireNotNull(input) { "Nu pot citi fișierul." }
                            FileOutputStream(target).use { output ->
                                input.copyTo(output)
                            }
                        }
                        target
                    }

                    selectedName = name
                    savedPath = file.absolutePath
                    report = null
                    status = "APK importat. Apasă Analizează APK."
                    logs.add("Import reușit: $name (${file.length()} bytes)")
                } catch (e: Exception) {
                    status = "Import eșuat: ${e.message}"
                    logs.add(status)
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
                    title = {
                        Column {
                            Text("APK TOOLKIT AI", fontWeight = FontWeight.Bold)
                            Text("Analiză APK • versiunea 0.3")
                        }
                    }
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
                    Card {
                        Column(
                            Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("APK Manager", style = MaterialTheme.typography.titleLarge)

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
                                Text("Selectează APK din telefon")
                            }

                            Text(selectedName, fontWeight = FontWeight.Bold)

                            Button(
                                onClick = { analyze() },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = savedPath.isNotBlank() && !busy
                            ) {
                                Text("ANALIZEAZĂ APK")
                            }

                            if (busy) {
                                CircularProgressIndicator()
                            }

                            Text(status)
                        }
                    }
                }

                item {
                    Text("Raport de analiză", style = MaterialTheme.typography.titleLarge)
                }

                if (report != null) {
                    val r = report!!

                    item {
                        Card {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Text("Informații aplicație", fontWeight = FontWeight.Bold)
                                Text("Nume: ${r.appName}")
                                Text("Pachet: ${r.packageName}")
                                Text("Versiune: ${r.version}")
                                Text("Dimensiune: ${r.size}")
                                Text("SHA-256:")
                                SelectionText(r.sha256)
                            }
                        }
                    }

                    item {
                        Card {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "Permisiuni (${r.permissions.size})",
                                    fontWeight = FontWeight.Bold
                                )
                                if (r.permissions.isEmpty()) {
                                    Text("Nu au fost găsite permisiuni.")
                                }
                                r.permissions.forEach { Text("• $it") }
                            }
                        }
                    }

                    item {
                        Card {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Structura APK", fontWeight = FontWeight.Bold)
                                Text("Fișiere DEX: ${r.dexFiles.size}")
                                r.dexFiles.forEach { Text("• $it") }
                                Text("Biblioteci native: ${r.nativeLibraries.size}")
                                r.nativeLibraries.forEach { Text("• $it") }
                                Text("Alte fișiere: ${r.otherFiles}")
                            }
                        }
                    }
                }

                item {
                    Card {
                        Column(
                            Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Asistent AI Gemini", style = MaterialTheme.typography.titleLarge)

                            OutlinedTextField(
                                value = command,
                                onValueChange = { command = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Scrie o comandă în română") }
                            )

                            Button(
                                onClick = {
                                    val userCommand = command.trim()
                                    if (userCommand.isBlank()) return@Button

                                    command = ""
                                    aiAnswer = ""
                                    logs.add("Comandă trimisă către Gemini.")

                                    scope.launch {
                                        busy = true
                                        status = "Conectare la Gemini..."
                                        try {
                                            val answer = withContext(Dispatchers.IO) {
                                                askAiServer(userCommand)
                                            }
                                            aiAnswer = answer
                                            status = "Gemini a răspuns."
                                            logs.add("Răspuns Gemini primit.")
                                        } catch (e: Exception) {
                                            status = "Eroare AI: ${e.message}"
                                            logs.add(status)
                                        } finally {
                                            busy = false
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !busy
                            ) {
                                Text("EXECUTĂ COMANDA")
                            }

                            if (aiAnswer.isNotBlank()) {
                                Text("Răspuns Gemini", fontWeight = FontWeight.Bold)
                                Card {
                                    Text(
                                        aiAnswer,
                                        modifier = Modifier.padding(12.dp),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }

                            Text(
                                "Asistentul trimite comenzile către serverul Gemini. " +
                                    "Analiza APK se rulează separat din APK Manager.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                item {
                    Card {
                        Column(Modifier.padding(16.dp)) {
                            Text("Jurnal", style = MaterialTheme.typography.titleLarge)
                            logs.takeLast(15).forEach {
                                Text("• $it", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                item {
                    Text(
                        "Instrument pentru analiza aplicațiilor proprii sau autorizate.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectionText(value: String) {
    Text(value, style = MaterialTheme.typography.bodySmall)
}

private fun askAiServer(command: String): String {
    var currentUrl = URL(AI_SERVER_URL)
    var method = "POST"

    repeat(5) {
        val connection = currentUrl.openConnection() as HttpURLConnection

        try {
            connection.requestMethod = method
            connection.connectTimeout = 20000
            connection.readTimeout = 90000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/json")

            if (method == "POST") {
                connection.doOutput = true
                connection.setRequestProperty(
                    "Content-Type",
                    "application/json; charset=utf-8"
                )

                val payload = JSONObject()
                    .put("command", command)
                    .toString()

                connection.outputStream.use { output ->
                    output.write(payload.toByteArray(Charsets.UTF_8))
                }
            }

            val code = connection.responseCode

            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                    ?: throw IOException("Serverul a redirecționat fără adresă.")
                currentUrl = URL(currentUrl, location)
                method = "GET"
                return@repeat
            }

            val stream = if (code in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val responseText = stream?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()

            if (code !in 200..299) {
                throw IOException("Server HTTP $code: $responseText")
            }

            val json = JSONObject(responseText)

            if (!json.optBoolean("success", false)) {
                throw IOException(
                    json.optString("error", "Serverul AI a returnat o eroare.")
                )
            }

            return json.optString("answer")
                .takeIf { it.isNotBlank() }
                ?: throw IOException("Gemini nu a trimis un răspuns.")
        } finally {
            connection.disconnect()
        }
    }

    throw IOException("Prea multe redirecționări sau răspuns invalid.")
}

private fun analyzeApk(context: Context, path: String): ApkReport {
    val file = File(path)
    require(file.exists() && file.length() > 0) {
        "Fișier APK invalid sau gol."
    }

    val packageInfo = context.packageManager.getPackageArchiveInfo(
        path,
        PackageManager.GET_PERMISSIONS
    ) ?: throw IllegalArgumentException("Nu pot citi manifestul APK.")

    val appInfo = packageInfo.applicationInfo
    appInfo?.sourceDir = path
    appInfo?.publicSourceDir = path

    val appName = appInfo?.loadLabel(context.packageManager)?.toString()
        ?: packageInfo.packageName

    val permissions = packageInfo.requestedPermissions
        ?.toList()
        ?: emptyList()

    val dex = mutableListOf<String>()
    val native = mutableListOf<String>()
    var other = 0

    ZipFile(file).use { zip ->
        val entries = zip.entries()
        while (entries.hasMoreElements()) {
            val name = entries.nextElement().name
            when {
                name.matches(Regex("classes(\\d*)\\.dex")) -> dex.add(name)
                name.startsWith("lib/") && name.endsWith(".so") -> native.add(name)
                else -> other++
            }
        }
    }

    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            digest.update(buffer, 0, count)
        }
    }

    val hash = digest.digest().joinToString("") {
        "%02x".format(it)
    }

    return ApkReport(
        packageName = packageInfo.packageName,
        version = packageInfo.versionName ?: "Necunoscută",
        appName = appName,
        size = "%.2f MB".format(file.length() / 1024.0 / 1024.0),
        sha256 = hash,
        permissions = permissions,
        dexFiles = dex,
        nativeLibraries = native,
        otherFiles = other
    )
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null
    )?.use { cursor ->
        if (cursor.moveToFirst()) {
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) return cursor.getString(index)
        }
    }
    return null
}
