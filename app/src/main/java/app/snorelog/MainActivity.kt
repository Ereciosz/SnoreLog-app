package app.snorelog

import android.Manifest
import android.app.NotificationManager
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.MediaStore
import android.util.TypedValue
import android.view.Gravity
import android.view.Menu
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.color.MaterialColors
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.max
import com.google.android.material.R as M

class MainActivity : AppCompatActivity() {
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    private val BODY = M.style.TextAppearance_Material3_BodyMedium
    private val TITLE = M.style.TextAppearance_Material3_TitleMedium
    private val LABEL = M.style.TextAppearance_Material3_LabelMedium

    private val TAGS = listOf("Alcohol", "Congestion", "Late meal", "Back sleeping", "Stress/tired")
    private val THEMES = listOf("System", "Light", "Dark", "OLED")
    private val ACCENTS = listOf("Orange", "Teal", "Violet", "Green")
    private val pages = ArrayList<View>()

    private lateinit var toolbar: MaterialToolbar
    private lateinit var toggleBtn: MaterialButton
    private lateinit var navTitle: TextView
    private lateinit var statsTv: TextView
    private lateinit var pauseBox: LinearLayout
    private lateinit var pageScroll: ScrollView
    private lateinit var trendTitle: TextView
    private lateinit var pauseStats: LinearLayout
    private lateinit var pauseChips: LinearLayout
    private var pauseClr = 0
    private lateinit var newTv: TextView
    private lateinit var newCard: View
    private lateinit var loudBtn: MaterialButton
    private lateinit var tagBtn: MaterialButton
    private lateinit var soundTv: TextView
    private var tagsNow: Set<String> = emptySet()
    private var rippleRes = 0
    private var loudClip: Ev? = null
    private lateinit var monthLabel: TextView
    private lateinit var statsBox: LinearLayout
    private var statsSig = ""
    private lateinit var batteryTv: TextView
    private lateinit var bannerCard: MaterialCardView
    private lateinit var statusTitle: TextView
    private lateinit var statusText: TextView
    private lateinit var bannerText: TextView
    private lateinit var playerCard: MaterialCardView
    private lateinit var miniBar: LinearLayout
    private var queue: List<Ev> = emptyList()
    private val openGroups = HashSet<Long>()
    private val expandedAll = HashSet<Long>()
    private val levelCache = HashMap<Long, FloatArray>()
    private val waves = HashMap<Long, WaveView>()
    private var evFilter = -1 // 0 Top 10, 1 episodes, 2 longest (loaded from settings)
    private var topN = 10
    private var epCount = 0
    private lateinit var aiLabel: TextView
    private lateinit var playerTitle: TextView
    private lateinit var playBtn: MaterialButton
    private lateinit var seek: Slider
    private lateinit var timeTv: TextView
    private lateinit var infoTv: TextView
    private lateinit var level: LevelView
    private lateinit var rejCard: MaterialCardView
    private var rootView: View? = null
    private lateinit var evHead: TextView
    private lateinit var rejHead: TextView
    private lateinit var rejBody: LinearLayout
    private var evOpen = false // the lists open when the user taps the header or starts playback
    private var rejOpen = false
    private var evCount = 0
    private var rejCount = 0
    private lateinit var rejList: LinearLayout
    private lateinit var storageTv: TextView
    private val backupOut = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip")) { uri -> if (uri != null) doBackup(uri) }
    private val backupIn = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) doRestore(uri) }
    private lateinit var ring: ScoreRing
    private var lastScore: Score.Result? = null
    private val showScoreInfo = Runnable {
        val r = lastScore ?: return@Runnable
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle(String.format(Locale.US, "Score %d", r.score))
            .setMessage(
                String.format(Locale.US, "Snoring: %.1f min of %.0f min recorded (%.0f%%): -%d points", r.snoreMin, r.recMin, r.pct, r.snorePenalty) + "\n" +
                String.format(Locale.US, "Loudness: 95th percentile peak %.0f dBFS: -%d points", r.p95, r.loudPenalty) + "\n\n" +
                "Score = 100 - 1.5 x snoring % - loudness penalty (up to 15). A 95th percentile peak of -40 dBFS or quieter costs nothing, -10 dBFS or louder costs 15.")
            .setPositiveButton("Close", null).show()
    }
    private lateinit var tl: TimelineView
    private lateinit var bars: BarChartView
    private lateinit var cal: CalendarView
    private lateinit var list: LinearLayout
    private lateinit var bottomNav: BottomNavigationView

    private var selected = 0
    /** True while the user is on the latest night (not browsing an older one): coming back to the app then moves to the night in progress. */
    private var followNow = true
    private fun showNight(k: Int) { selected = k; followNow = k == Night.key(System.currentTimeMillis()); cal.month = Night.cal(k) }
    /** The night key flips at 12:00. An instance kept in memory since the morning still showed last night, so tonight's events looked missing until the app restarted. */
    private fun catchUpNight() {
        val now = Night.key(System.currentTimeMillis())
        if (followNow && selected != now) showNight(now)
    }
    private var subOpen = -1
    private var tab = 0
    private lateinit var settingsHome: LinearLayout
    private var subPages: List<View> = emptyList()
    private var subTitles: List<String> = emptyList()
    private var subSummaries: () -> Unit = {}
    private val backCb = object : androidx.activity.OnBackPressedCallback(false) {
        override fun handleOnBackPressed() { openSub(-1) }
    }
    private var player: MediaPlayer? = null
    private var enhancer: android.media.audiofx.LoudnessEnhancer? = null
    private fun applyBoost(db: Int) {
        try { enhancer?.setTargetGain(db * 100) } catch (_: Throwable) {}
    }
    private var current: Ev? = null
    private val h = Handler(Looper.getMainLooper())
    private val askPerms = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        h.postDelayed({ startupDialogs() }, 500)
    }
    private val tick = object : Runnable { override fun run() { refresh(auto = true); h.postDelayed(this, 3000) } }
    private var dataSig = ""
    private val lenCache = HashMap<String, Long>()
    private val playTick = object : Runnable {
        override fun run() {
            val mp = player
            if (mp != null && mp.isPlaying) {
                seek.value = mp.currentPosition.toFloat().coerceIn(0f, seek.valueTo)
                timeTv.text = "${fmtMs(mp.currentPosition)} / ${fmtMs(mp.duration)}"
                if (mp.duration > 0) { level.cursor = mp.currentPosition.toFloat() / mp.duration; level.invalidate()
                    waves.values.forEach { it.progress = -1f }; current?.let { c -> waves[c.id]?.progress = level.cursor } }
            }
            h.postDelayed(this, 250)
        }
    }
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private val hmFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun fmtMs(ms: Int) = "%d:%02d".format(Locale.US, ms / 60000, (ms / 1000) % 60)
    private fun clr(attr: Int) = MaterialColors.getColor(this, attr, Color.GRAY)
    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()
    private fun tv(t: String, style: Int, color: Int? = null) = TextView(this).apply {
        text = t; setTextAppearance(style); if (color != null) setTextColor(color)
    }
    private fun sec(t: String) = tv(t.uppercase(), LABEL, clr(M.attr.colorOnSurfaceVariant)).apply { setPadding(0, 0, 0, dp(8)) }
    private fun col(vararg v: View) = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; v.forEach { addView(it) } }
    private fun card(vararg v: View) = MaterialCardView(this, null, M.attr.materialCardViewOutlinedStyle).apply {
        layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) }
        if (Look.contrast) { strokeWidth = dp(2); strokeColor = clr(M.attr.colorOutline) }
        addView(col(*v).apply { setPadding(dp(16), dp(14), dp(16), dp(14)) })
    }
    private fun button(t: String, outlined: Boolean = false, onClick: () -> Unit): MaterialButton {
        val b = if (outlined) MaterialButton(this, null, M.attr.materialButtonOutlinedStyle) else MaterialButton(this)
        b.text = t; b.setOnClickListener { onClick() }
        return b
    }
    private fun slider(lo: Float, hi: Float, init: Int, onChange: (Int) -> Unit) = Slider(this).apply {
        valueFrom = lo; valueTo = hi; stepSize = 1f; value = init.toFloat().coerceIn(lo, hi)
        addOnChangeListener { _, v, _ -> onChange(v.toInt()) }
    }
    private fun switch(t: String, on: Boolean, onChange: (Boolean) -> Unit) = MaterialSwitch(this).apply {
        text = t; isChecked = on; setOnCheckedChangeListener { _, v -> onChange(v) }
        setPadding(0, dp(6), 0, dp(6))
    }
    /** A switch whose sub-settings are shown only while it is on. */
    private fun gated(t: String, on: Boolean, onChange: (Boolean) -> Unit, vararg inner: View): View {
        val box = col(*inner).apply { visibility = if (on) View.VISIBLE else View.GONE }
        return col(switch(t, on) { onChange(it); box.visibility = if (it) View.VISIBLE else View.GONE }, box)
    }
    /** A collapsed section opened by an outlined button. */
    private fun fold(title: String, vararg inner: View): View {
        val box = col(*inner).apply { visibility = View.GONE }
        return col(button(title, true) { box.visibility = if (box.visibility == View.VISIBLE) View.GONE else View.VISIBLE }, box)
    }
    /** Keeps a button label on one line by shrinking it (10-14 sp) instead of cutting it with "...". */
    private fun fitText(b: MaterialButton) {
        b.maxLines = 1
        b.setPadding(dp(6), b.paddingTop, dp(6), b.paddingBottom)
        androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(b, 10, 14, 1, TypedValue.COMPLEX_UNIT_SP)
    }
    /** One line that shrinks (down to minDp) instead of wrapping; maxSp follows the system font size. */
    private fun fitLine(t: TextView, minDp: Int, maxSp: Int): TextView {
        t.maxLines = 1
        val fs = resources.configuration.fontScale.coerceIn(1f, 2f)
        androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(t, minDp, (maxSp * fs).toInt().coerceAtLeast(minDp + 1), 1, TypedValue.COMPLEX_UNIT_DIP)
        return t
    }
    private fun toggleGroup(labels: List<String>, sel: Int, onSel: (Int) -> Unit): MaterialButtonToggleGroup {
        val g = MaterialButtonToggleGroup(this)
        g.isSingleSelection = true; g.isSelectionRequired = true
        val ids = labels.map { View.generateViewId() }
        labels.forEachIndexed { i, l ->
            val b = MaterialButton(this, null, M.attr.materialButtonOutlinedStyle)
            b.id = ids[i]; b.text = l
            fitText(b)
            g.addView(b, LinearLayout.LayoutParams(0, WRAP, 1f))
        }
        g.check(ids[sel.coerceIn(0, labels.size - 1)])
        g.addOnButtonCheckedListener { _, id, checked -> if (checked) onSel(ids.indexOf(id)) }
        return g
    }

    override fun onCreate(b: Bundle?) {
        val st = Settings(this)
        Look.apply(this, st)
        super.onCreate(b)
        selected = Night.key(System.currentTimeMillis())
        val sub = clr(M.attr.colorOnSurfaceVariant)

        toolbar = MaterialToolbar(this).apply { title = "SnoreLog"; setNavigationOnClickListener { openSub(-1) } }
        onBackPressedDispatcher.addCallback(this, backCb)

        // ---- Night page
        bannerText = tv("", BODY)
        bannerCard = card(sec("Monitoring stopped"), bannerText,
            button("Dismiss", true) { st.armed = false; refresh() }).apply { visibility = View.GONE }
        newTv = tv("", LABEL)
        newCard = card(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(newTv, LinearLayout.LayoutParams(0, WRAP, 1f))
            addView(button("\u2715", true) { newCard.visibility = View.GONE }.apply { minWidth = 0; minimumWidth = 0 })
        }).apply { visibility = View.GONE }
        navTitle = fitLine(tv("", TITLE).apply { gravity = Gravity.CENTER }, 11, 16)
        tagBtn = MaterialButton(this, null, M.attr.materialButtonOutlinedStyle).apply {
            setIconResource(R.drawable.ic_tag); iconPadding = 0; minWidth = 0; minimumWidth = 0
            setPadding(dp(14), paddingTop, dp(14), paddingBottom)
            contentDescription = "Tags for this night"
            setOnClickListener { tagsDialog() }
        }
        val nav = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(12), 0, 0)
            addView(button("<", true) { shift(-1) })
            addView(navTitle, LinearLayout.LayoutParams(0, WRAP, 1f))
            addView(tagBtn, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginEnd = dp(8) })
            addView(button(">", true) { shift(1) })
        }
        ring = ScoreRing(this)
        ring.setOnClickListener {
            ring.removeCallbacks(showScoreInfo)
            if (!Egg.tap(this)) ring.postDelayed(showScoreInfo, 350)
        }
        loudBtn = button("", true) { loudClip?.let { load(it) } }.apply { visibility = View.GONE }
        statsTv = tv("", BODY).apply { setLineSpacing(0f, 1.3f) }
        val top = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(ring)
            addView(statsTv, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(16) })
        }
        tl = TimelineView(this).apply { onPick = { e -> load(e) } }
        pauseClr = Color.parseColor(if (!Look.night) (if (Look.contrast) "#006064" else "#00838F") else "#26C6DA")
        pauseStats = LinearLayout(this).apply { setPadding(0, dp(4), 0, dp(8)) }
        pauseChips = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        pauseBox = col(
            tv("Suspected pauses (>=10 s)".uppercase(), LABEL, pauseClr).apply { setPadding(0, dp(16), 0, 0) },
            pauseStats,
            HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(pauseChips) },
            tv("Tap a time to zoom the timeline to it.", LABEL, clr(M.attr.colorOnSurfaceVariant)).apply { setPadding(0, dp(4), 0, 0) }
        ).apply { visibility = View.GONE }
        val selColor = clr(M.attr.colorSecondaryContainer)
        playerTitle = tv("", TITLE)
        infoTv = tv("", LABEL, sub).apply { setPadding(0, dp(4), 0, dp(8)) }
        level = LevelView(this).apply { onSeek = { f -> player?.let { mp -> mp.seekTo((f * mp.duration).toInt()); cursor = f; invalidate() } } }
        playBtn = button("Play") { togglePlay() }
        seek = Slider(this).apply {
            valueFrom = 0f; valueTo = 1f; value = 0f
            addOnChangeListener { _, v, fromUser -> if (fromUser) player?.seekTo(v.toInt()) }
        }
        timeTv = tv("0:00 / 0:00", BODY, sub)
        val clipActions = LinearLayout(this).apply {
            addView(button("Share", true) { current?.let { shareClip(it) } }.also { fitText(it) }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dp(8) })
            addView(button("Save to Downloads", true) { current?.let { saveClip(it) } }.also { fitText(it) }, LinearLayout.LayoutParams(0, WRAP, 1f))
        }
        val delBtn = button("Delete clip", true) { current?.let { confirmDelete(listOf(it)) } }
        playerCard = card(sec("Player"), playerTitle, infoTv, level, clipActions, delBtn).apply { visibility = View.GONE }
        miniBar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), dp(4), dp(16), dp(4)); visibility = View.GONE
            setBackgroundColor(clr(M.attr.colorSurfaceContainer))
            addView(playBtn, LinearLayout.LayoutParams(WRAP, WRAP))
            addView(seek, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(8); marginEnd = dp(8) })
            addView(timeTv, LinearLayout.LayoutParams(WRAP, WRAP))
            addView(button("\u2715", true) { closePlayer() }.apply { minWidth = 0; minimumWidth = 0; contentDescription = "Close player" },
                LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(8) })
        }
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        rejList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        rejHead = tv("", TITLE, clr(M.attr.colorPrimary)).apply { setPadding(0, dp(4), 0, dp(4)); setOnClickListener { rejOpen = !rejOpen; heads() } }
        rejBody = col(tv("Clips the filters dropped. If real snoring is here, lower the thresholds or switch a filter off.", LABEL, sub), rejList)
        rejCard = card(rejHead, rejBody).apply { visibility = View.GONE }
        evHead = tv("", TITLE, clr(M.attr.colorPrimary)).apply { setPadding(0, dp(4), 0, dp(4)); setOnClickListener { evOpen = !evOpen; heads() } }
        // The status now sits left of the Arm button (always visible, same row height as the button).
        statusTitle = tv("", M.style.TextAppearance_Material3_LabelLarge).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f) }
        statusText = tv("", LABEL, sub).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END; setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f); setLineSpacing(0f, 0.95f) }
        val nightPage = col(newCard, bannerCard, nav, card(top, loudBtn), card(sec("Timeline"), tl, tv("Pinch to zoom, tap a bar to play it.", LABEL, clr(M.attr.colorOnSurfaceVariant)), pauseBox),
            playerCard, card(evHead, list), rejCard)

        // ---- Trends page
        bars = BarChartView(this).apply { onPick = { showNight(it); refresh() } }
        cal = CalendarView(this).apply {
            month = Night.cal(this@MainActivity.selected)
            onPick = { showNight(it); bottomNav.selectedItemId = 0 }
        }
        monthLabel = fitLine(tv("", TITLE).apply { gravity = Gravity.CENTER }, 11, 16)
        val monthNav = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(button("<", true) { cal.month.add(Calendar.MONTH, -1); refresh() })
            addView(monthLabel, LinearLayout.LayoutParams(0, WRAP, 1f))
            addView(button(">", true) {
                val now = Night.cal(Night.key(System.currentTimeMillis()))
                if (cal.month.get(Calendar.YEAR) * 12 + cal.month.get(Calendar.MONTH) < now.get(Calendar.YEAR) * 12 + now.get(Calendar.MONTH)) {
                    cal.month.add(Calendar.MONTH, 1); refresh()
                }
            })
        }
        trendTitle = sec("Last 14 nights - minutes of snoring")
        val metricGroup = ChipGroup(this).apply { isSingleSelection = true; isSelectionRequired = true }
        listOf("Snoring min" to false, "Sleep score" to true).forEach { (label, isScore) ->
            metricGroup.addView(Chip(this).apply {
                text = label; isCheckable = true; isChecked = st.trendScore == isScore
                chipBackgroundColor = ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(selColor, Color.TRANSPARENT))
                setOnClickListener { st.trendScore = isScore; refresh() }
            })
        }
        val trendsPage = col(card(trendTitle, metricGroup, bars),
            card(sec("Calendar"), monthNav, cal))

        // ---- Stats page (the cards are rebuilt by fillStats when the data or the period changes)
        statsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val rangeGroup = ChipGroup(this).apply { isSingleSelection = true; isSelectionRequired = true }
        listOf("7 days" to 7, "30 days" to 30, "90 days" to 90, "All" to 0).forEach { (label, d) ->
            rangeGroup.addView(Chip(this).apply {
                text = label; isCheckable = true; isChecked = st.statsDays == d
                chipBackgroundColor = ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(selColor, Color.TRANSPARENT))
                setOnClickListener { st.statsDays = d; refresh() }
            })
        }
        val statsPage = col(card(sec("Period"), rangeGroup), statsBox)

        // ---- Settings page
        val marginLabel = tv("", BODY)
        fun mText(v: Int) { marginLabel.text = "Trigger: room noise + $v dB (lower = more sensitive)" }
        mText(st.margin)
        val gapLabel = tv("", BODY)
        fun gText(v: Int) { gapLabel.text = if (v <= 3) "Merge gap: off (3 s)" else "Merge snoring bursts closer than $v s into one event" }
        gText(st.mergeGap)
        val preLabel = tv("", BODY)
        fun pText(v: Int) { preLabel.text = if (v == 0) "Pre-roll: off" else "Start each clip %.1f s before the trigger".format(Locale.US, v / 2.0) }
        pText(st.preRoll)
        val alarmLabel = tv("", BODY).apply { setPadding(0, dp(12), 0, 0) }
        fun lText(v: Int) { alarmLabel.text = "I am up when the screen stays on for $v min" }
        lText(st.alarmLimit)
        val heatLabel = tv("", BODY).apply { setPadding(0, dp(8), 0, 0) }
        fun hText(v: Int) { heatLabel.text = "Pause at battery temperature $v \u00B0C (resumes at ${v - 4} \u00B0C)" }
        hText(st.heatLimit)
        aiLabel = tv("", BODY)
        fun iText(v: Int) { aiLabel.text = "AI score needed: ${"%.2f".format(Locale.US, v / 100.0)}" }
        iText(st.aiPct)
        val floorLabel = tv("", BODY).apply { setPadding(0, dp(8), 0, 0) }
        fun fText(v: Int) { floorLabel.text = "Stop recording below $v% battery" }
        fText(st.batteryFloor)
        val delayLabel = tv("", BODY).apply { setPadding(0, dp(8), 0, 0) }
        fun dText(v: Int) { delayLabel.text = if (v == 0) "Start immediately when the screen turns off" else "Start $v min after the screen turns off" }
        dText(st.screenDelay)
        val hasModel = try { assets.open("yamnet.tflite").close(); true } catch (e: Exception) { false }
        val pi = try { packageManager.getPackageInfo(packageName, 0) } catch (e: Exception) { null }
        val versionName = pi?.versionName ?: "?"
        val aboutText = "Version $versionName (build ${if (pi != null) androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(pi) else 0})\n" +
            (if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) "Debug build\n" else "") +
            "Package $packageName\n" +
            "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}\n" +
            (if (hasModel) "AI classifier model: included" else "AI classifier model: not in this build")
        val modelStatus = if (hasModel) "Model: included in this build." else "Model: not in this build (filter is skipped)."
        batteryTv = tv("", LABEL, sub).apply { setPadding(0, dp(8), 0, dp(8)) }
        soundTv = tv("", BODY).apply { setPadding(0, 0, 0, dp(4)) }
        storageTv = tv("", BODY).apply { setPadding(0, 0, 0, dp(8)) }
        val boostLabel = tv("", BODY)
        fun bText(v: Int) { boostLabel.text = "Playback boost: +$v dB" }
        bText(st.boostDb)
        val retLabel = tv("", BODY)
        val dataLabel = tv("", BODY)
        val dataSteps = intArrayOf(1, 30, 60, 90, 180, 365, 0)
        fun dText() {
            val d = st.dataKeep
            dataLabel.text = if (d == 0) "Keep event data: forever" else if (d == 1) "Keep event data: as long as the clips"
                else "Keep event data for ${maxOf(d, st.retention)} days"
        }
        val qualLabel = tv("", BODY)
        fun qText(v: Int) { qualLabel.text = "Clip quality: " + arrayOf("Normal (16 kbps)", "Small (12 kbps)", "Tiny (8 kbps)")[v] }
        qText(st.audioQ)
        fun rText(v: Int) { retLabel.text = "Keep audio clips for $v days"; dText() }
        rText(st.retention)
        val disclaimer = tv("Pause detection is not a medical device. It marks silences of 10-90 s between loud breathing. If you or a partner notice choking or gasping, or you are very sleepy by day, see a doctor.", BODY, sub)
        val alarmSl = slider(5f, 60f, st.alarmLimit) { st.alarmLimit = it; lText(it) }
        fun page(vararg v: View) = col(*v).apply { visibility = View.GONE }
        val subPages = listOf(
            page(card(
                tv("Theme", BODY),
                toggleGroup(THEMES, st.themeMode) { st.themeMode = it; AppCompatDelegate.setDefaultNightMode(Look.delegateMode(it)); recreate() },
                tv("OLED: pure black background, saves power on OLED screens.", LABEL, sub).apply { setPadding(0, dp(4), 0, 0) },
                switch("High contrast", st.contrast) { st.contrast = it; recreate() }.apply { setPadding(0, dp(12), 0, dp(2)) },
                tv("Pure black or white background, bold outlines and maximum text contrast. Replaces dynamic colours.", LABEL, sub),
                switch("Dynamic colours (Android 12+)", st.dynamic) { st.dynamic = it; recreate() }.apply { isEnabled = !st.contrast },
                tv("Accent colour (used when dynamic colours are off)", BODY).apply { setPadding(0, dp(8), 0, dp(4)) },
                toggleGroup(ACCENTS, st.accent) { st.accent = it; recreate() },
                switch("Scroll to the playing event", st.scrollToEvent) { st.scrollToEvent = it }.apply { setPadding(0, dp(16), 0, dp(2)) },)),
            page(card(
                gated("Disarm when I get up", st.alarmOn, { st.alarmOn = it },
                    tv("Starts counting from your next alarm.", LABEL, sub),
                    alarmLabel, alarmSl,
                    tv("A ringing alarm keeps the screen on, so use 15 min or more.", LABEL, sub)),
                tv("When I unplug the phone", BODY).apply { setPadding(0, dp(12), 0, dp(4)) },
                toggleGroup(listOf("Pause", "After alarm", "Always"), st.unplugMode) { st.unplugMode = it },
                tv("Pause: recording resumes when you plug in again. After alarm: unplugging after your alarm disarms (needs Disarm when I get up). Always: any unplug disarms.", LABEL, sub),
                gated("Record only while the screen is off", st.screenOffOnly, { st.screenOffOnly = it },
                    tv("Pauses while the screen is on (YouTube, reading) and resumes after the delay below once it turns off.", LABEL, sub),
                    delayLabel, slider(0f, 10f, st.screenDelay) { st.screenDelay = it; dText(it) }),
                fold("Advanced",
                    gated("Also record on battery", st.batteryMode, { st.batteryMode = it },
                        tv("Experimental. Records without a charger, costs battery.", LABEL, sub),
                        floorLabel, slider(10f, 60f, st.batteryFloor) { st.batteryFloor = it; fText(it) }),
                    tv("Battery mode keeps recording after an unplug until the battery floor.", LABEL, sub)))),
            page(card(
                tv("Phone sounds", TITLE),
                soundTv,
                tv("Notification sounds and vibration can be recorded as snoring. While monitoring, put the phone on silent or use Do Not Disturb or your phone's bedtime mode. Alarms normally still ring, but check that yours is allowed.", LABEL, sub),
                button("Open sound settings", true) { openSoundSettings() }),
                card(
                button("Test mode (live meter)", true) {
                    // both cannot use the microphone at once: the screen in front wins and the night recording gets silence
                    if (RecorderService.recording) toast("Test mode is not available while recording")
                    else startActivity(Intent(this, LiveActivity::class.java))
                },
                aiLabel.apply { setPadding(0, dp(12), 0, 0) }, slider(5f, 90f, st.aiPct) { st.aiPct = it; iText(it) },
                tv("Higher drops more noise, maybe some real snoring.", LABEL, sub),
                boostLabel.apply { setPadding(0, dp(12), 0, 0) }, slider(0f, 30f, st.boostDb) { st.boostDb = it; bText(it); applyBoost(it) },
                fold("Advanced",
                    marginLabel.apply { setPadding(0, dp(12), 0, 0) }, slider(4f, 24f, st.margin) { st.margin = it; mText(it) },
                    gapLabel.apply { setPadding(0, dp(12), 0, 0) }, slider(3f, 10f, st.mergeGap) { st.mergeGap = it; gText(it) },
                    tv("Joins nearby snores into one event.", LABEL, sub),
                    preLabel.apply { setPadding(0, dp(12), 0, 0) }, slider(0f, 6f, st.preRoll) { st.preRoll = it; pText(it) },
                    tv("Keeps audio from before the trigger.", LABEL, sub),
                    switch("Detect farts (for fun)", st.fart) { st.fart = it },
                    tv("Experimental, for fun. Fart clips are kept like normal clips.", LABEL, sub),
                    switch("Ignore phone buzz and notification sounds", st.ignoreAlerts) { st.ignoreAlerts = it },
                    tv("Drops clips caused by phone vibration or notification sounds.", LABEL, sub),
                    switch("Vibrate after 15 s of continuous snoring", st.nudge) { st.nudge = it },
                    switch("Suspected breathing-pause detection (experimental)", st.apnea) { st.apnea = it },
                    tv("Changes apply at the next start.", LABEL, sub).apply { setPadding(0, dp(8), 0, 0) },
                    tv("On-device AI checks each event and drops non-snoring.\n$modelStatus", LABEL, sub)))),
            page(card(
                gated("Pause recording when the phone is hot", st.heatGuard, { st.heatGuard = it },
                    heatLabel, slider(36f, 50f, st.heatLimit) { st.heatLimit = it; hText(it) },
                    tv("Pauses on severe overheating, resumes after cooling.", LABEL, sub))),
                card(
                button("Notification sounds and channels", true) { openNotificationSettings() },
                switch("Watchdog alert", st.watchdog) { st.watchdog = it },
                tv("Warns you if monitoring stopped.", LABEL, sub),
                batteryTv,
                button("Allow background activity", true) { requestIgnoreBattery() },
                button("Open app battery settings", true) { openAppSettings() }),
                card(
                button("Bedside mode (screen stays on, black)", true) { startActivity(Intent(this, BedsideActivity::class.java)) },
                tv("Optional, strongest protection: keeps the app visible all night with a black, dimmed screen. Uses a little battery on OLED. Long-press the screen to exit.", LABEL, sub)),
                card(tv("The persistent notification keeps the service in the foreground, but the phone's battery manager can still stop it. Set Battery to Unrestricted for this app. After a reboot, arm again.", LABEL, sub))),
            page(card(storageTv,
                switch("Automatic cleanup", st.autoClean) { st.autoClean = it },
                tv("When off, nothing is deleted by itself and only \"Clean up now\" removes old clips.", LABEL, sub),
                retLabel, slider(1f, 30f, st.retention) { st.retention = it; rText(it) },
                qualLabel.apply { setPadding(0, dp(12), 0, 0) }, slider(0f, 2f, st.audioQ) { st.audioQ = it; qText(it) },
                tv("Smaller files, duller sound. Applies to new recordings.", LABEL, sub),
                dataLabel, slider(0f, 6f, dataSteps.indexOf(st.dataKeep).let { if (it < 0) 6 else it }) { st.dataKeep = dataSteps[it]; dText() },
                tv("Old clips are deleted, event records stay for Stats.", LABEL, sub),
                switch("Keep rejected clips for review (3 days)", st.keepRej) { st.keepRej = it },
                button("Clean up now", true) { bg({ val d = Db(this); try { d.purge(st.retention, st.dataKeep, 3) } finally { d.close() } }) { refresh(); toast("Done") } },
                button("Delete rejected clips", true) { bg({ val d = Db(this); try { d.deleteRejected() } finally { d.close() } }) { refresh(); toast("Deleted") } }),
                card(
                    tv("Backup", TITLE),
                    tv("Saves everything to one ZIP. Restoring replaces all data.", LABEL, sub),
                    button("Back up to ZIP", true) { backupOut.launch("SnoreLog_backup_" + SimpleDateFormat("yyyyMMdd", Locale.US).format(Date()) + ".zip") },
                    button("Restore from ZIP", true) { confirmRestore() },
                    button("Export CSV", true) { export() }),
                card(
                    tv("Time zones", TITLE),
                    tv("Each night shows the clock times of the place it was recorded, so travelling never shifts it. Nights recorded before version 0.65 count as recorded in the phone's time zone at the time of the update.", LABEL, sub),
                    button("Nights recorded in another time zone", true) { pastZoneDialog() })),
            page(card(
                tv("SnoreLog", TITLE),
                tv(aboutText, BODY, sub).apply { setLineSpacing(0f, 1.3f); setPadding(0, dp(4), 0, 0) },
                button("What's new", true) { changelogDialog() },
                button("Healthy sleep habits (website)", true) {
                    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://sleepeducation.org/healthy-sleep/healthy-sleep-habits/"))) } catch (_: Exception) { toast("Not available on this phone") }
                },
                button("View event log", true) { showLog() },
                button("Share event log", true) { shareLog() },
                tv("Made with Claude by Erecik \u2665", BODY).apply {
                    setPadding(0, dp(12), 0, 0); gravity = Gravity.CENTER
                    setOnClickListener { try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://claude.ai"))) } catch (_: Exception) {} }
                }),
                card(
                tv("Privacy", TITLE),
                tv("Audio is recorded and analysed on this phone only. SnoreLog has no internet access and sends nothing anywhere. Clips and statistics stay in the app's own storage until you delete them or they expire.", BODY, sub).apply { setLineSpacing(0f, 1.3f) },
                button("Full privacy text", true) { startActivity(Intent(this, PrivacyActivity::class.java)) }),
                card(
                tv("Not a medical device", TITLE),
                disclaimer),
                card(
                tv("Open-source components", TITLE),
                tv("Material Components for Android, AndroidX, LiteRT (TensorFlow Lite) and the YAMNet audio model (Google) are used under the Apache License 2.0.", BODY, sub).apply { setLineSpacing(0f, 1.3f) }))
        )
        subPages.forEach { it.visibility = View.GONE }
        val subTitles = listOf("Appearance", "Schedule", "Detection", "Reliability", "Storage & data", "About")
        val subSums = subTitles.map { tv("", LABEL, sub) }
        subSummaries = {
            val on = { b: Boolean -> (if (b) "on" else "off") }
            subSums[0].text = String.format(Locale.US, "%s theme, dynamic colours %s", (THEMES[st.themeMode.coerceIn(0, THEMES.size - 1)]), on(st.dynamic && !st.contrast)) + (if (st.contrast) ", " + "high contrast" else "")
            subSums[1].text = String.format(Locale.US, "Alarm disarm %s, screen-off only %s", on(st.alarmOn), on(st.screenOffOnly))
            subSums[2].text = String.format(Locale.US, "Trigger +%d dB, AI score %.2f", st.margin, st.aiPct / 100.0)
            subSums[3].text = String.format(Locale.US, "Watchdog %s, bedside mode, battery settings", on(st.watchdog))
            subSums[4].text = String.format(Locale.US, "Keep %d days, rejected clips %s", st.retention, on(st.keepRej))
            subSums[5].text = String.format(Locale.US, "Version %s, privacy, log, licences", versionName)
        }
        subSummaries()
        settingsHome = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            subTitles.forEachIndexed { i, t ->
                addView(MaterialCardView(this@MainActivity, null, M.attr.materialCardViewOutlinedStyle).apply {
                    layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) }
                    isClickable = true; isFocusable = true
                    setOnClickListener { openSub(i) }
                    addView(LinearLayout(this@MainActivity).apply {
                        gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), dp(16), dp(16), dp(16))
                        addView(col(tv(t, TITLE), subSums[i]), LinearLayout.LayoutParams(0, WRAP, 1f))
                        addView(tv(">", TITLE, clr(M.attr.colorPrimary)))
                    })
                })
            }
        }
        this.subPages = subPages; this.subTitles = subTitles
        val settingsPage = col(settingsHome, *subPages.toTypedArray())

        pages.addAll(listOf(nightPage, trendsPage, settingsPage, statsPage))
        val content = col(nightPage, trendsPage, settingsPage, statsPage).apply { setPadding(dp(16), dp(4), dp(16), dp(16)) }
        val scroll = ScrollView(this).apply { addView(content); isVerticalScrollBarEnabled = false }.also { pageScroll = it }

        toggleBtn = button("Arm monitoring") { onToggle() }.apply { minHeight = dp(44); cornerRadius = dp(22) }
        fitText(toggleBtn)
        val actionBar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(clr(M.attr.colorSurfaceContainer))
            addView(View(this@MainActivity).apply { setBackgroundColor(clr(M.attr.colorOutlineVariant)) }, LinearLayout.LayoutParams(MATCH, dp(1)))
            addView(LinearLayout(this@MainActivity).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(6), dp(16), dp(6))
                addView(col(statusTitle, statusText).apply { gravity = Gravity.CENTER_VERTICAL }, LinearLayout.LayoutParams(0, WRAP, 3f).apply { marginEnd = dp(10) })
                addView(toggleBtn, LinearLayout.LayoutParams(0, WRAP, 2f))
            }, LinearLayout.LayoutParams(MATCH, WRAP))
        }
        toggleBtn.strokeWidth = dp(2); toggleBtn.strokeColor = ColorStateList.valueOf(clr(M.attr.colorPrimary))

        bottomNav = BottomNavigationView(this).apply {
            menu.add(Menu.NONE, 0, Menu.NONE, "Night").setIcon(R.drawable.ic_night)
            menu.add(Menu.NONE, 1, Menu.NONE, "Trends").setIcon(R.drawable.ic_trends)
            menu.add(Menu.NONE, 3, Menu.NONE, "Stats").setIcon(R.drawable.ic_stats)
            menu.add(Menu.NONE, 2, Menu.NONE, "Settings").setIcon(R.drawable.ic_settings)
            setOnItemSelectedListener { showTab(it.itemId); true }
            // Slimmer bar than the Material default (80 dp).
            minimumHeight = dp(56); itemPaddingTop = dp(6); itemPaddingBottom = dp(6); itemActiveIndicatorHeight = dp(28)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(toolbar, LinearLayout.LayoutParams(MATCH, WRAP))
            addView(scroll, LinearLayout.LayoutParams(MATCH, 0, 1f))
            addView(miniBar, LinearLayout.LayoutParams(MATCH, WRAP))
            addView(actionBar)
            addView(bottomNav, LinearLayout.LayoutParams(MATCH, WRAP))
        }
        setContentView(root)
        rootView = root
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, i ->
            val s = i.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(0, s.top, 0, s.bottom); i
        }
        showTab(0)
        Diag.log(this, "app opened; last process exit: " + exitInfo().trim())
        // Notifications only need asking on Android 13+; older versions allow them by default
        val need = listOfNotNull(Manifest.permission.RECORD_AUDIO,
            if (Build.VERSION.SDK_INT >= 33) Manifest.permission.POST_NOTIFICATIONS else null)
            .filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (need.isNotEmpty()) askPerms.launch(need.toTypedArray())
        else h.postDelayed({ startupDialogs() }, 1500)
    }

    // singleTask: notifications and the widget bring this one instance back instead of stacking copies
    // (each copy needed its own back gesture before the app closed)
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        followNow = true; catchUpNight() // a notification or the widget means "show me tonight"
        if (tab != 0) bottomNav.selectedItemId = 0 else refresh()
    }

    // The whole UI is built in code and refreshed from the database, so view state is never restored.
    // Restoring it crashed (ClassCastException in CompoundButton) when the system recreated the activity.
    override fun onRestoreInstanceState(savedInstanceState: Bundle) { }

    /** Common zones for correcting nights from before the time-zone history existed. */
    private val commonZones = listOf("Pacific/Honolulu", "America/Anchorage", "America/Los_Angeles", "America/Denver", "America/Phoenix",
        "America/Chicago", "America/Mexico_City", "America/New_York", "America/Toronto", "America/Halifax", "America/Sao_Paulo",
        "America/Argentina/Buenos_Aires", "Atlantic/Azores", "Europe/London", "Europe/Lisbon", "Europe/Dublin", "Europe/Paris",
        "Europe/Berlin", "Europe/Warsaw", "Europe/Madrid", "Europe/Rome", "Europe/Athens", "Europe/Helsinki", "Europe/Kyiv",
        "Europe/Istanbul", "Africa/Cairo", "Africa/Johannesburg", "Europe/Moscow", "Asia/Dubai", "Asia/Karachi", "Asia/Kolkata",
        "Asia/Bangkok", "Asia/Singapore", "Asia/Shanghai", "Asia/Seoul", "Asia/Tokyo", "Australia/Perth", "Australia/Sydney",
        "Pacific/Auckland")

    /** Pick a range of past nights, then the zone they were recorded in. */
    private fun pastZoneDialog() {
        val picker = com.google.android.material.datepicker.MaterialDatePicker.Builder.dateRangePicker()
            .setTitleText("Nights recorded elsewhere")
            .setCalendarConstraints(com.google.android.material.datepicker.CalendarConstraints.Builder()
                .setValidator(com.google.android.material.datepicker.DateValidatorPointBackward.now()).build())
            .build()
        picker.addOnPositiveButtonClickListener { r ->
            val a = r.first ?: return@addOnPositiveButtonClickListener; val b = r.second ?: a
            // the picker returns UTC midnights of the chosen dates
            fun keyOf(ms: Long) = Night.keyOf(Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = ms })
            pickZone(keyOf(a), keyOf(b))
        }
        picker.show(supportFragmentManager, "zones")
    }

    private fun pickZone(from: Int, to: Int) {
        val now = System.currentTimeMillis()
        val ids = (Zones.seen() + commonZones).distinct().map { TimeZone.getTimeZone(it) }
            .sortedBy { it.getOffset(now) }
        fun label(z: TimeZone): String {
            val o = z.getOffset(Night.startMs(from)) / 60000
            val off = "UTC" + (if (o < 0) "\u2212" else "+") + (Math.abs(o) / 60) + (if (o % 60 != 0) ":%02d".format(Locale.US, Math.abs(o) % 60) else "")
            return z.id.substringAfterLast('/').replace('_', ' ') + "  ($off)"
        }
        val dFmt = SimpleDateFormat("d MMM yyyy", Locale.ENGLISH)
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle("Time zone, " + dFmt.format(Night.cal(from).time) + (if (to != from) " \u2013 " + dFmt.format(Night.cal(to).time) else ""))
            .setItems(ids.map { label(it) }.toTypedArray()) { _, i ->
                bg({ Zones.setRange(this, from, to, ids[i].id) }) { refresh(); toast("Updated") }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private var startupDone = false
    /** First launch: battery/background advice. Runs once per process. */
    private fun startupDialogs() {
        if (startupDone) return
        startupDone = true
        val st = Settings(this)
        val code = try { androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(packageManager.getPackageInfo(packageName, 0)).toInt() } catch (e: Exception) { 0 }
        val upgraded = st.battIntro && st.lastVer != code   // not a fresh install
        st.lastVer = code
        val rest = {
            if (!st.battIntro && !ignoringBattery()) { st.battIntro = true; batteryDialog() }
            else st.battIntro = true
        }
        if (upgraded) { newTv.text = Changelog.latest(); newCard.visibility = View.VISIBLE }
        rest()
    }

    private fun changelogDialog() {
        val t = TextView(this).apply { text = Changelog.text(); setPadding(dp(24), dp(8), dp(24), dp(8)); textSize = 15f; setLineSpacing(0f, 1.2f) }
        val sv = android.widget.ScrollView(this).apply { addView(t) }
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle("What's new")
            .setView(sv)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun ignoringBattery() = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

    private fun batteryDialog() {
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle("Keep monitoring alive")
            .setMessage("To record all night, Android must not stop SnoreLog in the background. Tap Open settings, then choose Battery > Unrestricted. Without it the phone may end monitoring during the night.")
            .setPositiveButton("Open settings") { _, _ -> openAppSettings() }
            .setNeutralButton("Don't remind me") { _, _ -> Settings(this).battNever = true }
            .setNegativeButton("Not now", null)
            .show()
    }

    private var cleaned = false
    override fun onResume() {
        super.onResume(); Zones.note(this); catchUpNight(); tick.run(); playTick.run()
        if (!cleaned) { // clean up once per app start, not only when a recording starts
            cleaned = true
            val st = Settings(this)
            if (st.autoClean) bg({ val d = Db(this); try { d.purge(st.retention, st.dataKeep, 3) } finally { d.close() } }) { refresh() }
        }
    }
    override fun onPause() {
        super.onPause()
        h.removeCallbacks(tick); h.removeCallbacks(playTick)
        player?.takeIf { it.isPlaying }?.pause()
        playBtn.text = "Play"
    }
    override fun onDestroy() { super.onDestroy(); enhancer?.release(); enhancer = null; player?.release(); player = null }

    private fun showTab(i: Int) {
        tab = i
        if (::miniBar.isInitialized) miniBar.visibility = if (i == 0 && player != null) View.VISIBLE else View.GONE
        pages.forEachIndexed { j, p -> p.visibility = if (j == i) View.VISIBLE else View.GONE }
        if (i != 2) subOpen = -1
        openSub(subOpen)
        // the data does not change by switching tabs: reload only if it did, otherwise reuse what is loaded
        refresh(auto = true)
        if (i == 3) statsData?.let { (st, a, b, c, d) -> fillStats(st, a, b, c, d) }
    }

    private fun openSub(i: Int) {
        subOpen = i
        settingsHome.visibility = if (i < 0) View.VISIBLE else View.GONE
        subPages.forEachIndexed { j, p -> p.visibility = if (j == i) View.VISIBLE else View.GONE }
        if (i < 0) subSummaries()
        toolbar.title = if (i >= 0 && tab == 2) (subTitles[i]) else "SnoreLog"
        if (i >= 0 && tab == 2) toolbar.setNavigationIcon(R.drawable.ic_back) else toolbar.navigationIcon = null
        backCb.isEnabled = i >= 0 && tab == 2
    }

    private fun shift(d: Int) {
        val c = Night.cal(selected); c.add(Calendar.DAY_OF_MONTH, d)
        val k = Night.keyOf(c)
        if (k <= Night.key(System.currentTimeMillis())) { showNight(k); refresh() }
    }

    private fun tagsDialog() {
        val on = BooleanArray(TAGS.size) { TAGS[it] in tagsNow }
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle("Tags for this night")
            .setMultiChoiceItems(TAGS.map { it }.toTypedArray(), on) { _, i, _ -> toggleTag(TAGS[i]) }
            .setPositiveButton("Done", null)
            .show()
    }

    private fun toggleTag(t: String) {
        val d = Db(this); val cur = d.allTags()[selected] ?: emptySet()
        d.setTags(selected, if (t in cur) cur - t else cur + t); d.close(); refresh()
    }

    private fun onToggle() {
        if (RecorderService.running) {
            startService(Intent(this, RecorderService::class.java).setAction(RecorderService.ACTION_STOP))
        } else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            toast("Microphone permission required")
        } else {
            ContextCompat.startForegroundService(this, Intent(this, RecorderService::class.java))
            if (!ignoringBattery() && !Settings(this).battNever) h.postDelayed({ batteryDialog() }, 600)
        }
        h.postDelayed({ refresh() }, 400)
    }

    // ---- player
    /** [follow]: scroll to the clip's row afterwards, if the user turned that on (not when the clip was tapped in the list). */
    private fun load(e: Ev, q: List<Ev> = listOf(e), follow: Boolean = true) {
        queue = q
        if (!e.hasClip) { toast("Clip deleted, the event data is kept"); return }
        if (!File(e.path).exists()) { toast("Clip file is missing"); return }
        enhancer?.release(); enhancer = null
        player?.release(); player = null
        val mp = MediaPlayer()
        try { mp.setDataSource(e.path); mp.prepare() } catch (x: Exception) { mp.release(); toast("Cannot play this clip"); return }
        mp.setOnCompletionListener {
            val i = queue.indexOfFirst { it.id == e.id }
            if (i >= 0 && i + 1 < queue.size) load(queue[i + 1], queue) else { playBtn.text = "Play"; seek.value = 0f }
        }
        try { enhancer = android.media.audiofx.LoudnessEnhancer(mp.audioSessionId).also { it.setTargetGain(Settings(this).boostDb * 100); it.enabled = true } } catch (_: Throwable) { enhancer = null }
        player = mp; current = e; tl.selId = e.id; tl.invalidate()
        playerCard.visibility = View.VISIBLE
        miniBar.visibility = if (tab == 0) View.VISIBLE else View.GONE
        playerTitle.text = timeFmt.format(Date(e.ts)) + "  -  " + "%.1f".format(Locale.US, e.durMs / 1000.0) + " s" + (if (e.rej) "  (rejected)" else "")
        infoTv.text = (if (e.rej) "Rejected: ${e.reason}. " else "") + scoreText(e).let { if (it.isEmpty()) "" else "$it  |  " } +
            ("trigger %.0f dBFS, peak %.0f dBFS".format(Locale.US, e.thr, e.peak))
        val d = Db(this); level.levels = d.levels(e.id); d.close()
        level.thr = if (e.thr != 0.0) e.thr.toFloat() else Float.NaN
        level.cursor = 0f; level.invalidate()
        seek.value = 0f
        seek.valueTo = max(mp.duration, 1).toFloat()
        timeTv.text = "0:00 / ${fmtMs(mp.duration)}"
        mp.start(); playBtn.text = "Pause"
        // Show the list the clip belongs to, so the playing clip can be found in it.
        if (e.rej) { if (!rejOpen) { rejOpen = true; heads() } } else if (!evOpen) { evOpen = true; heads() }
        markPlaying()
        if (follow) scrollToEvent(e)
    }

    /** Highlights the row of the clip that is loaded in the player (the single clip if shown, otherwise its merged group). */
    private fun markPlaying() {
        val id = current?.id
        fun scan(parent: ViewGroup) {
            val rows = (0 until parent.childCount).map { parent.getChildAt(it) }.filter { it.tag is Set<*> }
            val exact = if (id == null) null else rows.firstOrNull { val t = it.tag as Set<*>; t.size == 1 && t.any { x -> x == id } }
            for (r in rows) {
                val hl = id != null && (if (exact != null) r === exact else (r.tag as Set<*>).any { it == id })
                if (hl) r.background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(clr(M.attr.colorSecondaryContainer)) }
                else if (rippleRes != 0) r.setBackgroundResource(rippleRes)
            }
        }
        scan(list); scan(rejList)
    }

    private fun findRow(parent: ViewGroup, id: Long): View? {
        var best: View? = null
        for (i in 0 until parent.childCount) {
            val c = parent.getChildAt(i)
            val t = c.tag
            if (t is Set<*> && t.any { it == id }) { if (t.size == 1) return c; if (best == null) best = c }
        }
        return best
    }

    private fun scrollToEvent(e: Ev) {
        if (!Settings(this).scrollToEvent || tab != 0) return
        pageScroll.postDelayed({
            val v = findRow(if (e.rej) rejList else list, e.id) ?: return@postDelayed
            if (v.height == 0) return@postDelayed
            val r = Rect(0, 0, v.width, v.height)
            pageScroll.offsetDescendantRectToMyCoords(v, r)
            pageScroll.smoothScrollTo(0, max(0, r.top - dp(96)))
        }, 150)
    }

    private fun heads() {
        evHead.text = "EVENTS ($evCount, $epCount episodes)   " + if (evOpen) "\u25B4" else "\u25BE"
        rejHead.text = "REJECTED BY FILTERS ($rejCount)   " + if (rejOpen) "\u25B4" else "\u25BE"
        list.visibility = if (evOpen) View.VISIBLE else View.GONE
        rejBody.visibility = if (rejOpen) View.VISIBLE else View.GONE
    }

    private fun confirmDelete(es: List<Ev>) {
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle(if (es.size == 1) "Delete this clip?" else "Delete ${es.size} merged clips?")
            .setMessage("The recording is removed from the phone and cannot be recovered.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->
                val ids = es.map { it.id }.toSet()
                if (current?.id in ids) closePlayer()
                val d = Db(this); d.deleteEvents(ids.toList()); d.close()
                refresh()
            }.show()
    }

    private fun scoreText(e: Ev): String = if (e.cls >= 0) "AI %.2f".format(Locale.US, e.cls) else ""

    private fun closePlayer() {
        enhancer?.release(); enhancer = null
        player?.release(); player = null; current = null
        playBtn.text = "Play"; seek.value = 0f
        tl.selId = -1L; tl.invalidate()
        playerCard.visibility = View.GONE; miniBar.visibility = View.GONE
        markPlaying()
    }

    private fun togglePlay() {
        val mp = player ?: return
        if (mp.isPlaying) { mp.pause(); playBtn.text = "Play" } else { mp.start(); playBtn.text = "Pause" }
    }

    private fun shareClip(e: Ev) {
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.files", File(e.path))
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("audio/mp4")
                .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share clip"))
        } catch (x: Exception) { toast("Cannot share this clip") }
    }

    private fun saveClip(e: Ev) {
        try {
            val name = "snorelog_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(e.ts)) + ".m4a"
            val cv = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "audio/mp4")
                put(MediaStore.Downloads.RELATIVE_PATH, "Download/SnoreLog")
            }
            val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)
            if (uri == null) { toast("Cannot save"); return }
            contentResolver.openOutputStream(uri)?.use { out -> File(e.path).inputStream().use { it.copyTo(out) } }
            toast("Saved to Downloads/SnoreLog")
        } catch (x: Exception) { toast("Cannot save this clip") }
    }

    // ---- battery
    /** Opens the system list of battery-optimisation exemptions (no special permission needed). */
    private fun requestIgnoreBattery() {
        try { startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        catch (x: Exception) { toast("Not available on this phone") }
    }

    private fun openNotificationSettings() {
        try {
            Chan.create(this)
            startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName))
        } catch (x: Exception) { toast("Not available on this phone") }
    }

    private fun openSoundSettings() {
        try { startActivity(Intent(android.provider.Settings.ACTION_SOUND_SETTINGS)) } catch (x: Exception) { toast("Not available on this phone") }
    }

    private fun openAppSettings() {
        try {
            startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        } catch (x: Exception) { toast("Not available on this phone") }
    }

    /** Stats tab: averages, donuts and distributions over the chosen period. Rebuilt only when the data or the period changed. */
    private fun fillStats(st: Settings, byNight: Map<Int, List<Ev>>, sessMin: Map<Int, Double>, tagsMap: Map<Int, Set<String>>, pauses: List<Pair<Long, Double>>) {
        val todayKey = Night.key(System.currentTimeMillis())
        val sig = listOf(byNight.values.sumOf { it.size }, sessMin.size, sessMin.values.sum().toLong(), tagsMap.hashCode(),
            pauses.size, st.statsDays, st.apnea, todayKey, Look.night, Look.contrast, Look.oled).joinToString("|")
        if (sig == statsSig) return
        statsSig = sig
        statsBox.removeAllViews()

        val sub = clr(M.attr.colorOnSurfaceVariant)
        val ripple = TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
        fun cap(t: String) = tv(t, LABEL, sub).apply { setPadding(0, 0, 0, dp(8)) }
        fun tile(v: String, l: String, extra: String = "", badge: String = "", badgeColor: Int = 0, onClick: (() -> Unit)? = null): View {
            val vt = fitLine(tv(v, M.style.TextAppearance_Material3_HeadlineSmall), 14, 24)
            if (badge.isNotEmpty()) vt.text = android.text.SpannableStringBuilder(v).apply {   // small coloured change next to the value, no extra line
                val s = length
                append("  ").append(badge)
                setSpan(android.text.style.RelativeSizeSpan(0.55f), s, length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(android.text.style.ForegroundColorSpan(badgeColor), s, length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            val t = col(vt, tv(l, LABEL, sub))
            if (extra.isNotEmpty()) t.addView(tv(extra, LABEL, sub))
            if (onClick != null) { t.isClickable = true; t.setBackgroundResource(ripple.resourceId); t.setOnClickListener { onClick() } }
            return t
        }
        // Three per row; two per row when the system font is large, so labels do not break mid-word.
        val perRow = if (resources.configuration.fontScale > 1.25f) 2 else 3
        fun tiles(vararg v: View) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            v.toList().chunked(perRow).forEach { chunk ->
                addView(LinearLayout(this@MainActivity).apply {
                    setPadding(0, dp(6), 0, dp(6))
                    chunk.forEach { addView(it, LinearLayout.LayoutParams(0, WRAP, 1f)) }
                    repeat(perRow - chunk.size) { addView(View(this@MainActivity), LinearLayout.LayoutParams(0, 1, 1f)) }
                })
            }
        }
        fun goNight(k: Int) { showNight(k); bottomNav.selectedItemId = 0 }
        val dFmt = SimpleDateFormat("d MMM", Locale.ENGLISH)
        fun dayOf(k: Int) = dFmt.format(Night.cal(k).time)

        // Nights inside the period (a night counts when it has events or at least 30 min of recording, like the Trends score).
        val today = Night.cal(todayKey)
        fun keyAgo(d: Int): Int { val c = today.clone() as Calendar; c.add(Calendar.DAY_OF_MONTH, -d); return Night.keyOf(c) }
        val days = st.statsDays
        val from = if (days > 0) keyAgo(days - 1) else 0
        val prevFrom = if (days > 0) keyAgo(2 * days - 1) else 0
        class N(val k: Int, val r: Score.Result, val evs: List<Ev>)
        fun night(k: Int): N? {
            val evs = byNight[k] ?: emptyList()
            val sm = sessMin[k] ?: 0.0
            return if (evs.isEmpty() && sm < 30.0) null else N(k, Score.calc(evs, sm), evs)
        }
        val allKeys = (byNight.keys + sessMin.keys).toSortedSet()
        val nights = allKeys.filter { it >= from }.mapNotNull { night(it) }
        if (nights.isEmpty()) {
            statsBox.addView(card(tv("Not enough data yet. Stats appear after the first recorded night.", BODY, sub)))
            return
        }

        val evAll = nights.flatMap { it.evs }
        val avgScore = nights.map { it.r.score }.average()
        val avgMin = nights.map { it.r.snoreMin }.average()
        val best = nights.maxByOrNull { it.r.score }!!
        val worst = nights.minByOrNull { it.r.score }!!
        val prev = if (days > 0) allKeys.filter { it in prevFrom until from }.mapNotNull { night(it) } else emptyList()
        val delta = if (prev.isNotEmpty()) avgScore - prev.map { it.r.score }.average() else null
        val recH = nights.sumOf { it.r.recMin } / 60.0

        statsBox.addView(card(sec("Overview"),
            tiles(tile("%.0f".format(Locale.US, avgScore), "Avg score",
                badge = if (delta != null) "%+.0f".format(Locale.US, delta) else "", badgeColor = if ((delta ?: 0.0) >= 0) Pal.good else Pal.bad),
                tile("%.1f".format(Locale.US, avgMin), "Snoring min / night"),
                tile("${nights.size}", "Nights")),
            tiles(tile("${best.r.score}", "Best night", dayOf(best.k)) { goNight(best.k) },
                tile("${worst.r.score}", "Worst night", dayOf(worst.k)) { goNight(worst.k) },
                tile("${evAll.size}", "Events")),
            tiles(tile(if (evAll.isEmpty()) "-" else "%.0f s".format(Locale.US, evAll.maxOf { it.durMs } / 1000.0), "Longest event"),
                tile(if (evAll.isEmpty()) "-" else "%.0f dBFS".format(Locale.US, evAll.maxOf { it.peak }), "Loudest"),
                tile("%.0f h".format(Locale.US, recH), "Recorded"))))

        // Share of recorded time spent snoring
        val totSnore = nights.sumOf { it.r.snoreMin }
        val totRec = nights.sumOf { it.r.recMin }
        val sharePct = if (totRec > 0) (100.0 * totSnore / totRec).coerceIn(0.0, 100.0) else 0.0
        val shareDonut = DonutView(this).apply {
            slices = listOf(
                DonutView.Slice("Snoring", sharePct, clr(M.attr.colorPrimary), "%.1f%%".format(Locale.US, sharePct)),
                DonutView.Slice("Quiet", 100.0 - sharePct, clr(M.attr.colorOutline), "%.1f%%".format(Locale.US, 100.0 - sharePct)))
            center = "%.1f%%".format(Locale.US, sharePct); centerSub = "snoring"
        }
        statsBox.addView(card(sec("Share of recorded time"), shareDonut))

        // Nights by score band (same limits as the score ring)
        val nGood = nights.count { it.r.score >= 70 }
        val nMid = nights.count { it.r.score in 40..69 }
        val nBad = nights.size - nGood - nMid
        val bandDonut = DonutView(this).apply {
            slices = listOf(
                DonutView.Slice("Good (70+)", nGood.toDouble(), Pal.good, "$nGood"),
                DonutView.Slice("Medium (40-69)", nMid.toDouble(), Pal.mid, "$nMid"),
                DonutView.Slice("Poor (<40)", nBad.toDouble(), Pal.bad, "$nBad"))
            center = "${nights.size}"; centerSub = "nights"
        }
        statsBox.addView(card(sec("Nights by score"), bandDonut))

        // Snoring by clock hour (18:00 ... 11:59), average minutes per night
        val hc = Calendar.getInstance()
        val perHour = DoubleArray(18)
        for (e in evAll) {
            hc.timeZone = Zones.at(e.ts); hc.timeInMillis = e.ts
            val hr = hc.get(Calendar.HOUR_OF_DAY)
            perHour[if (hr >= 18) hr - 18 else if (hr <= 11) hr + 6 else 0] += e.snoreMs / 60000.0
        }
        val hourChart = ColumnsView(this).apply {
            labels = (0 until 18).map { ((it + 18) % 24).toString() }
            values = perHour.map { it / nights.size }
            labelEvery = 2; showValues = false
            valueFmt = { "%.1f".format(Locale.US, it) }
        }
        statsBox.addView(card(sec("Through the night"), cap("Average minutes of snoring in each hour of the night"), hourChart))

        // Average score by weekday (the weekday the night started)
        val wSum = DoubleArray(8); val wCnt = IntArray(8)
        nights.forEach { n -> val d = Night.cal(n.k).get(Calendar.DAY_OF_WEEK); wSum[d] += n.r.score.toDouble(); wCnt[d]++ }
        val order = listOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY)
        val wk = java.text.DateFormatSymbols(Locale.ENGLISH).shortWeekdays
        val weekChart = ColumnsView(this).apply {
            labels = order.map { wk[it].trimEnd('.').take(3) }
            values = order.map { if (wCnt[it] > 0) wSum[it] / wCnt[it] else 0.0 }
            fixedMax = 100.0
        }
        statsBox.addView(card(sec("By weekday"), cap("Average sleep score by the weekday the night started"), weekChart))

        // Loudness distribution
        val edges = doubleArrayOf(-40.0, -30.0, -20.0, -10.0)
        val lc = DoubleArray(5)
        for (e in evAll) { var i = 0; while (i < 4 && e.peak >= edges[i]) i++; lc[i] += 1.0 }
        val loudChart = ColumnsView(this).apply {
            labels = listOf("<-40", "-40..-30", "-30..-20", "-20..-10", ">-10")
            values = lc.toList()
        }
        statsBox.addView(card(sec("Loudness"), cap("Number of events by peak loudness (dBFS)"), loudChart))

        // Tags against the sleep score
        val tagRows = TAGS.map { t ->
            val w = nights.filter { t in (tagsMap[it.k] ?: emptySet()) }
            val wo = nights.filter { t !in (tagsMap[it.k] ?: emptySet()) }
            if (w.size < 2 || wo.size < 2) TagCompareView.Row(t, "", null, null, "need more nights (${w.size} with / ${wo.size} without)")
            else TagCompareView.Row(t, "%.1f vs %.1f min".format(Locale.US, w.map { it.r.snoreMin }.average(), wo.map { it.r.snoreMin }.average()),
                w.map { it.r.score }.average(), wo.map { it.r.score }.average(), "")
        }
        val tagChart = TagCompareView(this).apply { rows = tagRows }
        statsBox.addView(card(sec("Tags and sleep score"),
            cap("Average sleep score on nights with the tag (top bar) and without it (bottom bar). On the right: snoring minutes per night, with vs without."), tagChart))

        // Suspected pauses (only when the experimental detection is on)
        if (st.apnea) {
            val keys = nights.map { it.k }.toSet()
            val pn = pauses.filter { Night.key(it.first) in keys }
            val hrs = nights.sumOf { sessMin[it.k] ?: 0.0 } / 60.0
            statsBox.addView(card(sec("Suspected pauses"),
                tiles(tile("${pn.size}", "Pauses"),
                    tile(if (hrs > 0.1) "%.1f".format(Locale.US, pn.size / hrs) else "-", "Per hour"),
                    tile(if (pn.isEmpty()) "-" else "%.0f s".format(Locale.US, pn.maxOf { it.second }), "Longest")),
                cap("Experimental. Not a medical device.")))
        }
    }

    private var lastEv: List<Ev> = emptyList()
    private data class StatsIn(val st: Settings, val byNight: Map<Int, List<Ev>>, val sessMin: Map<Int, Double>,
                               val tags: Map<Int, Set<String>>, val pauses: List<Pair<Long, Double>>)
    private var statsData: StatsIn? = null

    /** Rebuilds only the events list (chips, expanding, Show more), without recomputing the whole night. */
    private fun buildList(ev: List<Ev>) {
        list.removeAllViews()
        if (ev.isEmpty()) list.addView(tv("-", BODY))
        val ripple = TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
        rippleRes = ripple.resourceId
        val sub = clr(M.attr.colorOnSurfaceVariant)
        waves.clear()
        val sorted = ev.sortedBy { it.ts }
        val groups = ArrayList<ArrayList<Ev>>()
        for (e in sorted) {
            val g = groups.lastOrNull()
            if (g != null && e.ts - (g.last().ts + g.last().durMs) <= 5 * 60_000) g.add(e) else groups.add(arrayListOf(e))
        }
        val primary = clr(M.attr.colorPrimary)
        val dim = (sub and 0x00FFFFFF) or 0x80000000.toInt()
        fun wave(data: FloatArray, w: Int, id: Long = -1L) = WaveView(this).apply {
            this.data = data; on = primary; off = dim
            if (id >= 0) waves[id] = this
            layoutParams = LinearLayout.LayoutParams(w, dp(22)).apply { marginStart = dp(8); marginEnd = dp(8) }
        }
        fun lv(e: Ev) = levelCache.getOrPut(e.id) { val d = Db(this); val x = d.levels(e.id); d.close(); x }
        fun clipRow(e: Ev, indent: Int) = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(indent), dp(8), 0, dp(8))
            setBackgroundResource(ripple.resourceId); tag = setOf(e.id)
            setOnClickListener { load(e, listOf(e), false) }
            addView(col(tv(timeFmt.format(Date(e.ts)), BODY), tv(if (e.hasClip) "%.0f dBFS".format(Locale.US, e.peak) else "Clip deleted", LABEL, sub)), LinearLayout.LayoutParams((dp(72) * resources.configuration.fontScale.coerceIn(1f, 1.6f)).toInt(), WRAP))
            if (e.hasClip) addView(wave(lv(e), 0, e.id).apply { layoutParams = LinearLayout.LayoutParams(0, dp(22), 1f).apply { marginStart = dp(8); marginEnd = dp(8) } })
            else addView(View(this@MainActivity), LinearLayout.LayoutParams(0, 1, 1f))
            addView(tv("%.0f s".format(Locale.US, e.durMs / 1000.0), BODY, sub))
            addView(tv(if (e.hasClip) "  >" else "", TITLE, primary))
        }
        fun chip(t: String, f: Int) = TextView(this).apply {
            text = t; setTextAppearance(LABEL); setPadding(dp(12), dp(6), dp(12), dp(6))
            val on = evFilter == f
            setTextColor(if (on) clr(M.attr.colorOnSecondaryContainer) else sub)
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                if (on) setColor(clr(M.attr.colorSecondaryContainer)) else setStroke(dp(1), clr(M.attr.colorOutlineVariant))
            }
            setOnClickListener { evFilter = f; Settings(this@MainActivity).evView = f; buildList(lastEv) }
        }
        if (evFilter < 0) evFilter = Settings(this).evView
        if (ev.isNotEmpty()) {
            val clips = ev.filter { it.hasClip }
            val loud = clips.maxByOrNull { it.peak }
            val long = clips.maxByOrNull { it.durMs }
            if (loud != null && long != null && evFilter == 1) {
                fun hl(title: String, big: String, small: String, e: Ev) = col(tv(title, LABEL, sub), tv(big, TITLE), tv(small, LABEL, sub)).apply {
                    setPadding(dp(12), dp(8), dp(12), dp(8))
                    background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(clr(M.attr.colorSurfaceContainerHigh)) }
                    setOnClickListener { load(e, listOf(e), false) }
                }
                list.addView(LinearLayout(this).apply {
                    addView(hl("Loudest", "%.0f dBFS".format(Locale.US, loud.peak), hmFmt.format(Date(loud.ts)) + ", " + "%.0f s".format(Locale.US, loud.durMs / 1000.0), loud), LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dp(4) })
                    addView(hl("Longest", "%.0f s".format(Locale.US, long.durMs / 1000.0), hmFmt.format(Date(long.ts)) + ", " + "%.0f dBFS".format(Locale.US, long.peak), long), LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(4) })
                }, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(8) })
            }
            list.addView(LinearLayout(this).apply {
                addView(chip("Top 10", 0), LinearLayout.LayoutParams(WRAP, WRAP).apply { marginEnd = dp(6) })
                addView(chip("Episodes", 1), LinearLayout.LayoutParams(WRAP, WRAP).apply { marginEnd = dp(6) })
                addView(chip("Longest", 2), LinearLayout.LayoutParams(WRAP, WRAP))
            }, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(4) })
        }
        if (evFilter != 1) {
            val all = (if (evFilter == 0) ev.sortedByDescending { it.peak } else ev.sortedByDescending { it.durMs }).filter { it.hasClip }
            val cap = if (evFilter == 0) topN else 30
            all.take(cap).forEach { list.addView(clipRow(it, 0)) }
            if (evFilter == 0 && all.size > cap) list.addView(tv("Show more", BODY, primary).apply {
                setPadding(dp(4), dp(10), 0, dp(10)); setOnClickListener { topN += 10; buildList(lastEv) }
            })
        } else groups.take(200).forEach { g ->
            if (g.size == 1) { list.addView(clipRow(g[0], 0)); return@forEach }
            val key = g[0].id
            val open = key in openGroups
            val end = g.last().ts + g.last().durMs
            val mins = (end - g[0].ts) / 60000.0
            val bars = FloatArray(24) { i ->
                val a = i * g.size / 24; val b = maxOf(a + 1, (i + 1) * g.size / 24).coerceAtMost(g.size)
                (a until b).maxOf { g[it].peak.toFloat() }
            }
            list.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(10), 0, dp(10))
                setBackgroundResource(ripple.resourceId); tag = g.map { it.id }.toSet()
                setOnClickListener { if (open) openGroups.remove(key) else openGroups.add(key); buildList(lastEv) }
                setOnLongClickListener { confirmDelete(g); true }
                addView(tv(if (open) "v  " else ">  ", TITLE, primary))
                addView(col(tv(hmFmt.format(Date(g[0].ts))  + " - " + hmFmt.format(Date(end)), TITLE), tv("${g.size} events, ${"%.1f".format(Locale.US, mins)} min", LABEL, sub)), LinearLayout.LayoutParams(0, WRAP, 1f))
                addView(wave(bars, dp(90)))
                addView(tv("%.0f".format(Locale.US, g.maxOf { it.peak }), BODY, sub))
                addView(tv("  \u25B6", TITLE, primary).apply {
                    setPadding(dp(8), dp(8), dp(4), dp(8))
                    setOnClickListener { val q = g.filter { it.hasClip }; if (q.isEmpty()) toast("Clip deleted, the event data is kept") else load(q[0], q, false) }
                })
            })
            if (open) {
                val shown = if (key in expandedAll) g else g.take(40)
                shown.forEach { list.addView(clipRow(it, 12)) }
                if (shown.size < g.size) list.addView(tv("Show ${g.size - shown.size} more", BODY, primary).apply {
                    setPadding(dp(12), dp(10), 0, dp(10)); setOnClickListener { expandedAll.add(key); buildList(lastEv) }
                })
            }
        }

        evCount = ev.size
        epCount = groups.size
        markPlaying()
        heads()
    }

    /** [auto] = called by the timer: the heavy part (database, charts, lists) is skipped when nothing changed since the last run. */
    private fun refresh(auto: Boolean = false) {
        if (Backup.restoring) return // the database file is being replaced
        val tz = Night.zone(selected); timeFmt.timeZone = tz; hmFmt.timeZone = tz // times as they were where the night was recorded
        val st = Settings(this)
        val run = RecorderService.running
        val rec = RecorderService.recording
        toolbar.subtitle = if (rec) "Recording" else if (run) "Armed" else "Idle"
        statusTitle.text = if (rec) "Recording" else if (run) "Armed - not recording yet" else "Not armed"
        val bm = st.batteryMode
        statusText.text = if (rec) (if (bm) "Listening." else "Listening while charging.") else if (run)
            RecorderService.detail.ifEmpty { "Waiting for charger" } else if (bm) "Battery mode: no charger needed." else "Arm, then plug in."
        // Battery icon next to the status while "Also record on battery" is on, so it is not forgotten.
        statusTitle.setCompoundDrawablesRelativeWithIntrinsicBounds(if (bm) R.drawable.ic_battery else 0, 0, 0, 0)
        statusTitle.compoundDrawablePadding = dp(6)
        toggleBtn.text = if (run) "Disarm" else "Arm monitoring"
        toggleBtn.backgroundTintList = ColorStateList.valueOf(clr(if (run) M.attr.colorSecondaryContainer else M.attr.colorPrimary))
        toggleBtn.setTextColor(clr(if (run) M.attr.colorOnSecondaryContainer else M.attr.colorOnPrimary))
        val quiet = getSystemService(NotificationManager::class.java).currentInterruptionFilter.let {
            it == NotificationManager.INTERRUPTION_FILTER_PRIORITY || it == NotificationManager.INTERRUPTION_FILTER_NONE || it == NotificationManager.INTERRUPTION_FILTER_ALARMS
        } || getSystemService(AudioManager::class.java).ringerMode == AudioManager.RINGER_MODE_SILENT
        soundTv.text = if (quiet) "Silent or Do Not Disturb: good" else "Sounds or vibration are on: they may be recorded as snoring"
        soundTv.setTextColor(clr(if (quiet) M.attr.colorOnSurface else M.attr.colorError))
        val pm = getSystemService(PowerManager::class.java)
        batteryTv.text = (if (pm.isIgnoringBatteryOptimizations(packageName)) "Battery optimisation: off for this app (good)"
            else "Battery optimisation: on (the system may stop monitoring)") +
            (if (pm.isPowerSaveMode) "\n" + "Battery Saver is on (it may stop monitoring)" else "")

        val sigDb = Db(this)
        val sig = try { sigDb.signature() } finally { sigDb.close() }
        val fullSig = "$sig|$run|$rec|${st.armed}|${Night.key(System.currentTimeMillis())}|$selected|${st.statsDays}|${st.trendScore}|${cal.month.timeInMillis}|${Zones.version}"
        if (auto && fullSig == dataSig) return
        dataSig = fullSig

        val db = Db(this)
        val all = db.all(); val tagsMap = db.allTags(); val pauseAll = db.pauses(); val sess = db.sessions(); val rejAll = db.rejected()
        db.close()
        // finished clips never change size, so each file is measured once
        fun mb(l: List<Ev>) = "%.1f MB".format(Locale.US, l.sumOf { e -> lenCache[e.path] ?: File(e.path).length().also { n -> if (n > 0) lenCache[e.path] = n } } / 1e6)
        val clips = all.filter { it.hasClip }
        storageTv.text = "Kept: ${clips.size} clips, ${mb(clips)}\nEvent records: ${all.size}\nRejected: ${rejAll.size} clips, ${mb(rejAll)}"
        if (st.armed && !run) {
            val last = sess.maxOfOrNull { it.second }
            bannerText.text = "The system probably ended monitoring" + (if (last != null) " (last activity ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(last))})" else "") +
                exitInfo() + "\nSet Battery to Unrestricted in Settings > Reliability, then arm again."
            bannerCard.visibility = View.VISIBLE
        } else bannerCard.visibility = View.GONE

        if (!st.floorInit) { // older versions deleted event records with the clips: nights before the first record have no data
            st.floorInit = true
            val first = all.minOfOrNull { it.ts }
            if (first != null) { val fl = Night.startMs(Night.key(first)); if (sess.any { it.first < fl }) st.dataFloor = maxOf(st.dataFloor, fl) }
        }
        val floor = st.dataFloor
        val whole = { k: Int -> Night.startMs(k) >= floor } // false: event records of this night were deleted
        val byNight = all.groupBy { Night.key(it.ts) }
        val mins = byNight.mapValues { en -> en.value.sumOf { it.snoreMs } / 60000.0 }

        // Trends: minutes of snoring, or the sleep score of each night (same formula as the Night tab).
        val sessMin = sess.groupBy { Night.key(it.first) }.mapValues { e -> e.value.sumOf { it.second - it.first } / 60000.0 }
        val byNightW = byNight.filterKeys(whole); val minsW = mins.filterKeys(whole); val sessMinW = sessMin.filterKeys(whole)
        fun scoreOf(k: Int): Double? {
            val evs = byNightW[k] ?: emptyList()
            val sm = sessMinW[k] ?: 0.0
            return if (evs.isEmpty() && sm < 30.0) null else Score.calc(evs, sm).score.toDouble()
        }
        val byScore = st.trendScore
        val trend: Map<Int, Double> = if (byScore) (byNightW.keys + sessMinW.keys).mapNotNull { k -> scoreOf(k)?.let { k to it } }.toMap() else minsW
        trendTitle.text = (if (byScore) "Last 14 nights - sleep score" else "Last 14 nights - minutes of snoring").uppercase()
        cal.fixedMax = if (byScore) 100.0 else 0.0; bars.fixedMax = cal.fixedMax
        cal.data = trend; cal.selected = selected; cal.invalidate()
        monthLabel.text = SimpleDateFormat("LLLL yyyy", Locale.ENGLISH).format(cal.month.time)
        val today = Night.cal(Night.key(System.currentTimeMillis()))
        bars.nights = (13 downTo 0).map { i ->
            val c = today.clone() as Calendar; c.add(Calendar.DAY_OF_MONTH, -i)
            val k = Night.keyOf(c); k to (trend[k] ?: 0.0)
        }
        bars.selected = selected; bars.invalidate()
        statsData = StatsIn(st, byNightW, sessMinW, tagsMap, pauseAll)
        if (tab == 3) fillStats(st, byNightW, sessMinW, tagsMap, pauseAll)

        navTitle.text = SimpleDateFormat("EEE d MMM", Locale.ENGLISH).format(Night.cal(selected).time)
        val ev = (byNight[selected] ?: emptyList()).sortedBy { it.ts }
        tl.events = ev; tl.key = selected
        val nowMs = System.currentTimeMillis()
        tl.live = if (rec && selected == Night.key(nowMs)) nowMs else 0L

        if (ev.isEmpty()) {
            ring.score = -1
            loudClip = null; loudBtn.visibility = View.GONE
            statsTv.text = if (whole(selected)) "No snoring events\nrecorded this night" else "No data\nEvent records of this night were deleted"
        } else {
            val m = ev.sumOf { it.snoreMs } / 60000.0
            val peak = ev.maxOf { it.peak }
            val sc = Score.calc(ev, sess.filter { Night.key(it.first) == selected }.sumOf { it.second - it.first } / 60000.0)
            val score = sc.score
            lastScore = sc
            val others = bars.nights.takeLast(7).filter { it.first != selected && whole(it.first) }.map { mins[it.first] ?: 0.0 }
            ring.score = score
            val lc = ev.filter { it.hasClip }.maxByOrNull { it.peak }
            loudClip = lc; loudBtn.visibility = if (lc != null) View.VISIBLE else View.GONE
            loudBtn.text = "Play loudest clip"
            statsTv.text = "${"%.1f".format(Locale.US, m)} min of snoring\n" +
                "${ev.size} events, longest ${"%.0f".format(Locale.US, ev.maxOf { it.durMs } / 1000.0)} s\n" +
                "Loudest ${"%.0f".format(Locale.US, peak)} dBFS" +
                (if (others.isNotEmpty() && others.average() > 0) "\n${"%+.1f".format(Locale.US, m - others.average())} min vs 7-night avg" else "")
        }
        ring.invalidate()

        val hrs = sess.filter { Night.key(it.first) == selected }.sumOf { it.second - it.first } / 3600_000.0
        val np = pauseAll.filter { Night.key(it.first) == selected }.sortedBy { it.first }
        tl.pauses = if (st.apnea) np else emptyList(); tl.invalidate()
        if (st.apnea && (np.isNotEmpty() || hrs > 0)) {
            val idx = if (hrs > 0.1) "%.1f".format(Locale.US, np.size / hrs) else "-"
            pauseStats.removeAllViews(); pauseChips.removeAllViews()
            fun stat(v: String, l: String) = pauseStats.addView(col(
                tv(v, M.style.TextAppearance_Material3_HeadlineSmall, pauseClr),
                tv(l, LABEL, clr(M.attr.colorOnSurfaceVariant))), LinearLayout.LayoutParams(0, WRAP, 1f))
            stat("${np.size}", "Pauses")
            if (np.isNotEmpty()) { stat(idx, "Per hour"); stat("${"%.0f".format(Locale.US, np.maxOf { it.second })} s", "Longest") }
            np.forEach { (ts, d) ->
                pauseChips.addView(Chip(this).apply {
                    text = "${hmFmt.format(Date(ts))} \u00b7 ${"%.0f".format(Locale.US, d)} s"
                    chipStrokeColor = ColorStateList.valueOf(pauseClr); chipStrokeWidth = dp(1).toFloat()
                    setOnClickListener { tl.focus(ts, (d * 1000).toLong()) }
                }, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginEnd = dp(8) })
            }
            pauseBox.visibility = View.VISIBLE
        } else pauseBox.visibility = View.GONE

        val curTags = tagsMap[selected] ?: emptySet()
        tagsNow = curTags
        tagBtn.text = if (curTags.isEmpty()) "" else curTags.size.toString()
        tagBtn.iconPadding = if (curTags.isEmpty()) 0 else dp(6)
        lastEv = ev
        buildList(ev)
        val ripple = TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
        val sub = clr(M.attr.colorOnSurfaceVariant)
        rejList.removeAllViews()
        val rj = rejAll.filter { Night.key(it.ts) == selected }.sortedBy { it.ts }
        rejCount = rj.size
        rejCard.visibility = if (rj.isEmpty()) View.GONE else View.VISIBLE
        rj.take(100).forEach { e ->
            val row = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(10), 0, dp(10))
                setBackgroundResource(ripple.resourceId); tag = setOf(e.id)
                setOnClickListener { load(e, listOf(e), false) }
                addView(col(tv(timeFmt.format(Date(e.ts)), TITLE), tv(e.reason + scoreText(e).let { if (it.isEmpty()) "" else "  |  $it" }, LABEL, sub)), LinearLayout.LayoutParams(0, WRAP, 1f))
                addView(tv("${"%.1f".format(Locale.US, e.durMs / 1000.0)} s   ${"%.0f".format(Locale.US, e.peak)} dBFS", BODY, sub))
                addView(tv("   >", TITLE, clr(M.attr.colorPrimary)))
            }
            rejList.addView(row)
        }
        markPlaying()
        val fn = rejAll.count { Night.key(it.ts) == selected && it.reason.startsWith("fart") }
        if (fn > 0 || Settings(this).fart) statsTv.text = statsTv.text.toString() + "\nFarts: $fn"
        heads()
    }

    private fun exitInfo(): String {
        if (Build.VERSION.SDK_INT < 30) return "" // exit reasons exist from Android 11
        return try {
            val am = getSystemService(android.app.ActivityManager::class.java)
            val l = am.getHistoricalProcessExitReasons(packageName, 0, 1)
            if (l.isEmpty()) "" else {
                val e = l[0]
                @Suppress("WrongConstant", "SwitchIntDef") // numbers, so newer reasons map without newer SDK constants
                val r = when (e.reason) {
                    1 -> "EXIT_SELF"; 2 -> "SIGNALED"; 3 -> "LOW_MEMORY"; 4 -> "CRASH"; 5 -> "CRASH_NATIVE"
                    6 -> "ANR"; 7 -> "INITIALIZATION_FAILURE"; 8 -> "PERMISSION_CHANGE"; 9 -> "EXCESSIVE_RESOURCE_USAGE"
                    10 -> "USER_REQUESTED"; 11 -> "USER_STOPPED"; 12 -> "DEPENDENCY_DIED"; 13 -> "OTHER"
                    14 -> "FREEZER"; 15 -> "PACKAGE_STATE_CHANGE"; 16 -> "PACKAGE_UPDATED"; else -> "UNKNOWN"
                }
                "\nAndroid says: $r at ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(e.timestamp))}" + (e.description?.let { " ($it)" } ?: "")
            }
        } catch (t: Throwable) { "" }
    }

    private fun showLog() {
        val t = tv(Diag.read(this, 120), LABEL).apply { setPadding(dp(20), dp(8), dp(20), dp(8)); setTextIsSelectable(true) }
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle("Diagnostics").setView(ScrollView(this).apply { addView(t) })
            .setPositiveButton("Close", null).show()
    }

    private fun shareLog() {
        val f = Diag.file(this)
        if (!f.exists()) { toast("Log is empty"); return }
        val uri = FileProvider.getUriForFile(this, "$packageName.files", f)
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share log"))
    }

    private fun doBackup(uri: Uri) {
        toast("Backing up...")
        Thread {
            val res = try {
                val n = contentResolver.openOutputStream(uri)!!.use { Backup.write(this, it) }
                String.format(Locale.US, "Backup saved (%d clips)", n)
            } catch (t: Throwable) { Diag.log(this, "backup failed: " + t.javaClass.simpleName + " " + t.message); "Backup failed" }
            runOnUiThread { Toast.makeText(this, res, Toast.LENGTH_LONG).show() }
        }.start()
    }

    private fun confirmRestore() {
        if (RecorderService.running) { toast("Disarm first"); return }
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle("Restore from backup?")
            .setMessage("All current events, clips and settings on this phone are replaced by the backup. This cannot be undone.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Choose file") { _, _ -> backupIn.launch(arrayOf("application/zip", "application/octet-stream")) }
            .show()
    }

    private fun doRestore(uri: Uri) {
        if (RecorderService.running) { toast("Disarm first"); return }
        toast("Restoring...")
        Thread {
            val res = try {
                val n = contentResolver.openInputStream(uri)!!.use { Backup.restore(this, it) }
                String.format(Locale.US, "Restored from backup (%d clips)", n)
            } catch (t: Throwable) { Diag.log(this, "restore failed: " + t.javaClass.simpleName + " " + t.message); "Restore failed: not a SnoreLog backup" }
            runOnUiThread { Toast.makeText(this, res, Toast.LENGTH_LONG).show(); recreate() }
        }.start()
    }

    /** Runs [work] off the main thread (file and database work), then [done] on it if the screen is still there. */
    private fun bg(work: () -> Unit, done: () -> Unit = {}) {
        Thread {
            try { work() } catch (t: Throwable) { Diag.log(this, "background task failed: " + t.javaClass.simpleName + " " + t.message) }
            runOnUiThread { if (!isDestroyed) done() }
        }.start()
    }

    private fun export() {
        var uris: ArrayList<Uri>? = null
        bg({ uris = exportFiles() }) {
            val u = uris ?: run { toast("Export failed"); return@bg }
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND_MULTIPLE).setType("text/csv")
                .putParcelableArrayListExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Export"))
        }
    }

    private fun exportFiles(): ArrayList<Uri> {
        val db = Db(this)
        val all = db.all(); val pauses = db.pauses(); val sess = db.sessions(); val tags = db.allTags()
        db.close()
        val dir = File(getExternalFilesDir(null), "exports").also { it.mkdirs() }
        val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US) // local time where recorded, with its UTC offset
        fun isoOf(ts: Long): String { isoFmt.timeZone = Zones.at(ts); return isoFmt.format(Date(ts)) }
        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fun n1(v: Double) = "%.1f".format(Locale.US, v)
        fun nightDate(k: Int) = dayFmt.format(Night.cal(k).time)

        val fe = File(dir, "snore_events.csv")
        fe.writeText("timestamp_iso,timestamp_ms,duration_s,peak_dbfs,mean_dbfs,ai_score,snoring_s\n" + all.joinToString("\n") {
            "${isoOf(it.ts)},${it.ts},${n1(it.durMs / 1000.0)},${n1(it.peak)},${n1(it.mean)},${"%.2f".format(Locale.US, it.cls)},${n1(it.snoreMs / 1000.0)}"
        })

        val fp = File(dir, "snore_pauses.csv")
        fp.writeText("timestamp_iso,timestamp_ms,night,duration_s\n" + pauses.sortedBy { it.first }.joinToString("\n") {
            "${isoOf(it.first)},${it.first},${nightDate(Night.key(it.first))},${n1(it.second)}"
        })

        val byNight = all.groupBy { Night.key(it.ts) }
        val pauseBy = pauses.groupBy { Night.key(it.first) }
        val recBy = sess.groupBy { Night.key(it.first) }.mapValues { en -> en.value.sumOf { it.second - it.first } / 60000.0 }
        val fn = File(dir, "snore_nights.csv")
        fn.writeText("night,recorded_min,snoring_min,snoring_pct,events,longest_event_s,loudest_dbfs,p95_peak_dbfs,score,suspected_pauses,pauses_per_h,longest_pause_s,tags\n" +
            (byNight.keys + pauseBy.keys).toSortedSet().joinToString("\n") { k ->
                val ev = byNight[k] ?: emptyList()
                val pz = pauseBy[k] ?: emptyList()
                val rec = recBy[k] ?: 0.0
                val sc = Score.calc(ev, rec)
                val recOk = rec >= 30.0
                listOf(
                    nightDate(k),
                    if (recOk) n1(rec) else "",
                    n1(sc.snoreMin),
                    if (recOk) n1(sc.pct) else "",
                    ev.size.toString(),
                    if (ev.isEmpty()) "" else n1(ev.maxOf { it.durMs } / 1000.0),
                    if (ev.isEmpty()) "" else n1(ev.maxOf { it.peak }),
                    if (ev.isEmpty()) "" else n1(sc.p95),
                    if (ev.isEmpty()) "" else sc.score.toString(),
                    pz.size.toString(),
                    if (recOk) n1(pz.size / (rec / 60.0)) else "",
                    if (pz.isEmpty()) "" else n1(pz.maxOf { it.second }),
                    (tags[k] ?: emptySet()).sorted().joinToString(";")
                ).joinToString(",")
            })

        return ArrayList(listOf(fn, fe, fp).map { FileProvider.getUriForFile(this, "$packageName.files", it) })
    }
}
