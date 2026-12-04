package com.fsck.k9.power

import android.annotation.SuppressLint
import android.os.PowerManager as SystemPowerManager
import android.os.PowerManager.WakeLock as SystemWakeLock
import android.os.SystemClock
import com.fsck.k9.mail.power.PowerManager
import com.fsck.k9.mail.power.WakeLock
import java.util.concurrent.atomic.AtomicInteger
import net.thunderbird.components.core.logging.Logger

private const val TAG = "AndroidPowerManager"

internal class AndroidPowerManager(
    private val systemPowerManager: SystemPowerManager,
    private val logger: Logger,
) : PowerManager {
    override fun newWakeLock(tag: String): WakeLock {
        return AndroidWakeLock(SystemPowerManager.PARTIAL_WAKE_LOCK, tag)
    }

    inner class AndroidWakeLock(flags: Int, val tag: String?) : WakeLock {
        private val wakeLock: SystemWakeLock = systemPowerManager.newWakeLock(flags, tag)
        private val id = wakeLockId.getAndIncrement()

        @Volatile
        private var startTime: Long? = null

        @Volatile
        private var timeout: Long? = null

        init {
            logger.verbose(tag = TAG) { "AndroidWakeLock for tag $tag / id $id: Create" }
        }

        override fun acquire(timeout: Long) {
            synchronized(wakeLock) {
                wakeLock.acquire(timeout)
            }

            logger.verbose(tag = TAG) { "AndroidWakeLock for tag $tag / id $id for $timeout ms: acquired" }

            if (startTime == null) {
                startTime = SystemClock.elapsedRealtime()
            }

            this.timeout = timeout
        }

        @SuppressLint("WakelockTimeout")
        override fun acquire() {
            synchronized(wakeLock) {
                wakeLock.acquire()
            }

            logger.verbose(tag = TAG) { "AndroidWakeLock for tag $tag / id $id: acquired with no timeout." }

            if (startTime == null) {
                startTime = SystemClock.elapsedRealtime()
            }

            timeout = null
        }

        override fun setReferenceCounted(counted: Boolean) {
            synchronized(wakeLock) {
                wakeLock.setReferenceCounted(counted)
            }
        }

        override fun release() {
            val startTime = this.startTime
            if (startTime != null) {
                val endTime = SystemClock.elapsedRealtime()

                logger.verbose(tag = TAG) {
                    "AndroidWakeLock for tag $tag / id $id: " +
                        "releasing after ${endTime - startTime} ms, timeout = $timeout ms"
                }
            } else {
                logger.verbose(tag = TAG) { "AndroidWakeLock for tag $tag / id $id, timeout = $timeout ms: releasing" }
            }

            synchronized(wakeLock) {
                wakeLock.release()
            }

            this.startTime = null
        }
    }

    companion object {
        private val wakeLockId = AtomicInteger(0)
    }
}
