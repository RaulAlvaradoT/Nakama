package com.raulalvarado.nakama.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.raulalvarado.nakama.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val versionName: String,
    val tagName: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String,
    val sizeBytes: Long,
    val sha256: String,
    val releaseUrl: String,
)

@Serializable
private data class GitHubRelease(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GitHubAsset> = emptyList(),
)

@Serializable
private data class GitHubAsset(
    val name: String = "",
    @SerialName("browser_download_url") val downloadUrl: String = "",
    val size: Long = 0,
    val digest: String? = null,
)

class UpdateRepository(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(300, TimeUnit.SECONDS)
        .build()

    private val updatesDir = File(context.filesDir, "updates")
    private val latestReleaseUrl =
        "https://api.github.com/repos/RaulAlvaradoT/Nakama/releases/latest"

    suspend fun checkLatest(): UpdateInfo? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(latestReleaseUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Nakama-Android")
            .build()
        client.newCall(request).execute().use { response ->
            if (response.code == 404) return@withContext null
            if (!response.isSuccessful) error("GitHub respondió ${response.code}")
            val body = response.body?.string().orEmpty()
            val release = ApiClient.json.decodeFromString(GitHubRelease.serializer(), body)
            val versionName = release.tagName.trim().removePrefix("v").removePrefix("V")
            if (compareVersionNames(versionName, BuildConfig.VERSION_NAME) <= 0) {
                return@withContext null
            }
            val apk = release.assets.firstOrNull { asset ->
                asset.name.endsWith(".apk", ignoreCase = true) && asset.downloadUrl.isNotBlank()
            } ?: error("La última release no incluye un APK")
            val rawDigest = apk.digest?.trim()
            val sha256 = rawDigest
                ?.takeIf { it.startsWith("sha256:", ignoreCase = true) }
                ?.substring(7)
                ?.lowercase()
                ?.takeIf { it.length == 64 }
                ?: error("La release no incluye la verificación SHA-256 del APK")
            UpdateInfo(
                versionName = versionName,
                tagName = release.tagName,
                notes = release.body.trim(),
                apkUrl = apk.downloadUrl,
                apkName = apk.name,
                sizeBytes = apk.size,
                sha256 = sha256,
                releaseUrl = release.htmlUrl,
            )
        }
    }

    suspend fun downloadApk(info: UpdateInfo, onProgress: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            updatesDir.mkdirs()
            updatesDir.listFiles()?.forEach { it.delete() }
            val target = File(updatesDir, "Nakama-${info.versionName}.apk")
            val partial = File(updatesDir, "${target.name}.part")
            val request = Request.Builder()
                .url(info.apkUrl)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "Nakama-Android")
                .build()
            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) error("Descarga HTTP ${response.code}")
                    val body = response.body ?: error("Respuesta vacía")
                    val total = body.contentLength().takeIf { it > 0 } ?: info.sizeBytes
                    var downloaded = 0L
                    var lastPercent = -1
                    body.byteStream().use { input ->
                        partial.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                if (total > 0) {
                                    val percent = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                                    if (percent != lastPercent) {
                                        lastPercent = percent
                                        onProgress(percent / 100f)
                                    }
                                }
                            }
                        }
                    }
                }
                if (info.sizeBytes > 0 && partial.length() != info.sizeBytes) {
                    error("El APK descargado está incompleto")
                }
                if (!sha256(partial).equals(info.sha256, ignoreCase = true)) {
                    error("El APK descargado no coincide con la verificación SHA-256")
                }
                validateApk(partial)
                if (target.exists()) target.delete()
                if (!partial.renameTo(target)) error("No se pudo guardar el APK")
                target
            } catch (error: Throwable) {
                partial.delete()
                throw error
            }
        }

    fun canInstallPackages(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        val packageUri = Uri.parse("package:${context.packageName}")
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, packageUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
            .recoverCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SECURITY_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
    }

    fun installApk(file: File) {
        if (!canInstallPackages()) {
            openInstallPermissionSettings()
            error("Activa la instalación de apps desconocidas para Nakama y vuelve a intentarlo")
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            clipData = ClipData.newRawUri("apk", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
            .onFailure { error("No se pudo abrir el instalador: ${it.message}") }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { byte ->
            (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
        }
    }

    private fun validateApk(file: File) {
        val archive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageArchiveInfo(
                file.absolutePath,
                PackageManager.PackageInfoFlags.of(0),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
        } ?: error("El archivo descargado no es un APK válido")
        if (archive.packageName != context.packageName) {
            error("El APK no corresponde a Nakama")
        }
        if (archive.longVersionCode <= BuildConfig.VERSION_CODE) {
            error("El APK no es más reciente que la versión instalada")
        }
    }
}

internal fun compareVersionNames(a: String, b: String): Int {
    fun parts(value: String) = value.trim()
        .removePrefix("v")
        .removePrefix("V")
        .substringBefore('-')
        .split('.')
        .mapNotNull { it.toIntOrNull() }

    val left = parts(a)
    val right = parts(b)
    val size = maxOf(left.size, right.size)
    for (index in 0 until size) {
        val difference = (left.getOrNull(index) ?: 0) - (right.getOrNull(index) ?: 0)
        if (difference != 0) return difference
    }
    return 0
}
