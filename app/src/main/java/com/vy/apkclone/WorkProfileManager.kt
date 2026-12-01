package com.vy.apkclone

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.UserManager

/**
 * Engine của App Cloner: dùng Work Profile (Android Enterprise) do hệ thống cung cấp.
 * Không cần root. Ứng dụng này được cài ở cả hồ sơ cá nhân lẫn Work Profile:
 *  - Hồ sơ cá nhân: tạo Work Profile, chọn ứng dụng cần nhân bản, gửi yêu cầu sang Work Profile.
 *  - Work Profile: là profile owner, nhận yêu cầu và gọi installExistingPackage().
 */
class WorkProfileManager(context: Context) {

    enum class State { UNSUPPORTED, NO_PROFILE, PROFILE_EXISTS, INSIDE_PROFILE }

    data class CloneOutcome(val ok: Boolean, val message: String)

    companion object {
        const val ACTION_CLONE_TO_WORK = "com.vy.apkclone.action.CLONE_TO_WORK"
        const val EXTRA_PACKAGE = "com.vy.apkclone.extra.PACKAGE"
        const val EXTRA_LABEL = "com.vy.apkclone.extra.LABEL"

        private val PACKAGE_REGEX = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")

        fun isValidPackageName(name: String?): Boolean =
            name != null && name.length <= 255 && PACKAGE_REGEX.matches(name)
    }

    private val appContext: Context = context.applicationContext
    private val dpm: DevicePolicyManager =
        appContext.getSystemService(DevicePolicyManager::class.java)
    private val userManager: UserManager =
        appContext.getSystemService(UserManager::class.java)

    val admin = ComponentName(appContext, CloneAdminReceiver::class.java)

    fun state(): State {
        if (!appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS)) {
            return State.UNSUPPORTED
        }
        if (dpm.isProfileOwnerApp(appContext.packageName)) {
            return State.INSIDE_PROFILE
        }
        return if (userManager.userProfiles.size > 1) State.PROFILE_EXISTS else State.NO_PROFILE
    }

    fun isProvisioningAllowed(): Boolean =
        dpm.isProvisioningAllowed(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)

    @Suppress("DEPRECATION")
    fun provisionIntent(): Intent =
        Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE).apply {
            putExtra(DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME, admin)
        }

    /**
     * Chạy bên trong Work Profile sau khi hệ thống tạo xong. An toàn khi gọi nhiều lần.
     * Bật CloneRequestActivity, mở cross-profile filter cho hồ sơ cá nhân và bật profile.
     */
    fun finishProvisioning(): Boolean {
        if (!dpm.isProfileOwnerApp(appContext.packageName)) return false
        return try {
            appContext.packageManager.setComponentEnabledSetting(
                ComponentName(appContext, CloneRequestActivity::class.java),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )

            val filter = IntentFilter(ACTION_CLONE_TO_WORK).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
            }
            dpm.clearCrossProfileIntentFilters(admin)
            dpm.addCrossProfileIntentFilter(
                admin,
                filter,
                DevicePolicyManager.FLAG_PARENT_CAN_ACCESS_MANAGED
            )

            dpm.setProfileName(admin, "APK Clone Studio")
            dpm.setProfileEnabled(admin)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Chạy ở hồ sơ cá nhân: gửi yêu cầu nhân bản sang Work Profile. */
    fun sendCloneRequest(activity: Activity, packageName: String, label: String): Boolean {
        val intent = Intent(ACTION_CLONE_TO_WORK).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            putExtra(EXTRA_PACKAGE, packageName)
            putExtra(EXTRA_LABEL, label)
        }
        return try {
            activity.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }

    /** Chạy trong Work Profile: cài ứng dụng đã có trên máy vào Work Profile. */
    fun cloneIntoProfile(packageName: String): CloneOutcome {
        if (state() != State.INSIDE_PROFILE) {
            return CloneOutcome(false, "Chỉ thực hiện được bên trong Work Profile.")
        }
        if (!isValidPackageName(packageName)) {
            return CloneOutcome(false, "Tên package không hợp lệ.")
        }

        // Ứng dụng hệ thống: chỉ cần bật lại trong profile.
        try {
            dpm.enableSystemApp(admin, packageName)
            return CloneOutcome(true, "Đã bật ứng dụng hệ thống trong Work Profile.")
        } catch (ignored: Exception) {
            // Không phải ứng dụng hệ thống, thử cách bên dưới.
        }

        // Ứng dụng người dùng: dùng lại APK đã có trên máy, dữ liệu tách riêng cho profile.
        return try {
            if (dpm.installExistingPackage(admin, packageName)) {
                CloneOutcome(true, "Đã nhân bản vào Work Profile.")
            } else {
                CloneOutcome(false, "Hệ thống từ chối cài ứng dụng này vào Work Profile.")
            }
        } catch (e: Exception) {
            CloneOutcome(false, e.localizedMessage ?: "Lỗi không xác định.")
        }
    }

    /** Xoá toàn bộ Work Profile cùng dữ liệu bên trong. Chỉ gọi được từ trong Work Profile. */
    fun removeProfile(): Boolean {
        if (state() != State.INSIDE_PROFILE) return false
        return try {
            dpm.wipeData(0)
            true
        } catch (e: Exception) {
            false
        }
    }
}
