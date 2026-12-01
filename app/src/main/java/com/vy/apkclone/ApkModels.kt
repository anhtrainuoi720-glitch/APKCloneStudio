package com.vy.apkclone

/** Kết quả phân tích một tệp APK. */
data class ApkModels(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val fileSize: Long,
    val sha256: String,
    val permissions: List<String>,
    val activities: List<String>,
    val services: List<String>,
    val receivers: List<String>,
    val providers: List<String>,
    val certificates: List<String>,
    /** Tối đa [ApkAnalyzer.MAX_ENTRIES] tên tệp đầu tiên trong APK. */
    val files: List<String>,
    /** Tổng số mục trong APK (có thể lớn hơn files.size). */
    val totalEntries: Int
)
