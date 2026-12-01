package com.vy.apkclone

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Hệ thống hỏi ứng dụng muốn tạo kiểu gì khi quá trình tạo profile hỗ trợ nhiều chế độ.
 * App này chỉ tạo Work Profile (giá trị 2 = PROVISIONING_MODE_MANAGED_PROFILE).
 */
class ProvisioningModeActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val result = Intent().putExtra("android.app.extra.PROVISIONING_MODE", 2)
        setResult(RESULT_OK, result)
        finish()
    }
}

/** Hệ thống gọi trước khi kết thúc việc tạo profile để ứng dụng hoàn tất thiết lập. */
class PolicyComplianceActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WorkProfileManager(this).finishProvisioning()
        setResult(RESULT_OK)
        finish()
    }
}
