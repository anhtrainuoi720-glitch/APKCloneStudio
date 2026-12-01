package com.vy.apkclone

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

class ApkAnalyzer(private val context: Context) {

    companion object {
        const val MAX_ENTRIES = 3000
    }

    @Suppress("DEPRECATION")
    fun analyze(file: File): ApkModels {

        require(file.exists() && file.isFile) { "Không tìm thấy tệp APK" }
        require(file.length() > 0) { "Tệp APK trống" }

        val flags =
            PackageManager.GET_ACTIVITIES or
                PackageManager.GET_SERVICES or
                PackageManager.GET_RECEIVERS or
                PackageManager.GET_PROVIDERS or
                PackageManager.GET_PERMISSIONS or
                PackageManager.GET_SIGNING_CERTIFICATES

        val pm = context.packageManager
        val path = file.absolutePath

        val parsed: PackageInfo? =
            if (Build.VERSION.SDK_INT >= 33) {
                pm.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageArchiveInfo(path, flags)
            }

        val info = parsed ?: throw IllegalArgumentException("APK không hợp lệ hoặc không đọc được")

        val appInfo = info.applicationInfo
            ?: throw IllegalArgumentException("Không đọc được thông tin ứng dụng")

        // Bắt buộc để PackageManager nạp được nhãn/biểu tượng từ tệp APK nằm ngoài hệ thống.
        appInfo.sourceDir = path
        appInfo.publicSourceDir = path

        val appName = pm.getApplicationLabel(appInfo).toString()

        val (entries, total) = readZipEntries(file)

        return ApkModels(
            appName = appName,
            packageName = info.packageName,
            versionName = info.versionName ?: "Unknown",
            versionCode = info.longVersionCode,
            fileSize = file.length(),
            sha256 = calculateSha256(file),
            permissions = info.requestedPermissions?.toList() ?: emptyList(),
            activities = info.activities?.map { it.name } ?: emptyList(),
            services = info.services?.map { it.name } ?: emptyList(),
            receivers = info.receivers?.map { it.name } ?: emptyList(),
            providers = info.providers?.map { it.name } ?: emptyList(),
            certificates = readCertificates(info),
            files = entries,
            totalEntries = total
        )
    }

    private fun calculateSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun readCertificates(info: PackageInfo): List<String> {
        val signingInfo = info.signingInfo ?: return emptyList()

        val signatures =
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }

        return signatures?.map { digestCertificate(it.toByteArray()) } ?: emptyList()
    }

    private fun digestCertificate(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02X".format(it) }
    }

    private fun readZipEntries(file: File): Pair<List<String>, Int> {
        val result = ArrayList<String>()
        var total = 0

        ZipFile(file).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                total++
                if (result.size < MAX_ENTRIES) result.add(entry.name)
            }
        }

        return Pair(result, total)
    }
}
