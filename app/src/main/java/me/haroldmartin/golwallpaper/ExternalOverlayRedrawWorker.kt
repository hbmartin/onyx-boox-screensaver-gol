package me.haroldmartin.golwallpaper

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import me.haroldmartin.golwallpaper.data.UserDataStore.Keys
import me.haroldmartin.golwallpaper.domain.DEFAULT_BATTERY_THRESHOLD_PCT
import me.haroldmartin.golwallpaper.domain.isBelowBatteryThreshold
import me.haroldmartin.golwallpaper.utils.getBatteryLevelPct
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private const val TAG = "ExternalOverlayRedraw"
private const val UNIQUE_REDRAW_WORK_NAME = "ExternalOverlayRedrawWorker"
private const val UNSCHEDULED_TIMESTAMP = -1L

internal data class RedrawScheduleDecision(
    val delayMillis: Long,
    val scheduledAtMillis: Long,
)

internal fun computeRedrawSchedule(
    previousScheduledAtMillis: Long,
    nowMillis: Long,
    cooldownMillis: Long = ExternalOverlayContract.REDRAW_COOLDOWN_MILLIS,
): RedrawScheduleDecision? = when {
    previousScheduledAtMillis == UNSCHEDULED_TIMESTAMP ||
        nowMillis - previousScheduledAtMillis >= cooldownMillis -> {
        RedrawScheduleDecision(delayMillis = 0L, scheduledAtMillis = nowMillis)
    }
    nowMillis < previousScheduledAtMillis -> {
        null
    }
    else -> {
        val nextScheduledAt = previousScheduledAtMillis + cooldownMillis
        RedrawScheduleDecision(
            delayMillis = nextScheduledAt - nowMillis,
            scheduledAtMillis = nextScheduledAt,
        )
    }
}

object ExternalOverlayRedrawScheduler {
    private val lastScheduledAtMillis = AtomicLong(UNSCHEDULED_TIMESTAMP)

    fun requestRedraw(
        context: Context,
        nowMillis: Long = SystemClock.elapsedRealtime(),
    ) {
        val previous = lastScheduledAtMillis.get()
        val decision = computeRedrawSchedule(
            previousScheduledAtMillis = previous,
            nowMillis = nowMillis,
        ) ?: return
        if (!lastScheduledAtMillis.compareAndSet(previous, decision.scheduledAtMillis)) return

        val constraints = Constraints.Builder().setRequiresBatteryNotLow(true).build()
        val request = OneTimeWorkRequestBuilder<ExternalOverlayRedrawWorker>()
            .setConstraints(constraints)
            .setInitialDelay(decision.delayMillis, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            uniqueWorkName = UNIQUE_REDRAW_WORK_NAME,
            existingWorkPolicy = ExistingWorkPolicy.KEEP,
            request = request,
        )
    }
}

class ExternalOverlayRedrawWorker(
    private val context: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(context, workerParams) {
    @Suppress("TooGenericExceptionCaught", "InjectDispatcher")
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            AppContainer.init(context)
            val threshold = AppContainer.userDataStore[Keys.BATTERY_THRESHOLD].first()
                ?: DEFAULT_BATTERY_THRESHOLD_PCT
            if (isBelowBatteryThreshold(context.getBatteryLevelPct(), threshold)) {
                Log.d(TAG, "Skipping external overlay redraw: battery below $threshold%")
                return@withContext Result.success()
            }
            AppContainer.saveScreensaver(context = context, showHint = false, step = false)
            Result.success()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Log.e(TAG, "Failed to redraw screensaver after external overlay update", exception)
            Result.failure()
        }
    }
}
