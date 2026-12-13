package app.snorelog

/** Newest first. Only the last 5 are shown. */
object Changelog {
    val items = listOf(
        "0.64" to "Ready for Android 16: the app now targets Android 16 and uses the current build tools. The Trends calendar greys out future days and no longer opens empty nights, and its arrows stop at the current month. The privacy screen keeps clear of the status bar and notch, and the permission request was updated to the current Android API.",
        "0.63.4" to "Works on phones with 16 KB memory pages (newer Android phones): the AI classifier now uses LiteRT, so Android no longer warns that the app is incompatible and the snore filter keeps working.",
        "0.63.3" to "Tonight's data shows while you sleep: an app left open since the morning kept showing the previous night, so new events only seemed to appear after disarming. Coming back to the app, or opening it from a notification or the widget, now moves to the night in progress. While recording, the timeline shows a \"now\" line at the live edge.",
        "0.63.2" to "Faster tab switching: changing tabs no longer reloads all data and rebuilds the lists when nothing changed. The app is now English only: the Polish translation and the Language setting were removed.",
        "0.63.1" to "Fixes: the back gesture closes the app at once (tapping a notification or the widget no longer stacks extra copies of the screen), a crash-recovery path could delete the last saved clip, restoring a backup could clash with the screen refresh, the get-up limit label showed 15 min for lower values, and Test mode is blocked while recording. Cleanup and export no longer pause the screen.",
        "0.63" to "Faster and smoother: the main screen no longer reloads and redraws everything every 3 seconds, only when something changed. Clip sizes are measured once, the database has an index (added automatically on first start), and the widget reads only the last two nights.",
        "0.62.4" to "The one-row widget is now just a moon icon (lit while armed) and the Arm/Stop button.",
        "0.62.3" to "Fix: the status in the one-row widget was cut off; it now shows one word (Off, Armed, Recording, Stopped).",
        "0.62.2" to "The one-row widget now shows a moon icon, the armed status and the Arm/Stop button instead of the minutes snored.",
        "0.62.1" to "Large font sizes: the date and month titles shrink to one line instead of breaking, and the Stats overview uses two columns so labels are not cut mid-word.",
        "0.62" to "The widget can now be resized down to one row (2x1) with the minutes snored and an Arm/Stop button; 2x2 and wider keep the extra details. Widget text shrinks to fit large font sizes, and the event list time column widens with the font size.",
        "0.61.1" to "Settings descriptions are much shorter; a few obvious ones were removed.",
        "0.61" to "New Clip quality setting (Settings > Storage): Normal, Small or Tiny, for smaller audio files.",
        "0.60.1" to "Fix: switching between Top 10, Episodes and Longest, expanding episodes and Show more are instant now.",
        "0.60" to "Fewer events: bursts closer than 6 s are merged into one event (Settings > Detection > Advanced, 3 s = off). Clips start 1 s before the trigger so the first snore is not cut off (adjustable or off). The events list opens on a Top 10 loudest view, with Episodes and Longest next to it, and the header shows the episode count. Snoring minutes and the score now count only the time the sound was above the trigger level, so merging events does not inflate them (old nights are recalculated once, and read slightly lower). The events CSV has a new snoring_s column.",
        "0.59.2" to "Removed the notification access again: Google Play Protect blocks installing apps that ask for it. Notification sounds are detected by the sound classifier again, and phone vibration by the motion sensor.",
        "0.59.1" to "After updating, the app asks once whether to ignore phone buzz and notification sounds, and explains the notification access it needs before Android's permission screen opens.",
        "0.59" to "Phone buzz and notification filter: notifications are now detected through Android's notification access (asked with an explanation when you switch the option on) instead of guessing from sound. Only the arrival time is used, never the content.",
        "0.58" to "Events list redesigned: nearby events are grouped into episodes with a small loudness bar chart, each clip shows its own waveform, and Loudest and Longest highlights sit on top. Chips switch between Episodes, Loudest and Longest.",
        "0.57" to "New option in Settings > Detection: ignore phone buzz and notification sounds. Clips that sound like a beep or ring, or start right after the phone vibrates, are rejected (kept 3 days for review).",
        "0.56.1" to "Fix: on battery the screen-off delay could stretch to almost an hour because the phone fell asleep during it, so recording started late. The delay is now exact.",
        "0.56" to "Old clips are deleted but the event records stay, so Stats and Trends keep their history. New \"Keep event data\" slider (up to forever); cleanup also runs when the app opens; nights whose records were deleted show \"No data\".",
        "0.55.4" to "Fix: the status text next to the Arm button has more room and can use two lines.",
        "0.55.3" to "Fix: the bottom bar is slimmer, and a battery icon next to the status shows that \"Also record on battery\" is on.",
        "0.55.2" to "Fix: the Stats period no longer overwrites the screen-off delay (which crashed Settings > Schedule); all sliders and the delay are kept in range. Please re-check the delay in Settings > Schedule.",
        "0.55.1" to "Stats: the change vs the previous period is a small badge next to the score; the Armed/Not armed status moved next to the Arm button so it is always visible.",
        "0.55" to "New Stats tab with averages, donuts, snoring by hour and weekday, loudness and tags against the score; Settings > Detection shows whether the phone is silent; removed (latest) from the date.",
        "0.54.1" to "Tags moved behind a tag icon next to the date; the playing event is highlighted in the Events list.",
        "0.54" to "Trends can show the sleep score; tags moved under the score; optional scroll to the playing event; dates follow the app language; shorter loudest-clip button; quieter easter egg.",
        "0.53" to "Play-safe cleanup: removed the overlay and battery-dialog permissions, Android cloud backup is off, a Battery Saver warning, and unused code removed.",
        "0.52.4" to "Timeline bar height now shows loudness and rescales to the visible part when you zoom; opacity shows how much of the time was snoring.",
        "0.52.3" to "Timeline bars are twice as fine and every bar can be tapped to play.",
        "0.52.2" to "Timeline now shows fixed time buckets: bar height is the share of time spent snoring.",
        "0.52.1" to "Timeline merges nearby events into snoring blocks; pause bands and the pause summary are hidden when pause detection is off.",
        "0.52" to "Redesigned suspected pauses (summary and tappable time chips that zoom the timeline) and a Material 3 style timeline chart.",
        "0.51.2" to "Score breakdown opens faster; the player can be closed with an x.",
        "0.51.1" to "Bugfix: Trends calendar no longer opens on an empty year; tapping a bar or a calendar day opens that night; double-tap on the timeline only zooms, a single tap plays.",
        "0.51" to "New OLED black theme and a High contrast option in Settings > Appearance.",
        "0.50" to "Export now shares three CSV files: nights summary, events and suspected breathing pauses.",
        "0.49" to "New sleep score based on the share of the night spent snoring; tap the score ring to see how it is made.",
        "0.48" to "Cleanup: removed leftover code and an unused CSV column.",
        "0.47" to "Backups skip rejected clips; new clips are about 1/3 smaller.",
        "0.46" to "Backup and restore to a ZIP file; labels no longer cut off.",
        "0.45" to "One setting for what unplugging does.",
        "0.44" to "One simpler \"Disarm when I get up\" setting.",
        "0.43" to "Fixes a crash introduced in 0.42.",
        "0.42" to "Health Connect watch data removed.",
        "0.41" to "Optional auto-disarm after your Clock alarm; tidier Settings.",
        "0.40" to "Credits and this changelog.",
        "0.39" to "Asks about background activity on first launch and when arming.",
        "0.38" to "Hidden easter egg: tap the score ring 7 times.",
        "0.37" to "AI classifier is always on; its switch is gone.",
        "0.36" to "Button to play the loudest clip of the night."
    )

    fun latest(): String = items.first().let { "Updated to v${it.first}: ${it.second}" }

    fun text(): String = items.take(5).joinToString("\n\n") { "v${it.first}\n${it.second}" }
}
