package com.vy.apkclone

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.widget.Toast

/**
 * Chạy trong Work Profile. Nhận yêu cầu từ hồ sơ cá nhân và luôn hỏi xác nhận
 * trước khi cài, để ứng dụng khác ở hồ sơ cá nhân không thể tự ý cài âm thầm.
 */
class CloneRequestActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val manager = WorkProfileManager(this)
        val pkg = intent?.getStringExtra(WorkProfileManager.EXTRA_PACKAGE)

        if (manager.state() != WorkProfileManager.State.INSIDE_PROFILE ||
            pkg == null ||
            !WorkProfileManager.isValidPackageName(pkg)
        ) {
            Toast.makeText(applicationContext, "Yêu cầu nhân bản không hợp lệ.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        val label = intent?.getStringExtra(WorkProfileManager.EXTRA_LABEL)
            ?.take(80)
            ?.ifBlank { null }
            ?: pkg

        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Nhân bản vào Work Profile")
            .setMessage("Cài \"$label\"\n($pkg)\nvào Work Profile?")
            .setPositiveButton("Nhân bản") { _, _ -> runClone(manager, pkg) }
            .setNegativeButton("Huỷ") { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }

    private fun runClone(manager: WorkProfileManager, pkg: String) {
        val appContext = applicationContext
        Thread {
            val outcome = manager.cloneIntoProfile(pkg)
            runOnUiThread {
                Toast.makeText(appContext, outcome.message, Toast.LENGTH_LONG).show()
                finish()
            }
        }.start()
    }
}
