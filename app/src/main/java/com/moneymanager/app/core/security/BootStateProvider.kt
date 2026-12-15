package com.moneymanager.app.core.security

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

data class BootSnapshot(
    val bootCount: Int,
    val bootEpochApproxMs: Long
)

/**
 * Detects whether the Android device has rebooted since a session was persisted.
 * Uses Android's built-in `Settings.Global.BOOT_COUNT` (API 24+), with a safe
 * `elapsedRealtime` fallback if a ROM does not expose boot count.
 */
interface BootStateProvider {
    fun currentBootSnapshot(): BootSnapshot

    fun isSameBoot(savedBootCount: Int, savedBootEpochMs: Long): Boolean {
        val current = currentBootSnapshot()
        return if (savedBootCount >= 0 && current.bootCount >= 0) {
            savedBootCount == current.bootCount
        } else {
            abs(current.bootEpochApproxMs - savedBootEpochMs) < FALLBACK_TOLERANCE_MS
        }
    }

    companion object {
        const val FALLBACK_TOLERANCE_MS = 120_000L
    }
}

@Singleton
class AndroidBootStateProvider @Inject constructor(
    @ApplicationContext private val context: Context
) : BootStateProvider {

    override fun currentBootSnapshot(): BootSnapshot {
        val count = try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        } catch (_: Exception) {
            -1
        }
        val bootApproxMs = System.currentTimeMillis() - SystemClock.elapsedRealtime()
        return BootSnapshot(bootCount = count, bootEpochApproxMs = bootApproxMs)
    }
}
