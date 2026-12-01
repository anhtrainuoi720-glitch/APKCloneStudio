package com.vy.apkclone

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.IOException

class MainActivity : Activity() {

    private data class AppEntry(
        val label: String,
        val packageName: String,
        val icon: Drawable
    )

    private companion object {
        const val REQ_PICK_APK = 1001
        const val REQ_PROVISION = 1002
        const val MAX_FILE_LINES = 300
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    }

    private val cBackground = Color.rgb(12, 16, 27)
    private val cPanel = Color.rgb(26, 33, 49)
    private val cAccent = Color.rgb(105, 132, 255)
    private val cPrimary = Color.WHITE
    private val cSecondary = Color.rgb(165, 177, 199)
    private val cOk = Color.rgb(98, 214, 150)
    private val cWarn = Color.rgb(255, 193, 99)

    private val analyzer by lazy { ApkAnalyzer(this) }
    private lateinit var profile: WorkProfileManager

    private lateinit var clonerBox: LinearLayout
    private lateinit var appListBox: LinearLayout
    private lateinit var rowsBox: LinearLayout
    private lateinit var statusView: TextView
    private lateinit var resultView: TextView

    private var apps: List<AppEntry> = emptyList()
    private var appsLoading = false
    private var query = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        profile = WorkProfileManager(this)

        buildInterface()

        // Mở app từ bên trong Work Profile: đảm bảo thiết lập đã hoàn tất (idempotent).
        if (profile.state() == WorkProfileManager.State.INSIDE_PROFILE) {
            profile.finishProvisioning()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshCloner()
    }

    // ------------------------------------------------------------------ giao diện

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(cBackground)
            setPadding(dp(16), dp(20), dp(16), dp(16))
            setOnApplyWindowInsetsListener { v, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                v.setPadding(
                    dp(16) + bars.left,
                    dp(20) + bars.top,
                    dp(16) + bars.right,
                    dp(16) + bars.bottom
                )
                insets
            }
        }

        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { addView(content) }
        root.addView(scroll, LinearLayout.LayoutParams(MATCH, MATCH))

        content.addView(textView("APK CLONE STUDIO", 25, cPrimary, bold = true))
        content.addView(textView("Android Application Toolkit · v0.3.0", 13, cSecondary))

        // ---- App Cloner
        content.addView(heading("APP CLONER · WORK PROFILE"))
        clonerBox = column()
        appListBox = column()
        content.addView(clonerBox)
        content.addView(appListBox)

        // ---- APK Analyzer
        content.addView(heading("APK ANALYZER"))
        content.addView(
            actionButton("CHỌN APK ĐỂ PHÂN TÍCH") { pickApk() },
            LinearLayout.LayoutParams(MATCH, WRAP)
        )

        statusView = textView("Chưa chọn tệp APK.", 14, cSecondary)
        content.addView(statusView)

        content.addView(heading("KẾT QUẢ"))
        resultView = textView("Thông tin APK sẽ xuất hiện tại đây.", 13, cPrimary).apply {
            setTextIsSelectable(true)
        }
        content.addView(
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                setBackgroundColor(cPanel)
                addView(resultView)
            },
            LinearLayout.LayoutParams(MATCH, WRAP)
        )

        // ---- Các module chưa có engine
        content.addView(heading("MODULES CHƯA TRIỂN KHAI"))
        content.addView(moduleCard("APK EDITOR", "Chỉnh sửa metadata và tài nguyên APK."))
        content.addView(moduleCard("APK BUILDER", "Đóng gói lại APK sau khi chỉnh sửa."))
        content.addView(moduleCard("APK SIGNER", "Ký APK bằng khóa do người dùng quản lý."))
        content.addView(moduleCard("CRASH ANALYZER", "Phân tích log và nguyên nhân ứng dụng lỗi."))

        content.addView(
            textView("APK Clone Studio · 2026", 12, cSecondary).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(16) }
        )

        setContentView(root)
    }

    // ------------------------------------------------------------------ App Cloner

    private fun refreshCloner() {
        clonerBox.removeAllViews()
        appListBox.removeAllViews()

        when (profile.state()) {

            WorkProfileManager.State.UNSUPPORTED -> {
                clonerBox.addView(
                    infoCard(
                        "KHÔNG HỖ TRỢ",
                        "Thiết bị không khai báo tính năng Work Profile (managed users) nên App Cloner không dùng được.",
                        cWarn
                    )
                )
            }

            WorkProfileManager.State.NO_PROFILE -> {
                clonerBox.addView(
                    infoCard(
                        "CHƯA CÓ WORK PROFILE",
                        "Work Profile là không gian Android tách biệt: ứng dụng nhân bản có dữ liệu và tài khoản riêng, hiển thị kèm biểu tượng cặp tài liệu. Không cần root.",
                        cSecondary
                    )
                )
                if (profile.isProvisioningAllowed()) {
                    clonerBox.addView(
                        actionButton("TẠO WORK PROFILE") { startProvisioning() },
                        LinearLayout.LayoutParams(MATCH, WRAP)
                    )
                } else {
                    clonerBox.addView(
                        textView(
                            "Hệ thống hiện không cho tạo Work Profile (ROM chặn, máy đã có hồ sơ quản lý hoặc đang bật chính sách khác).",
                            13,
                            cWarn
                        )
                    )
                }
            }

            WorkProfileManager.State.PROFILE_EXISTS -> {
                clonerBox.addView(
                    infoCard(
                        "ĐÃ CÓ WORK PROFILE",
                        "Chọn ứng dụng bên dưới rồi bấm NHÂN BẢN. Bạn sẽ được hỏi xác nhận lại bên trong Work Profile. Không phải ứng dụng nào cũng nhân bản được.",
                        cOk
                    )
                )
                showAppList()
            }

            WorkProfileManager.State.INSIDE_PROFILE -> {
                clonerBox.addView(
                    infoCard(
                        "ĐANG CHẠY TRONG WORK PROFILE",
                        "Danh sách dưới đây là các ứng dụng đã có trong Work Profile. Để nhân bản thêm, mở APK Clone Studio ở hồ sơ cá nhân.",
                        cOk
                    )
                )
                clonerBox.addView(
                    actionButton("XOÁ WORK PROFILE") { confirmRemoveProfile() },
                    LinearLayout.LayoutParams(MATCH, WRAP)
                )
                showAppList()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun startProvisioning() {
        if (!profile.isProvisioningAllowed()) {
            toast("Hệ thống không cho phép tạo Work Profile lúc này.")
            return
        }
        try {
            startActivityForResult(profile.provisionIntent(), REQ_PROVISION)
        } catch (e: Exception) {
            toast("Không mở được màn hình tạo Work Profile: ${e.localizedMessage ?: "lỗi không xác định"}")
        }
    }

    private fun confirmRemoveProfile() {
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Xoá Work Profile?")
            .setMessage("Toàn bộ ứng dụng nhân bản và dữ liệu trong Work Profile sẽ bị xoá vĩnh viễn.")
            .setPositiveButton("Xoá") { _, _ ->
                if (!profile.removeProfile()) toast("Không xoá được Work Profile.")
            }
            .setNegativeButton("Huỷ", null)
            .show()
    }

    private fun showAppList() {
        val search = EditText(this).apply {
            hint = "Tìm ứng dụng..."
            setHintTextColor(cSecondary)
            setTextColor(cPrimary)
            textSize = 14f
            setSingleLine(true)
            setText(query)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    query = s?.toString() ?: ""
                    renderAppList()
                }
            })
        }
        rowsBox = column()

        appListBox.addView(search, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
        appListBox.addView(rowsBox)

        if (apps.isNotEmpty()) renderAppList()
        loadApps()
    }

    @Suppress("DEPRECATION")
    private fun loadApps() {
        if (appsLoading) return
        appsLoading = true

        if (apps.isEmpty()) {
            rowsBox.addView(textView("Đang tải danh sách ứng dụng...", 13, cSecondary))
        }

        Thread {
            val pm = packageManager
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

            val list = try {
                pm.queryIntentActivities(launcher, 0)
                    .map { it.activityInfo.applicationInfo }
                    .distinctBy { it.packageName }
                    .filter { it.packageName != packageName }
                    .map { AppEntry(it.loadLabel(pm).toString(), it.packageName, it.loadIcon(pm)) }
                    .sortedBy { it.label.lowercase() }
            } catch (e: Exception) {
                emptyList()
            }

            runOnUiThread {
                apps = list
                appsLoading = false
                renderAppList()
            }
        }.start()
    }

    private fun renderAppList() {
        if (!::rowsBox.isInitialized) return
        rowsBox.removeAllViews()

        val inside = profile.state() == WorkProfileManager.State.INSIDE_PROFILE
        val q = query.trim().lowercase()

        val shown = apps.filter {
            q.isEmpty() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }

        if (shown.isEmpty()) {
            rowsBox.addView(textView("Không có ứng dụng phù hợp.", 13, cSecondary))
            return
        }

        shown.forEach { entry ->
            rowsBox.addView(
                appRow(entry, if (inside) "MỞ" else "NHÂN BẢN") {
                    if (inside) openApp(entry) else cloneApp(entry)
                },
                LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) }
            )
        }
    }

    private fun cloneApp(entry: AppEntry) {
        if (!profile.sendCloneRequest(this, entry.packageName, entry.label)) {
            toast("Work Profile chưa sẵn sàng. Mở APK Clone Studio trong Work Profile một lần rồi thử lại.")
        }
    }

    private fun openApp(entry: AppEntry) {
        val intent = packageManager.getLaunchIntentForPackage(entry.packageName)
        if (intent != null) startActivity(intent) else toast("Không mở được ${entry.label}.")
    }

    // ------------------------------------------------------------------ APK Analyzer

    @Suppress("DEPRECATION")
    private fun pickApk() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(
                Intent.EXTRA_MIME_TYPES,
                arrayOf("application/vnd.android.package-archive", "application/octet-stream")
            )
        }
        startActivityForResult(intent, REQ_PICK_APK)
    }

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        when (requestCode) {
            REQ_PICK_APK -> {
                val uri = data?.data
                if (resultCode == RESULT_OK && uri != null) analyzeSelectedApk(uri)
            }

            REQ_PROVISION -> {
                if (resultCode == RESULT_OK) {
                    toast("Đã tạo Work Profile. Mở lại ứng dụng để nhân bản.")
                } else {
                    toast("Chưa tạo Work Profile.")
                }
                refreshCloner()
            }
        }
    }

    private fun analyzeSelectedApk(uri: Uri) {
        statusView.text = "Đang phân tích APK..."
        resultView.text = ""

        Thread {
            val file = File(cacheDir, "analysis_${System.currentTimeMillis()}.apk")

            try {
                val input = contentResolver.openInputStream(uri)
                    ?: throw IOException("Không mở được tệp APK")

                input.use { src -> file.outputStream().use { dst -> src.copyTo(dst) } }

                val output = describe(analyzer.analyze(file))

                runOnUiThread {
                    statusView.text = "Phân tích thành công!"
                    resultView.text = output
                }
            } catch (e: Exception) {
                runOnUiThread {
                    statusView.text = "Phân tích thất bại."
                    resultView.text = e.localizedMessage ?: "Lỗi không xác định"
                }
            } finally {
                file.delete()
            }
        }.start()
    }

    private fun describe(r: ApkModels): String = buildString {
        appendLine("TÊN: ${r.appName}")
        appendLine("PACKAGE: ${r.packageName}")
        appendLine("VERSION: ${r.versionName} (${r.versionCode})")
        appendLine("SIZE: ${formatSize(r.fileSize)}")
        appendLine()
        appendLine("SHA-256:")
        appendLine(r.sha256)

        section("PERMISSIONS", r.permissions)
        section("ACTIVITIES", r.activities)
        section("SERVICES", r.services)
        section("RECEIVERS", r.receivers)
        section("PROVIDERS", r.providers)

        appendLine()
        appendLine("CERTIFICATES SHA-256 (${r.certificates.size})")
        r.certificates.forEach { appendLine(it) }

        appendLine()
        appendLine("APK FILES (${r.totalEntries})")
        r.files.take(MAX_FILE_LINES).forEach { appendLine("• $it") }
        val hidden = r.totalEntries - MAX_FILE_LINES
        if (hidden > 0) appendLine("... và $hidden tệp khác")
    }

    private fun StringBuilder.section(title: String, items: List<String>) {
        appendLine()
        appendLine("$title (${items.size})")
        items.forEach { appendLine("• $it") }
    }

    private fun formatSize(bytes: Long): String {
        val kb = bytes / 1024.0
        return if (kb >= 1024) "%.2f MB".format(kb / 1024) else "%.2f KB".format(kb)
    }

    // ------------------------------------------------------------------ view helpers

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    private fun column(): LinearLayout =
        LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun textView(value: String, size: Int, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(4), 0, dp(4))
        }

    private fun heading(value: String): TextView =
        textView(value, 14, cAccent, bold = true).apply {
            setPadding(0, dp(22), 0, dp(8))
        }

    private fun infoCard(title: String, description: String, titleColor: Int): LinearLayout =
        column().apply {
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setBackgroundColor(cPanel)
            addView(textView(title, 15, titleColor, bold = true))
            addView(textView(description, 13, cSecondary))
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(10) }
        }

    private fun moduleCard(title: String, description: String): LinearLayout =
        infoCard(title, description, cPrimary).apply {
            addView(textView("Chưa triển khai", 12, cWarn, bold = true))
        }

    private fun actionButton(title: String, action: () -> Unit): Button =
        Button(this).apply {
            text = title
            isAllCaps = false
            setTextColor(cPrimary)
            setBackgroundColor(cAccent)
            setOnClickListener { action() }
        }

    private fun appRow(entry: AppEntry, actionLabel: String, action: () -> Unit): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setBackgroundColor(cPanel)

            addView(
                ImageView(context).apply { setImageDrawable(entry.icon) },
                LinearLayout.LayoutParams(dp(40), dp(40))
            )

            val names = column().apply {
                addView(textView(entry.label, 14, cPrimary, bold = true))
                addView(textView(entry.packageName, 11, cSecondary))
            }
            addView(names, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(12) })

            addView(
                actionButton(actionLabel, action).apply { textSize = 12f },
                LinearLayout.LayoutParams(WRAP, WRAP)
            )
        }
}
