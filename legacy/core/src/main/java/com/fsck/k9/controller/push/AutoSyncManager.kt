package com.fsck.k9.controller.push

import android.content.BroadcastReceiver
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.preference.BackgroundOps
import net.thunderbird.core.preference.GeneralSettingsManager

private const val TAG = "AutoSyncManager"

/**
 * Listen for changes to the system's auto sync setting.
 */
internal class AutoSyncManager(
    private val context: Context,
    private val generalSettingsManager: GeneralSettingsManager,
    private val logger: Logger,
) {
    val isAutoSyncDisabled: Boolean
        get() = respectSystemAutoSync && !ContentResolver.getMasterSyncAutomatically()

    val respectSystemAutoSync: Boolean
        get() = generalSettingsManager.getConfig().network.backgroundOps == BackgroundOps.WHEN_CHECKED_AUTO_SYNC

    private var isRegistered = false
    private var listener: AutoSyncListener? = null

    private val intentFilter = IntentFilter().apply {
        addAction("com.android.sync.SYNC_CONN_STATUS_CHANGED")
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            val listener = synchronized(this@AutoSyncManager) { listener }
            listener?.onAutoSyncChanged()
        }
    }

    @Synchronized
    fun registerListener(listener: AutoSyncListener) {
        if (!isRegistered) {
            logger.verbose(tag = TAG) { "Registering auto sync listener" }
            isRegistered = true
            this.listener = listener
            ContextCompat.registerReceiver(context, receiver, intentFilter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
    }

    @Synchronized
    fun unregisterListener() {
        if (isRegistered) {
            logger.verbose(tag = TAG) { "Unregistering auto sync listener" }
            isRegistered = false
            context.unregisterReceiver(receiver)
        }
    }
}

internal fun interface AutoSyncListener {
    fun onAutoSyncChanged()
}
