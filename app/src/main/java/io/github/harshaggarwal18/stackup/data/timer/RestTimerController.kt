package io.github.harshaggarwal18.stackup.data.timer

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.harshaggarwal18.stackup.MainActivity
import io.github.harshaggarwal18.stackup.R
import io.github.harshaggarwal18.stackup.StackUpApp
import io.github.harshaggarwal18.stackup.core.TimeSource
import io.github.harshaggarwal18.stackup.data.db.dao.MetaDao
import io.github.harshaggarwal18.stackup.data.db.entity.RestTimerEntity
import io.github.harshaggarwal18.stackup.data.db.entity.TimerState
import io.github.harshaggarwal18.stackup.domain.timer.RestMath
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The single rest timer. State lives in the database so it survives the app being closed.
 * A plain (inexact, no special permission) alarm posts a notification if the app is in the background
 * when rest ends; in battery saver Android may deliver it late, and the screen always shows the true time left.
 */
class RestTimerController(private val context: Context, private val meta: MetaDao, private val time: TimeSource) {
    val state: Flow<RestTimerEntity> = meta.observeTimer().map { it ?: RestTimerEntity() }

    fun bootCount(): Int = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)

    fun remainingMs(t: RestTimerEntity) = RestMath.remainingMs(t, time.elapsedRealtime(), time.nowMillis(), bootCount())

    suspend fun start(sessionId: String?, setId: String?, seconds: Int) {
        if (seconds <= 0) return
        val t = RestMath.start(sessionId, setId, seconds * 1000L, time.elapsedRealtime(), time.nowMillis(), bootCount())
        meta.putTimer(t)
        schedule(t)
    }

    suspend fun pause() = update { RestMath.pause(it, time.elapsedRealtime(), time.nowMillis(), bootCount()) }
    suspend fun resume() = update { RestMath.resume(it, time.elapsedRealtime(), time.nowMillis(), bootCount()) }
    suspend fun adjust(seconds: Int) = update { RestMath.adjust(it, seconds * 1000L, time.elapsedRealtime(), time.nowMillis(), bootCount()) }
    suspend fun skip() = update { it.copy(state = TimerState.IDLE, pausedRemainingMs = null) }
    suspend fun markDone() = update { if (it.state == TimerState.RUNNING) it.copy(state = TimerState.DONE) else it }

    private suspend fun update(f: (RestTimerEntity) -> RestTimerEntity) {
        val t = f(meta.timer() ?: RestTimerEntity())
        meta.putTimer(t)
        if (t.state == TimerState.RUNNING) schedule(t) else cancel()
    }

    private fun pending(): PendingIntent = PendingIntent.getBroadcast(
        context, 7, Intent(context, RestDoneReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun schedule(t: RestTimerEntity) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val at = SystemClock.elapsedRealtime() + remainingMs(t)
        am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pending())
    }

    private fun cancel() {
        context.getSystemService(AlarmManager::class.java)?.cancel(pending())
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun canNotify(): Boolean = android.os.Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    companion object {
        const val CHANNEL = "rest_timer"
        const val NOTIFICATION_ID = 41

        /** True while an activity of this app is on screen. Set by MainActivity. */
        @Volatile var foreground = false

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL, "Rest timer", NotificationManager.IMPORTANCE_HIGH).apply {
                        description = "Tells you when your rest between sets is over"
                    },
                )
            }
        }
    }
}

/** Fires when rest should be over. Posts a notification only if the app is in the background. */
class RestDoneReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (RestTimerController.foreground) return
        val app = context.applicationContext as? StackUpApp ?: return
        val timer = app.container.restTimer
        if (!timer.canNotify()) return
        RestTimerController.ensureChannel(context)
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, RestTimerController.CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("Rest over")
            .setContentText("Time for your next set.")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(RestTimerController.NOTIFICATION_ID, n)
        } catch (_: SecurityException) {
            // Permission was withdrawn between the check and the post; nothing to show.
        }
    }
}
