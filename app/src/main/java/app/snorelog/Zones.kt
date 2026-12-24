package app.snorelog

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar
import java.util.TimeZone

/**
 * Time-zone history of the phone: from time `ts` on, the phone was in zone `tz`.
 * Every night is drawn and counted in the zone it was recorded in, so travelling never shifts or splits old nights.
 * Data from before this history existed counts as recorded in the zone the phone had at the first start of 0.65;
 * nights recorded elsewhere can be corrected with [setRange].
 */
object Zones {
    @Volatile private var list: List<Pair<Long, TimeZone>> = emptyList()
    /** Changes whenever the history changes, so the screen knows to redraw. */
    @Volatile var version = 0; private set

    /** The zone the phone was in at [ts]. */
    fun at(ts: Long): TimeZone {
        val l = list
        if (l.isEmpty()) return TimeZone.getDefault()
        var z = l[0].second
        for ((t, tz) in l) { if (t <= ts) z = tz else break }
        return z
    }

    private fun set(rows: List<Pair<Long, String>>) {
        list = rows.sortedBy { it.first }.map { it.first to TimeZone.getTimeZone(it.second) }
        version++
    }

    fun load(ctx: Context) {
        val db = Db(ctx)
        try { set(db.zones()) } finally { db.close() }
    }

    /** Records the phone's zone if it changed. The very first time, all earlier data counts as recorded in it. */
    @Synchronized fun note(ctx: Context, id: String = TimeZone.getDefault().id) {
        val db = Db(ctx)
        try {
            val last = db.zones().maxByOrNull { it.first }
            if (last == null) db.addZone(0L, id)
            else if (last.second != id) {
                db.addZone(System.currentTimeMillis(), id)
                Diag.log(ctx, "time zone changed: ${last.second} -> $id")
            }
            set(db.zones())
        } finally { db.close() }
    }

    /** Marks the nights [fromKey]..[toKey] (inclusive) as recorded in zone [id]; nights after them keep their zone. */
    @Synchronized fun setRange(ctx: Context, fromKey: Int, toKey: Int, id: String) {
        val z = TimeZone.getTimeZone(id)
        val a = noon(z, fromKey)
        val b = noon(z, Night.keyOf(Night.cal(toKey).apply { add(Calendar.DAY_OF_MONTH, 1) }))
        val db = Db(ctx)
        try { db.setZoneRange(a, b, id, at(b).id); set(db.zones()) } finally { db.close() }
        Diag.log(ctx, "nights $fromKey-$toKey set to time zone $id")
    }

    /** 12:00 on the date of [key] in zone [z]. */
    fun noon(z: TimeZone, key: Int): Long = Calendar.getInstance(z).apply {
        clear(); set(key / 10000, (key / 100) % 100 - 1, key % 100, 12, 0)
    }.timeInMillis

    /** Zones the history has seen, newest first. */
    fun seen(): List<String> = list.reversed().map { it.second.id }.distinct()
}

/** Android announces zone changes (travel, manual change) even while the app is closed. */
class ZoneReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        if (i.action != Intent.ACTION_TIMEZONE_CHANGED) return
        TimeZone.setDefault(null) // re-read the system zone in case this process still has the old one
        Zones.note(ctx, i.getStringExtra("time-zone") ?: TimeZone.getDefault().id)
        Widget.update(ctx)
    }
}
