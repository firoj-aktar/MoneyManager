package com.moneymanager.app.core.device

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.domain.FriendLoanSmsFormatter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SmsSendResult {
    data class Sent(val sentAtIso: String, val partCount: Int) : SmsSendResult
    data object PermissionDenied : SmsSendResult
    data class Failed(val reason: String) : SmsSendResult
}

interface SmsSender {
    fun hasSendSmsPermission(): Boolean
    suspend fun sendSms(phoneNumber: String, message: String): SmsSendResult
}

/**
 * Safe no-op implementation used strictly in JVM unit tests.
 */
object NoOpSmsSender : SmsSender {
    override fun hasSendSmsPermission(): Boolean = false
    override suspend fun sendSms(phoneNumber: String, message: String): SmsSendResult =
        SmsSendResult.PermissionDenied
}

/**
 * Real-time direct SIM SMS dispatcher using Android [SmsManager] (100% offline cellular SIM).
 * Handles multi-part UCS-2 messages (such as messages containing the '₹' currency symbol)
 * and awaits carrier handoff confirmation via BroadcastReceiver.
 */
@Singleton
class AndroidSmsSender @Inject constructor(
    @ApplicationContext private val context: Context
) : SmsSender {

    override fun hasSendSmsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    override suspend fun sendSms(phoneNumber: String, message: String): SmsSendResult =
        withContext(Dispatchers.IO) {
            if (!hasSendSmsPermission()) {
                return@withContext SmsSendResult.PermissionDenied
            }
            val normalized = FriendLoanSmsFormatter.normalizePhoneNumber(phoneNumber)
            if (!FriendLoanSmsFormatter.isValidPhoneNumber(normalized)) {
                return@withContext SmsSendResult.Failed("Invalid phone number.")
            }
            val text = message.trim()
            if (text.isEmpty()) {
                return@withContext SmsSendResult.Failed("SMS message cannot be empty.")
            }

            val smsManager = resolveSmsManager()
                ?: return@withContext SmsSendResult.Failed("SIM / SMS service unavailable on this device.")

            val parts = ArrayList(smsManager.divideMessage(text))
            val partCount = parts.size.coerceAtLeast(1)
            val action = "${context.packageName}.ACTION_FRIEND_SMS_SENT_${UUID.randomUUID()}"
            val deferred = CompletableDeferred<SmsSendResult>()
            val remaining = AtomicInteger(partCount)
            val sentAtIso = DateTimeUtils.nowUtcIso()

            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    when (resultCode) {
                        Activity.RESULT_OK -> {
                            if (remaining.decrementAndGet() <= 0 && !deferred.isCompleted) {
                                deferred.complete(SmsSendResult.Sent(sentAtIso, partCount))
                            }
                        }
                        SmsManager.RESULT_ERROR_NO_SERVICE ->
                            if (!deferred.isCompleted) deferred.complete(SmsSendResult.Failed("No cellular service on SIM."))
                        SmsManager.RESULT_ERROR_RADIO_OFF ->
                            if (!deferred.isCompleted) deferred.complete(SmsSendResult.Failed("Mobile radio is off (check Airplane mode)."))
                        SmsManager.RESULT_ERROR_NULL_PDU ->
                            if (!deferred.isCompleted) deferred.complete(SmsSendResult.Failed("SIM could not encode SMS PDU."))
                        else ->
                            if (!deferred.isCompleted) deferred.complete(SmsSendResult.Failed("SIM failed to send SMS (code $resultCode)."))
                    }
                }
            }

            val filter = IntentFilter(action)
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )

            try {
                val piFlags = PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
                if (partCount == 1) {
                    val sentIntent = Intent(action).setPackage(context.packageName)
                    val sentPi = PendingIntent.getBroadcast(context, 0, sentIntent, piFlags)
                    smsManager.sendTextMessage(normalized, null, parts.first(), sentPi, null)
                } else {
                    val sentIntents = ArrayList<PendingIntent>(partCount)
                    for (i in 0 until partCount) {
                        val sentIntent = Intent(action).setPackage(context.packageName)
                        sentIntents.add(PendingIntent.getBroadcast(context, i, sentIntent, piFlags))
                    }
                    smsManager.sendMultipartTextMessage(normalized, null, parts, sentIntents, null)
                }

                // Wait briefly for carrier handoff result; if ROM doesn't return broadcast promptly, report sent handoff.
                withTimeoutOrNull(12_000L) { deferred.await() }
                    ?: SmsSendResult.Sent(sentAtIso, partCount)
            } catch (se: SecurityException) {
                SmsSendResult.PermissionDenied
            } catch (e: Exception) {
                SmsSendResult.Failed(e.message ?: "Failed to dispatch SMS via SIM.")
            } finally {
                runCatching { context.unregisterReceiver(receiver) }
            }
        }

    @Suppress("DEPRECATION")
    private fun resolveSmsManager(): SmsManager? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java) ?: SmsManager.getDefault()
        } else {
            SmsManager.getDefault()
        }
    }.getOrNull()

    companion object {
        fun hasSendSmsPermission(context: Context): Boolean {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.SEND_SMS
            ) == PackageManager.PERMISSION_GRANTED
        }

        /**
         * Fallback intent opening the user's default SMS app pre-filled (requires zero permissions).
         */
        fun buildSmsAppFallbackIntent(phoneNumber: String, message: String): Intent {
            val normalized = FriendLoanSmsFormatter.normalizePhoneNumber(phoneNumber)
            return Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:${Uri.encode(normalized)}")
                putExtra("sms_body", message)
            }
        }
    }
}
