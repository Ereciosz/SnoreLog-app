package app.snorelog

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import java.util.concurrent.ConcurrentLinkedQueue

/** Times (ms) at which a notification that makes a sound or vibrates arrived. Only timestamps are kept, never any content. */
object NotifLog {
    val times = ConcurrentLinkedQueue<Long>()
    fun add(t: Long) { times.add(t); while (times.size > 50) times.poll() }
    fun near(t: Long, before: Long = 3000, after: Long = 3000) = times.any { it in (t - before)..(t + after) }
    fun granted(c: Context) = NotificationManagerCompat.getEnabledListenerPackages(c).contains(c.packageName)
}

class NotifListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification, rm: RankingMap) {
        try {
            if (sbn.packageName == packageName) return
            val f = sbn.notification.flags
            if (f and Notification.FLAG_GROUP_SUMMARY != 0 || f and Notification.FLAG_ONLY_ALERT_ONCE != 0) return
            val r = Ranking()
            if (!rm.getRanking(sbn.key, r)) return
            if (r.importance < NotificationManager.IMPORTANCE_DEFAULT) return // silent
            if (!r.matchesInterruptionFilter()) return // Do Not Disturb blocks it
            NotifLog.add(System.currentTimeMillis())
        } catch (_: Throwable) { }
    }
}
