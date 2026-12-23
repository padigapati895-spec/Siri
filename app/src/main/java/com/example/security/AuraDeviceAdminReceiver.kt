package com.example.security

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

class AuraDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
    }
}

sealed interface ScreenLockResult {
    data object Locked : ScreenLockResult
    data object AdminNotEnabled : ScreenLockResult
    data class Failed(val message: String) : ScreenLockResult
}

object DeviceLockController {
    fun componentName(context: Context): ComponentName =
        ComponentName(context.applicationContext, AuraDeviceAdminReceiver::class.java)

    fun isAdminActive(context: Context): Boolean {
        val dpm = context.getSystemService(DevicePolicyManager::class.java) ?: return false
        return dpm.isAdminActive(componentName(context))
    }

    fun buildEnableAdminIntent(context: Context): Intent {
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, componentName(context))
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Allows Aura to lock your screen when you verify your voice and ask to lock your phone."
            )
        }
    }

    fun disableAdmin(context: Context) {
        val dpm = context.getSystemService(DevicePolicyManager::class.java) ?: return
        if (dpm.isAdminActive(componentName(context))) {
            dpm.removeActiveAdmin(componentName(context))
        }
    }

    fun lockScreenNow(context: Context): ScreenLockResult {
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
            ?: return ScreenLockResult.Failed("Device policy service unavailable.")
        if (!dpm.isAdminActive(componentName(context))) {
            return ScreenLockResult.AdminNotEnabled
        }
        return try {
            dpm.lockNow()
            ScreenLockResult.Locked
        } catch (e: SecurityException) {
            ScreenLockResult.AdminNotEnabled
        } catch (e: Exception) {
            ScreenLockResult.Failed(e.localizedMessage ?: "Unable to lock device.")
        }
    }
}
