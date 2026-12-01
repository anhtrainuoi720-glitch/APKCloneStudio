package com.vy.apkclone

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

class CloneAdminReceiver : DeviceAdminReceiver() {

    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        WorkProfileManager(context).finishProvisioning()
    }
}
