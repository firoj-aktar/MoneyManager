package com.moneymanager.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.Configuration
import com.moneymanager.app.core.data.AutoBackupCoordinator
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.data.FriendReminderSmsWorker
import com.moneymanager.app.core.data.PaymentReminderWorker
import com.moneymanager.app.core.data.RecurringWorker
import com.moneymanager.app.core.device.LocalNotificationHelper
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class MoneyManagerApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var financeRepository: FinanceRepository

    @Inject
    lateinit var autoBackupCoordinator: AutoBackupCoordinator

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val processLifecycleObserver = object : DefaultLifecycleObserver {
        override fun onStop(owner: LifecycleOwner) {
            autoBackupCoordinator.flushIfPending()
            financeRepository.markAppBackgrounded()
        }

        override fun onStart(owner: LifecycleOwner) {
            appScope.launch {
                financeRepository.onAppForegrounded()
            }
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        ProcessLifecycleOwner.get().lifecycle.addObserver(processLifecycleObserver)
        LocalNotificationHelper.ensureChannel(this)
        RecurringWorker.schedule(this)
        FriendReminderSmsWorker.schedulePeriodic(this)
        PaymentReminderWorker.schedulePeriodic(this)
        autoBackupCoordinator.start()
    }
}
