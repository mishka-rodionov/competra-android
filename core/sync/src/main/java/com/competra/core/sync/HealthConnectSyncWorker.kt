package com.competra.core.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * Фоновая синхронизация Health Connect раз в час (спека `watch-sync.md`, раздел 5.3). Ставится только при разрешении
 * `READ_HEALTH_DATA_IN_BACKGROUND` ([HealthConnectSyncRunner.schedule]); без него синк — при открытии «Дневника». Ошибки
 * чтения не повторяются бэкоффом: следующий запуск через час.
 */
class HealthConnectSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters,
    private val runner: HealthConnectSyncRunner
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = try {
        runner.sync()
        Result.success()
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        Log.w(TAG, "Health Connect sync failed: ${e.message}")
        Result.success()
    }

    private companion object {
        const val TAG = "HealthConnectSyncWorker"
    }
}
