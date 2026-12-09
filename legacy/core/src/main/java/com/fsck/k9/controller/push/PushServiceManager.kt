package com.fsck.k9.controller.push

import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.concurrent.atomic.AtomicBoolean
import net.thunderbird.components.core.logging.Logger

private const val TAG = "PushServiceManager"

/**
 * Manages starting and stopping [PushService].
 */
internal class PushServiceManager(
    private val context: Context,
    private val logger: Logger,
) {
    private var isServiceStarted = AtomicBoolean(false)

    fun start() {
        logger.verbose(tag = TAG) { "PushServiceManager.start()" }
        if (isServiceStarted.compareAndSet(false, true)) {
            startService()
        } else {
            logger.verbose(tag = TAG) { "..PushService already running" }
        }
    }

    fun stop() {
        logger.verbose(tag = TAG) { "PushServiceManager.stop()" }
        if (isServiceStarted.compareAndSet(true, false)) {
            stopService()
        } else {
            logger.verbose(tag = TAG) { "..PushService is not running" }
        }
    }

    fun setServiceStarted() {
        logger.verbose(tag = TAG) { "PushServiceManager.setServiceStarted()" }
        isServiceStarted.set(true)
    }

    fun setServiceStopped() {
        logger.verbose(tag = TAG) { "PushServiceManager.setServiceStopped()" }
        isServiceStarted.set(false)
    }

    private fun startService() {
        try {
            val intent = Intent(context, PushService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        } catch (e: Exception) {
            logger.error(tag = TAG, throwable = e) { "Exception while trying to start PushService" }
        }
    }

    private fun stopService() {
        try {
            val intent = Intent(context, PushService::class.java)
            context.stopService(intent)
        } catch (e: Exception) {
            logger.warn(tag = TAG, throwable = e) { "Exception while trying to stop PushService" }
        }
    }
}
