
package ro.apktoolkit.ai

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.util.zip.ZipFile

data class ApkReport(
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val activities: List<String>,
    val permissions: List<String>,
    val services: List<String>,
    val receivers: List<String>,
    val providers: List<String>,
    val fileCount: Int,
    val findings: List<String>
)

object ApkAnalyzer {

    fun analyze(
        apk: File,
        packageManager: PackageManager
    ): ApkReport {
        require(apk.exists() && apk.isFile) {
            "Fișierul APK nu există."
        }

        require(apk.length() > 0) {
            "Fișierul APK este gol."
        }

        val packageInfo = getPackageInfo(apk, packageManager)
            ?: throw IllegalArgumentException(
                "Android nu a putut citi manifestul APK-ului."
            )

        val appInfo = packageInfo.applicationInfo
            ?: throw IllegalArgumentException(
                "Informațiile aplicației lipsesc."
            )

        val activities = packageInfo.activities
            ?.map { it.name }
            ?.distinct()
            ?: emptyList()

        val permissions = packageInfo.requestedPermissions
            ?.toList()
            ?: emptyList()

        val services = packageInfo.services
            ?.map { it.name }
            ?.distinct()
            ?: emptyList()

        val receivers = packageInfo.receivers
            ?.map { it.name }
            ?.distinct()
            ?: emptyList()

        val providers = packageInfo.providers
            ?.map { it.name }
            ?.distinct()
            ?: emptyList()

        val entries = ZipFile(apk).use { zip ->
            val enumeration = zip.entries()
            val names = mutableListOf<String>()

            while (enumeration.hasMoreElements()) {
                names.add(enumeration.nextElement().name)
            }

            names
        }

        val findings = mutableListOf<String>()

        val searchableNames = entries.joinToString("\n")
            .lowercase()

        val indicators = mapOf(
            "Componente publicitare posibile" to listOf(
                "admob", "ads", "advertising",
                "unityads", "facebookads"
            ),
            "Componente de facturare posibile" to listOf(
                "billing", "inapp", "purchase",
                "iap", "playbilling"
            ),
            "Referințe LVL posibile" to listOf(
                "licensing", "licensechecker",
                "marketlicensing", "lvl"
            ),
            "Componente de analiză posibile" to listOf(
                "analytics", "firebase",
                "appsflyer", "adjust"
            )
        )

        for ((label, keywords) in indicators) {
            val matches = keywords.filter {
                searchableNames.contains(it)
            }

            if (matches.isNotEmpty()) {
                findings.add("$label: ${matches.joinToString()}")
            }
        }

        if (findings.isEmpty()) {
            findings.add(
                "Nu au fost găsite indicii în numele fișierelor."
            )
        }

        return ApkReport(
            packageName = packageInfo.packageName,
            versionName = packageInfo.versionName ?: "Necunoscută",
            versionCode = if (Build.VERSION.SDK_INT >= 28) {
                packageInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode.toLong()
            },
            activities = activities,
            permissions = permissions,
            services = services,
            receivers = receivers,
            providers = providers,
            fileCount = entries.size,
            findings = findings
        )
    }

    private fun getPackageInfo(
        apk: File,
        packageManager: PackageManager
    ): PackageInfo? {
        return if (Build.VERSION.SDK_INT >= 33) {
            packageManager.getPackageArchiveInfo(
                apk.absolutePath,
                PackageManager.PackageInfoFlags.of(
                    (
                        PackageManager.GET_ACTIVITIES or
                        PackageManager.GET_PERMISSIONS or
                        PackageManager.GET_SERVICES or
                        PackageManager.GET_RECEIVERS or
                        PackageManager.GET_PROVIDERS
                    ).toLong()
                )
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageArchiveInfo(
                apk.absolutePath,
                PackageManager.GET_ACTIVITIES or
                PackageManager.GET_PERMISSIONS or
                PackageManager.GET_SERVICES or
                PackageManager.GET_RECEIVERS or
                PackageManager.GET_PROVIDERS
            )
        }
    }
}
