package br.vendas.app.data

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/** Asks for the queue of unsent sales and payments to be sent when there is a connection. */
interface PendingSender {
    fun schedule()
    fun cancel()
}

/**
 * Sends the queue in the background (docs/adr/0009-offline-writes.md). WorkManager runs it once
 * the phone has a connection, even if the app was closed, and again with growing waits while the
 * server cannot be reached.
 */
class SendPendingWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun salesRepository(): SalesRepository
    }

    override suspend fun doWork(): Result {
        val repository = EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java).salesRepository()
        // Demo mode has nothing to send.
        if (repository !is OfflineFirstRepository) return Result.success()
        val sent = runCatching { repository.sendPending() }
        sent.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        return when {
            sent.getOrNull()?.waitingToRetry == false -> Result.success()
            sent.isSuccess || sent.exceptionOrNull()?.isRetryable() == true -> Result.retry()
            else -> Result.failure()
        }
    }
}

class WorkManagerPendingSender @Inject constructor(@ApplicationContext private val context: Context) : PendingSender {

    override fun schedule() {
        val request = OneTimeWorkRequestBuilder<SendPendingWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, FIRST_RETRY_SECONDS, TimeUnit.SECONDS)
            .build()
        // KEEP: a run already waiting or running sends the whole queue, new writes included.
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    override fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    private companion object {
        const val WORK_NAME = "send-pending-writes"
        const val FIRST_RETRY_SECONDS = 30L
    }
}
