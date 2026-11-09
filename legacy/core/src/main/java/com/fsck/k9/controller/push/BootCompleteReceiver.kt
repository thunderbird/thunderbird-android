package com.fsck.k9.controller.push

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
import android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
import android.content.pm.PackageManager.DONT_KILL_APP
import net.thunderbird.components.core.logging.Logger
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private const val TAG = "BootCompleteReceiver"

class BootCompleteReceiver : BroadcastReceiver(), KoinComponent {
    private val pushController: PushController by inject()
    private val logger: Logger by inject()

    override fun onReceive(context: Context, intent: Intent?) {
        logger.verbose(tag = TAG) { "BootCompleteReceiver.onReceive() - ${intent?.action}" }

        pushController.init()
    }
}

class BootCompleteManager(context: Context, private val logger: Logger) {
    private val packageManager = context.packageManager
    private val componentName = ComponentName(context, BootCompleteReceiver::class.java)

    fun enableReceiver() {
        logger.verbose(tag = TAG) { "Enable BootCompleteReceiver" }
        try {
            packageManager.setComponentEnabledSetting(componentName, COMPONENT_ENABLED_STATE_ENABLED, DONT_KILL_APP)
        } catch (e: Exception) {
            logger.error(tag = TAG, throwable = e) { "Error enabling BootCompleteReceiver" }
        }
    }

    fun disableReceiver() {
        logger.verbose(tag = TAG) { "Disable BootCompleteReceiver" }
        try {
            packageManager.setComponentEnabledSetting(componentName, COMPONENT_ENABLED_STATE_DISABLED, DONT_KILL_APP)
        } catch (e: Exception) {
            logger.error(tag = TAG, throwable = e) { "Error disabling BootCompleteReceiver" }
        }
    }
}
