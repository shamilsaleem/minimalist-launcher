package com.minimalist.launcher

import android.app.Activity
import android.app.AlarmManager
import android.app.Dialog
import android.app.AppOpsManager
import android.app.role.RoleManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.AnimationUtils
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import android.widget.ViewFlipper
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs

class MainActivity : Activity() {

    private lateinit var root: FrameLayout
        private lateinit var wallpaper: ImageView
            private lateinit var wallpaperDim: View
                private lateinit var flipper: ViewFlipper

                    private lateinit var clockView: TextView
                        private lateinit var dateView: TextView
                            private lateinit var alarmRow: View
                                private lateinit var alarmText: TextView
                                    private lateinit var screenTimeView: TextView
                                        private lateinit var shortcutsContainer: LinearLayout

                                            private lateinit var appsList: ListView
                                                private lateinit var appsSearchInput: EditText
                                                    private lateinit var allAppsAdapter: AppAdapter

                                                        private lateinit var searchOverlay: View
                                                            private lateinit var searchContent: View
                                                                private lateinit var searchInput: EditText
                                                                    private lateinit var suggestionsList: ListView
                                                                        private lateinit var suggestionsAdapter: SuggestionAdapter
                                                                            private lateinit var searchAppsList: ListView
                                                                                private lateinit var searchAppsAdapter: AppAdapter
                                                                                    private lateinit var noAppsView: TextView

                                                                                        private lateinit var aiButton1: View
                                                                                            private lateinit var aiIcon1: ImageView
                                                                                                private lateinit var aiLabel1: TextView
                                                                                                    private lateinit var aiButton2: View
                                                                                                        private lateinit var aiIcon2: ImageView
                                                                                                            private lateinit var aiLabel2: TextView

                                                                                                                private lateinit var repo: AppRepository

                                                                                                                    private var swipeDownX = 0f
                                                                                                                    private var swipeDownY = 0f
                                                                                                                    private var trackingSwipe = false
                                                                                                                    private var roleDialog: Dialog? = null
                                                                                                                        private var usageDialog: Dialog? = null
                                                                                                                            private var appMenuDialog: Dialog? = null
                                                                                                                                private var appsFooter: View? = null
                                                                                                                                    private var appsFooterAttached = false
                                                                                                                                    private var allAppsBottomUp = false

                                                                                                                                    private val handler = Handler(Looper.getMainLooper())
                                                                                                                                    private val worker = Executors.newSingleThreadExecutor()
                                                                                                                                    private val suggestWorker = Executors.newSingleThreadExecutor()

                                                                                                                                    private var uiTypeface: Typeface = Typeface.DEFAULT
                                                                                                                                        private var tickCount = 0
                                                                                                                                        private var loadedWallpaperUri: String? = null

                                                                                                                                            private var suggestions: MutableList<String> = ArrayList()
                                                                                                                                                private var suggestGeneration = 0

                                                                                                                                                @Volatile
                                                                                                                                                private var suggestConnection: HttpURLConnection? = null

                                                                                                                                                    private data class ShortcutSlot(
                                                                                                                                                        val index: Int,
                                                                                                                                                        val labelRes: Int,
                                                                                                                                                        val iconRes: Int,
                                                                                                                                                        val knownPackages: List<String>,
                                                                                                                                                        val keywords: List<String>
                                                                                                                                                    )

                                                                                                                                                    private val shortcutSlots = listOf(
                                                                                                                                                        ShortcutSlot(
                                                                                                                                                            0, R.string.shortcut_phone, R.drawable.ic_phone,
                                                                                                                                                            listOf(
                                                                                                                                                                "com.google.android.dialer", "com.android.dialer",
                                                                                                                                                                "org.lineageos.dialer", "com.samsung.android.dialer"
                                                                                                                                                            ),
                                                                                                                                                            listOf("phone", "dialer", "call")
                                                                                                                                                        ),
                                                                                                                                                        ShortcutSlot(
                                                                                                                                                            1, R.string.shortcut_messages, R.drawable.ic_message,
                                                                                                                                                            listOf(
                                                                                                                                                                "com.google.android.apps.messaging", "com.android.messaging",
                                                                                                                                                                "com.samsung.android.messaging", "org.lineageos.messaging"
                                                                                                                                                            ),
                                                                                                                                                            listOf("message", "messages", "sms")
                                                                                                                                                        ),
                                                                                                                                                        ShortcutSlot(
                                                                                                                                                            2, R.string.shortcut_calculator, R.drawable.ic_calculator,
                                                                                                                                                            listOf(
                                                                                                                                                                "com.google.android.calculator", "com.android.calculator2",
                                                                                                                                                                "com.sec.android.app.popupcalculator", "org.lineageos.calculator"
                                                                                                                                                            ),
                                                                                                                                                            listOf("calculator", "calc")
                                                                                                                                                        ),
                                                                                                                                                        ShortcutSlot(
                                                                                                                                                            3, R.string.shortcut_pay, R.drawable.ic_pay,
                                                                                                                                                            listOf(
                                                                                                                                                                "com.google.android.apps.walletnfcrel", "com.google.android.apps.wallet",
                                                                                                                                                                "com.android.wallet"
                                                                                                                                                            ),
                                                                                                                                                            listOf("pay", "wallet")
                                                                                                                                                        )
                                                                                                                                                    )

                                                                                                                                                    private val repoListener: (List<AppEntry>) -> Unit = {
                                                                                                                                                        updateAppsList()
                                                                                                                                                        updateShortcuts()
                                                                                                                                                        updateSearchResults()
                                                                                                                                                    }

                                                                                                                                                    private val ticker = object : Runnable {
                                                                                                                                                        override fun run() {
                                                                                                                                                            updateClockAndDate()
                                                                                                                                                            tickCount++
                                                                                                                                                            if (tickCount % 30 == 0) {
                                                                                                                                                                updateAlarm()
                                                                                                                                                                refreshScreenTime()
                                                                                                                                                            }
                                                                                                                                                            handler.postDelayed(this, 1000L)
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    override fun onCreate(savedInstanceState: Bundle?) {
                                                                                                                                                        super.onCreate(savedInstanceState)
                                                                                                                                                        setContentView(R.layout.activity_main)

                                                                                                                                                        root = findViewById(R.id.root)
                                                                                                                                                        wallpaper = findViewById(R.id.wallpaper)
                                                                                                                                                        wallpaperDim = findViewById(R.id.wallpaperDim)
                                                                                                                                                        flipper = findViewById(R.id.flipper)

                                                                                                                                                        clockView = findViewById(R.id.clock)
                                                                                                                                                        dateView = findViewById(R.id.date)
                                                                                                                                                        alarmRow = findViewById(R.id.alarmRow)
                                                                                                                                                        alarmText = findViewById(R.id.alarmText)
                                                                                                                                                        screenTimeView = findViewById(R.id.screenTime)
                                                                                                                                                        shortcutsContainer = findViewById(R.id.shortcuts)

                                                                                                                                                        appsList = findViewById(R.id.appsList)
                                                                                                                                                        appsSearchInput = findViewById(R.id.appsSearchInput)
                                                                                                                                                        allAppsAdapter = AppAdapter(searchStyle = false)

                                                                                                                                                        searchOverlay = findViewById(R.id.searchOverlay)
                                                                                                                                                        searchContent = findViewById(R.id.searchContent)
                                                                                                                                                        searchInput = findViewById(R.id.searchInput)
                                                                                                                                                        suggestionsList = findViewById(R.id.suggestionsList)
                                                                                                                                                        searchAppsList = findViewById(R.id.searchAppsList)
                                                                                                                                                        searchAppsAdapter = AppAdapter(searchStyle = true)
                                                                                                                                                        suggestionsAdapter = SuggestionAdapter()

                                                                                                                                                        aiButton1 = findViewById(R.id.aiButton1)
                                                                                                                                                        aiIcon1 = findViewById(R.id.aiIcon1)
                                                                                                                                                        aiLabel1 = findViewById(R.id.aiLabel1)
                                                                                                                                                        aiButton2 = findViewById(R.id.aiButton2)
                                                                                                                                                        aiIcon2 = findViewById(R.id.aiIcon2)
                                                                                                                                                        aiLabel2 = findViewById(R.id.aiLabel2)

                                                                                                                                                        repo = AppRepository.get(this)
                                                                                                                                                        repo.addListener(repoListener)

                                                                                                                                                        setupHome()
                                                                                                                                                        setupAllApps()
                                                                                                                                                        setupSearch()

                                                                                                                                                        maybeAskForDefaultLauncher()
                                                                                                                                                    }

                                                                                                                                                    override fun onResume() {
                                                                                                                                                        super.onResume()
                                                                                                                                                        applyPreferences()
                                                                                                                                                        updateClockAndDate()
                                                                                                                                                        updateAlarm()
                                                                                                                                                        updateAppsList()
                                                                                                                                                        updateShortcuts()
                                                                                                                                                        refreshScreenTime()
                                                                                                                                                        applyWallpaper()
                                                                                                                                                        if (isDefaultLauncher()) {
                                                                                                                                                            Prefs.setRoleCompleted(this, true)
                                                                                                                                                            roleDialog?.dismiss()
                                                                                                                                                            roleDialog = null
                                                                                                                                                            maybeAskForUsageAccess()
                                                                                                                                                        }
                                                                                                                                                        tickCount = 0
                                                                                                                                                        handler.removeCallbacks(ticker)
                                                                                                                                                        handler.post(ticker)
                                                                                                                                                    }

                                                                                                                                                    override fun onPause() {
                                                                                                                                                        super.onPause()
                                                                                                                                                        handler.removeCallbacks(ticker)
                                                                                                                                                    }

                                                                                                                                                    override fun onDestroy() {
                                                                                                                                                        super.onDestroy()
                                                                                                                                                        handler.removeCallbacksAndMessages(null)
                                                                                                                                                        repo.removeListener(repoListener)
                                                                                                                                                        roleDialog?.dismiss()
                                                                                                                                                        usageDialog?.dismiss()
                                                                                                                                                        appMenuDialog?.dismiss()
                                                                                                                                                        worker.shutdownNow()
                                                                                                                                                        suggestWorker.shutdownNow()
                                                                                                                                                        suggestConnection?.disconnect()
                                                                                                                                                    }

                                                                                                                                                    override fun onBackPressed() {
                                                                                                                                                        when {
                                                                                                                                                            searchOverlay.visibility == View.VISIBLE -> closeSearch()
                                                                                                                                                            flipper.displayedChild == 1 -> showHome()
                                                                                                                                                            else -> Unit // A launcher should never exit on Back.
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                                                                                                                                                        if (searchOverlay.visibility != View.VISIBLE) {
                                                                                                                                                            when (ev.actionMasked) {
                                                                                                                                                                MotionEvent.ACTION_DOWN -> {
                                                                                                                                                                    swipeDownX = ev.x
                                                                                                                                                                    swipeDownY = ev.y
                                                                                                                                                                    trackingSwipe = true
                                                                                                                                                                }
                                                                                                                                                                MotionEvent.ACTION_MOVE -> {
                                                                                                                                                                    if (trackingSwipe && flipIfHorizontalSwipe(ev.x, ev.y)) trackingSwipe = false
                                                                                                                                                                }
                                                                                                                                                                MotionEvent.ACTION_UP -> {
                                                                                                                                                                    if (trackingSwipe) flipIfHorizontalSwipe(ev.x, ev.y)
                                                                                                                                                                        trackingSwipe = false
                                                                                                                                                                }
                                                                                                                                                                MotionEvent.ACTION_CANCEL -> trackingSwipe = false
                                                                                                                                                            }
                                                                                                                                                        }
                                                                                                                                                        return super.dispatchTouchEvent(ev)
                                                                                                                                                    }

                                                                                                                                                    /** Swipe left from home opens All Apps; swipe right from All Apps returns home. */
                                                                                                                                                    private fun flipIfHorizontalSwipe(x: Float, y: Float): Boolean {
                                                                                                                                                        val dx = x - swipeDownX
                                                                                                                                                        val dy = y - swipeDownY
                                                                                                                                                        if (abs(dx) > UiUtil.dp(this, 48) && abs(dx) > abs(dy) * 1.2f) {
                                                                                                                                                            if (dx < 0 && flipper.displayedChild == 0) {
                                                                                                                                                                showApps()
                                                                                                                                                                return true
                                                                                                                                                            }
                                                                                                                                                            if (dx > 0 && flipper.displayedChild == 1) {
                                                                                                                                                                showHome()
                                                                                                                                                                return true
                                                                                                                                                            }
                                                                                                                                                        }
                                                                                                                                                        return false
                                                                                                                                                    }

                                                                                                                                                    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
                                                                                                                                                        super.onActivityResult(requestCode, resultCode, data)
                                                                                                                                                        if (requestCode == REQ_ROLE && isDefaultLauncher()) {
                                                                                                                                                            Prefs.setRoleCompleted(this, true)
                                                                                                                                                            maybeAskForUsageAccess()
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    override fun onNewIntent(intent: Intent) {
                                                                                                                                                        super.onNewIntent(intent)
                                                                                                                                                        setIntent(intent)
                                                                                                                                                        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
                                                                                                                                                            if (searchOverlay.visibility == View.VISIBLE) closeSearch()
                                                                                                                                                                showHome()
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    // ---------------------------------------------------------------- home

                                                                                                                                                    private fun setupHome() {
                                                                                                                                                        findViewById<View>(R.id.searchBar).setOnClickListener { openSearch() }

                                                                                                                                                        screenTimeView.setOnClickListener {
                                                                                                                                                            if (!hasUsageAccess()) {
                                                                                                                                                                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                                                                                                                                            }
                                                                                                                                                        }

                                                                                                                                                        for (slot in shortcutSlots) {
                                                                                                                                                            val cell = layoutInflater.inflate(R.layout.shortcut_item, shortcutsContainer, false)
                                                                                                                                                            cell.findViewById<ImageView>(R.id.shortcutIcon).setImageResource(slot.iconRes)
                                                                                                                                                            cell.findViewById<TextView>(R.id.shortcutLabel).setText(slot.labelRes)
                                                                                                                                                            cell.setOnClickListener { launchShortcut(slot) }
                                                                                                                                                            shortcutsContainer.addView(cell)
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    private fun applyPreferences() {
                                                                                                                                                        uiTypeface = UiUtil.loadTypeface(this, Prefs.uiFontId(this))
                                                                                                                                                        UiUtil.applyTypeface(root, uiTypeface)
                                                                                                                                                        clockView.typeface = UiUtil.loadTypeface(this, Prefs.clockFontId(this))
                                                                                                                                                        clockView.letterSpacing = -0.02f
                                                                                                                                                        updateAiButtons()
                                                                                                                                                        allAppsAdapter.notifyDataSetChanged()
                                                                                                                                                        searchAppsAdapter.notifyDataSetChanged()
                                                                                                                                                    }

                                                                                                                                                    private fun updateClockAndDate() {
                                                                                                                                                        val now = Calendar.getInstance()
                                                                                                                                                        val timePattern = if (Prefs.clock24(this)) "HH:mm" else "h:mm a"
                                                                                                                                                        val time = SimpleDateFormat(timePattern, Locale.getDefault()).format(now.time)
                                                                                                                                                        if (clockView.text.toString() != time) clockView.text = time

                                                                                                                                                            val day = SimpleDateFormat("EEE", Locale.getDefault()).format(now.time).uppercase(Locale.getDefault())
                                                                                                                                                            val dayOfMonth = now.get(Calendar.DAY_OF_MONTH)
                                                                                                                                                            val month = SimpleDateFormat("MMMM", Locale.getDefault()).format(now.time)
                                                                                                                                                            dateView.text = getString(R.string.date_format, day, dayOfMonth, ordinal(dayOfMonth), month)
                                                                                                                                                    }

                                                                                                                                                    private fun ordinal(day: Int): String {
                                                                                                                                                        val suffix = when {
                                                                                                                                                            day % 100 in 11..13 -> "th"
                                                                                                                                                            day % 10 == 1 -> "st"
                                                                                                                                                            day % 10 == 2 -> "nd"
                                                                                                                                                            day % 10 == 3 -> "rd"
                                                                                                                                                            else -> "th"
                                                                                                                                                        }
                                                                                                                                                        return suffix
                                                                                                                                                    }

                                                                                                                                                    private fun updateAlarm() {
                                                                                                                                                        val alarmManager = getSystemService(AlarmManager::class.java)
                                                                                                                                                        val nextAlarm = try {
                                                                                                                                                            alarmManager.nextAlarmClock
                                                                                                                                                        } catch (_: Exception) {
                                                                                                                                                            null
                                                                                                                                                        }
                                                                                                                                                        if (nextAlarm == null) {
                                                                                                                                                            alarmRow.visibility = View.GONE
                                                                                                                                                        } else {
                                                                                                                                                            val pattern = if (Prefs.clock24(this)) "HH:mm" else "h:mm a"
                                                                                                                                                            alarmText.text = SimpleDateFormat(pattern, Locale.getDefault()).format(Date(nextAlarm.triggerTime))
                                                                                                                                                            alarmRow.visibility = View.VISIBLE
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    private fun refreshScreenTime() {
                                                                                                                                                        if (!hasUsageAccess()) {
                                                                                                                                                            screenTimeView.text = getString(R.string.screen_time_unavailable)
                                                                                                                                                            return
                                                                                                                                                        }
                                                                                                                                                        worker.execute {
                                                                                                                                                            val total = screenTimeToday()
                                                                                                                                                            handler.post {
                                                                                                                                                                screenTimeView.text = getString(R.string.screen_time_value, formatDuration(total))
                                                                                                                                                            }
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    private fun screenTimeToday(): Long {
                                                                                                                                                        return try {
                                                                                                                                                            val start = Calendar.getInstance().apply {
                                                                                                                                                                set(Calendar.HOUR_OF_DAY, 0)
                                                                                                                                                                set(Calendar.MINUTE, 0)
                                                                                                                                                                set(Calendar.SECOND, 0)
                                                                                                                                                                set(Calendar.MILLISECOND, 0)
                                                                                                                                                            }.timeInMillis
                                                                                                                                                            val now = System.currentTimeMillis()
                                                                                                                                                            val usageManager = getSystemService(UsageStatsManager::class.java)
                                                                                                                                                            val events = usageManager.queryEvents(start, now)
                                                                                                                                                            val event = UsageEvents.Event()

                                                                                                                                                            val homePkg = packageManager
                                                                                                                                                            .resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
                                                                                                                                                            ?.activityInfo?.packageName
                                                                                                                                                            val ignored = setOfNotNull(packageName, homePkg, "com.android.systemui")

                                                                                                                                                            // Open foreground sessions, keyed by package/activity (same method Digital Wellbeing uses).
                                                                                                                                                            val resumedAt = HashMap<String, Long>()
                                                                                                                                                            var total = 0L

                                                                                                                                                            while (events.hasNextEvent()) {
                                                                                                                                                                events.getNextEvent(event)
                                                                                                                                                                val pkg = event.packageName ?: continue
                                                                                                                                                                val key = pkg + "/" + (event.className ?: "")
                                                                                                                                                                when (event.eventType) {
                                                                                                                                                                    UsageEvents.Event.MOVE_TO_FOREGROUND -> { // == ACTIVITY_RESUMED
                                                                                                                                                                        if (pkg !in ignored) resumedAt[key] = event.timeStamp
                                                                                                                                                                    }
                                                                                                                                                                    UsageEvents.Event.MOVE_TO_BACKGROUND -> { // == ACTIVITY_PAUSED
                                                                                                                                                                        val began = resumedAt.remove(key)
                                                                                                                                                                        if (began != null && event.timeStamp > began) total += event.timeStamp - began
                                                                                                                                                                    }
                                                                                                                                                                    16 -> { // SCREEN_NON_INTERACTIVE: screen off ends every open session
                                                                                                                                                                        for (began in resumedAt.values) {
                                                                                                                                                                            if (event.timeStamp > began) total += event.timeStamp - began
                                                                                                                                                                        }
                                                                                                                                                                        resumedAt.clear()
                                                                                                                                                                    }
                                                                                                                                                                }
                                                                                                                                                            }
                                                                                                                                                            // An app still on screen right now.
                                                                                                                                                            for (began in resumedAt.values) total += now - began
                                                                                                                                                                total
                                                                                                                                                        } catch (_: Exception) {
                                                                                                                                                            0L
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    private fun formatDuration(millis: Long): String {
                                                                                                                                                        val minutes = millis / 60000L
                                                                                                                                                        val hours = minutes / 60L
                                                                                                                                                        return if (hours > 0) "${hours}h ${minutes % 60}m" else "${minutes}m"
                                                                                                                                                    }

                                                                                                                                                    private fun hasUsageAccess(): Boolean {
                                                                                                                                                        return try {
                                                                                                                                                            val appOps = getSystemService(AppOpsManager::class.java)
                                                                                                                                                            appOps.checkOpNoThrow(
                                                                                                                                                                AppOpsManager.OPSTR_GET_USAGE_STATS,
                                                                                                                                                                Process.myUid(),
                                                                                                                                                                                  packageName
                                                                                                                                                            ) == AppOpsManager.MODE_ALLOWED
                                                                                                                                                        } catch (_: Exception) {
                                                                                                                                                            false
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    // ------------------------------------------------------------ shortcuts

                                                                                                                                                    private fun updateShortcuts() {
                                                                                                                                                        for (slot in shortcutSlots) {
                                                                                                                                                            val cell = shortcutsContainer.getChildAt(shortcutSlots.indexOf(slot)) ?: continue
                                                                                                                                                            cell.findViewById<ImageView>(R.id.shortcutIcon).setImageResource(slot.iconRes)
                                                                                                                                                            cell.findViewById<TextView>(R.id.shortcutLabel).setText(slot.labelRes)
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    private fun launchShortcut(slot: ShortcutSlot) {
                                                                                                                                                        val entry = resolveShortcutEntry(slot)
                                                                                                                                                        if (entry == null) {
                                                                                                                                                            startActivity(Intent(this, SettingsActivity::class.java))
                                                                                                                                                        } else {
                                                                                                                                                            repo.launch(this, entry)
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    private fun resolveShortcutEntry(slot: ShortcutSlot): AppEntry? {
                                                                                                                                                        val apps = repo.getApps().filter { !it.isSettings }
                                                                                                                                                        val stored = Prefs.shortcut(this, slot.index)
                                                                                                                                                        if (stored != null) {
                                                                                                                                                            apps.firstOrNull { "${it.packageName}/${it.activityName}" == stored }?.let { return it }
                                                                                                                                                        }
                                                                                                                                                        apps.firstOrNull { it.packageName in slot.knownPackages }?.let { return it }
                                                                                                                                                        return apps.firstOrNull { entry ->
                                                                                                                                                            val lower = entry.label.lowercase(Locale.getDefault())
                                                                                                                                                            slot.keywords.any { lower.contains(it) }
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    // ------------------------------------------------------------- all apps

                                                                                                                                                    private fun setupAllApps() {
                                                                                                                                                        val footer = buildAppsFooter()
                                                                                                                                                        appsFooter = footer
                                                                                                                                                        appsList.addFooterView(footer, null, false)
                                                                                                                                                        appsFooterAttached = true
                                                                                                                                                        appsList.adapter = allAppsAdapter
                                                                                                                                                        appsList.setOnItemClickListener { _, _, position, _ ->
                                                                                                                                                            val entry = allAppsAdapter.getItem(position) as AppEntry
                                                                                                                                                            showHome()
                                                                                                                                                            repo.launch(this, entry)
                                                                                                                                                        }
                                                                                                                                                        appsList.setOnItemLongClickListener { _, _, position, _ ->
                                                                                                                                                            showAppMenu(allAppsAdapter.getItem(position) as AppEntry)
                                                                                                                                                            true
                                                                                                                                                        }

                                                                                                                                                        appsSearchInput.addTextChangedListener(object : TextWatcher {
                                                                                                                                                            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                                                                                                                                                            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                                                                                                                                                            override fun afterTextChanged(s: Editable?) = updateAppsList()
                                                                                                                                                        })
                                                                                                                                                    }

                                                                                                                                                    private fun buildAppsFooter(): View {
                                                                                                                                                        val container = LinearLayout(this).apply {
                                                                                                                                                            orientation = LinearLayout.VERTICAL
                                                                                                                                                            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                                                                                                                                                        }
                                                                                                                                                        val divider = View(this).apply {
                                                                                                                                                            setBackgroundColor(0x1FFFFFFF)
                                                                                                                                                            layoutParams = LinearLayout.LayoutParams(
                                                                                                                                                                LinearLayout.LayoutParams.MATCH_PARENT,
                                                                                                                                                                UiUtil.dp(this@MainActivity, 1)
                                                                                                                                                            ).apply {
                                                                                                                                                                marginStart = UiUtil.dp(this@MainActivity, 20)
                                                                                                                                                                marginEnd = UiUtil.dp(this@MainActivity, 20)
                                                                                                                                                                topMargin = UiUtil.dp(this@MainActivity, 12)
                                                                                                                                                                bottomMargin = UiUtil.dp(this@MainActivity, 12)
                                                                                                                                                            }
                                                                                                                                                        }
                                                                                                                                                        val settingsRow = footerRow(getString(R.string.launcher_settings), 16f, 0xFFFFFFFF.toInt()) {
                                                                                                                                                            startActivity(Intent(this, SettingsActivity::class.java))
                                                                                                                                                        }
                                                                                                                                                        val aboutRow = footerRow(getString(R.string.about), 14f, 0xB3FFFFFF.toInt()) {
                                                                                                                                                            startActivity(Intent(this, AboutActivity::class.java))
                                                                                                                                                        }
                                                                                                                                                        container.addView(divider)
                                                                                                                                                        container.addView(settingsRow)
                                                                                                                                                        container.addView(aboutRow)
                                                                                                                                                        return container
                                                                                                                                                    }

                                                                                                                                                    private fun footerRow(label: String, size: Float, color: Int, onClick: () -> Unit): TextView {
                                                                                                                                                        return TextView(this).apply {
                                                                                                                                                            text = label
                                                                                                                                                            textSize = size
                                                                                                                                                            setTextColor(color)
                                                                                                                                                            setPadding(UiUtil.dp(context, 20), UiUtil.dp(context, 14), UiUtil.dp(context, 20), UiUtil.dp(context, 14))
                                                                                                                                                            background = getDrawable(R.drawable.bg_row)
                                                                                                                                                            isClickable = true
                                                                                                                                                            setOnClickListener { onClick() }
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    private fun updateAppsList() {
                                                                                                                                                        val query = appsSearchInput.text.toString().trim()
                                                                                                                                                        val all = repo.getApps().filter { !it.isSettings }
                                                                                                                                                        val searching = query.isNotEmpty()
                                                                                                                                                        val filtered = if (searching) all.filter { it.label.contains(query, true) } else all
                                                                                                                                                        if (searching != allAppsBottomUp) {
                                                                                                                                                            allAppsBottomUp = searching
                                                                                                                                                            appsList.setStackFromBottom(searching)
                                                                                                                                                            if (searching) detachAppsFooter() else attachAppsFooter()
                                                                                                                                                                if (!searching) {
                                                                                                                                                                    appsList.post { if (allAppsAdapter.count > 0) appsList.setSelection(0) }
                                                                                                                                                                }
                                                                                                                                                        }
                                                                                                                                                        allAppsAdapter.setData(if (searching) filtered.reversed() else filtered)
                                                                                                                                                        if (searching) scrollListToBottom(appsList, allAppsAdapter)
                                                                                                                                                    }

                                                                                                                                                    private fun detachAppsFooter() {
                                                                                                                                                        if (!appsFooterAttached) return
                                                                                                                                                            appsFooter?.let { appsList.removeFooterView(it) }
                                                                                                                                                            appsFooterAttached = false
                                                                                                                                                    }

                                                                                                                                                    private fun attachAppsFooter() {
                                                                                                                                                        if (appsFooterAttached) return
                                                                                                                                                            appsFooter?.let { appsList.addFooterView(it, null, false) }
                                                                                                                                                            appsFooterAttached = true
                                                                                                                                                    }

                                                                                                                                                    private fun scrollListToBottom(list: ListView, adapter: BaseAdapter) {
                                                                                                                                                        list.post {
                                                                                                                                                            if (list.adapter === adapter && adapter.count > 0) {
                                                                                                                                                                list.setSelection(adapter.count - 1)
                                                                                                                                                            }
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    private fun showApps() {
                                                                                                                                                        if (flipper.displayedChild == 1) return
                                                                                                                                                            flipper.inAnimation = AnimationUtils.loadAnimation(this, R.anim.slide_in_right)
                                                                                                                                                            flipper.outAnimation = AnimationUtils.loadAnimation(this, R.anim.slide_out_left)
                                                                                                                                                            flipper.showNext()
                                                                                                                                                            hideKeyboard()
                                                                                                                                                    }

                                                                                                                                                    private fun showHome() {
                                                                                                                                                        if (appsSearchInput.text.isNotEmpty()) appsSearchInput.setText("")
                                                                                                                                                            if (flipper.displayedChild == 0) return
                                                                                                                                                                flipper.inAnimation = AnimationUtils.loadAnimation(this, R.anim.slide_in_left)
                                                                                                                                                                flipper.outAnimation = AnimationUtils.loadAnimation(this, R.anim.slide_out_right)
                                                                                                                                                                flipper.showPrevious()
                                                                                                                                                                hideKeyboard()
                                                                                                                                                    }

                                                                                                                                                    // --------------------------------------------------------------- search

                                                                                                                                                    private fun setupSearch() {
                                                                                                                                                        searchOverlay.setOnClickListener { closeSearch() }
                                                                                                                                                        searchContent.setOnClickListener { } // Keep taps inside from closing the overlay.

                                                                                                                                                        suggestionsList.adapter = suggestionsAdapter
                                                                                                                                                        suggestionsList.setOnItemClickListener { _, _, position, _ ->
                                                                                                                                                            performWebSearch(suggestionsAdapter.getItem(position) as String)
                                                                                                                                                        }

                                                                                                                                                        searchAppsList.adapter = searchAppsAdapter
                                                                                                                                                        searchAppsList.setOnItemClickListener { _, _, position, _ ->
                                                                                                                                                            val entry = searchAppsAdapter.getItem(position) as AppEntry
                                                                                                                                                            closeSearch()
                                                                                                                                                            repo.launch(this, entry)
                                                                                                                                                        }
                                                                                                                                                        searchAppsList.setOnItemLongClickListener { _, _, position, _ ->
                                                                                                                                                            showAppMenu(searchAppsAdapter.getItem(position) as AppEntry)
                                                                                                                                                            true
                                                                                                                                                        }

                                                                                                                                                        noAppsView = findViewById(R.id.noApps)

                                                                                                                                                        searchInput.addTextChangedListener(object : TextWatcher {
                                                                                                                                                            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                                                                                                                                                            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                                                                                                                                                            override fun afterTextChanged(s: Editable?) {
                                                                                                                                                                updateSearchResults()
                                                                                                                                                                scheduleSuggestions(s?.toString().orEmpty())
                                                                                                                                                            }
                                                                                                                                                        })
                                                                                                                                                        searchInput.setOnEditorActionListener { _, actionId, event ->
                                                                                                                                                            val isSearch = actionId == EditorInfo.IME_ACTION_SEARCH ||
                                                                                                                                                            (event != null && event.keyCode == android.view.KeyEvent.KEYCODE_ENTER)
                                                                                                                                                            if (isSearch) {
                                                                                                                                                                performWebSearch(searchInput.text.toString())
                                                                                                                                                                true
                                                                                                                                                            } else {
                                                                                                                                                                false
                                                                                                                                                            }
                                                                                                                                                        }

                                                                                                                                                        aiButton1.setOnClickListener {
                                                                                                                                                            openAi(Providers.aiProvider(Prefs.aiOneId(this)), searchInput.text.toString())
                                                                                                                                                        }
                                                                                                                                                        aiButton2.setOnClickListener {
                                                                                                                                                            openAi(Providers.aiProvider(Prefs.aiTwoId(this)), searchInput.text.toString())
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    private fun openSearch() {
                                                                                                                                                        searchOverlay.visibility = View.VISIBLE
                                                                                                                                                        searchInput.setText("")
                                                                                                                                                        suggestions.clear()
                                                                                                                                                        suggestionsAdapter.notifyDataSetChanged()
                                                                                                                                                        suggestionsList.visibility = View.INVISIBLE
                                                                                                                                                        searchAppsAdapter.setData(emptyList())
                                                                                                                                                        noAppsView.visibility = View.GONE
                                                                                                                                                        updateAiButtons()
                                                                                                                                                        searchInput.requestFocus()
                                                                                                                                                        searchInput.post {
                                                                                                                                                            val imm = getSystemService(InputMethodManager::class.java)
                                                                                                                                                            imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT)
                                                                                                                                                        }
                                                                                                                                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                                                                                                                                            try {
                                                                                                                                                                flipper.setRenderEffect(
                                                                                                                                                                    RenderEffect.createBlurEffect(24f, 24f, Shader.TileMode.CLAMP)
                                                                                                                                                                )
                                                                                                                                                            } catch (_: Exception) {
                                                                                                                                                                // Blur is optional; the dim layer alone still works.
                                                                                                                                                            }
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    private fun closeSearch() {
                                                                                                                                                        suggestGeneration++
                                                                                                                                                        suggestConnection?.disconnect()
                                                                                                                                                        searchOverlay.visibility = View.GONE
                                                                                                                                                        searchInput.setText("")
                                                                                                                                                        searchInput.clearFocus()
                                                                                                                                                        suggestionsList.visibility = View.GONE
                                                                                                                                                        suggestions.clear()
                                                                                                                                                        suggestionsAdapter.notifyDataSetChanged()
                                                                                                                                                        searchAppsAdapter.setData(emptyList())
                                                                                                                                                        noAppsView.visibility = View.GONE
                                                                                                                                                        hideKeyboard()
                                                                                                                                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                                                                                                                                            flipper.setRenderEffect(null)
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    private fun updateAiButtons() {
                                                                                                                                                        val first = Providers.aiProvider(Prefs.aiOneId(this))
                                                                                                                                                        aiIcon1.setImageResource(first.iconRes)
                                                                                                                                                        aiLabel1.text = first.name
                                                                                                                                                        val second = Providers.aiProvider(Prefs.aiTwoId(this))
                                                                                                                                                        aiIcon2.setImageResource(second.iconRes)
                                                                                                                                                        aiLabel2.text = second.name
                                                                                                                                                    }

                                                                                                                                                    private fun updateSearchResults() {
                                                                                                                                                        if (!::noAppsView.isInitialized) return
                                                                                                                                                            val query = searchInput.text.toString().trim()
                                                                                                                                                            if (query.isEmpty()) {
                                                                                                                                                                searchAppsAdapter.setData(emptyList())
                                                                                                                                                                noAppsView.visibility = View.GONE
                                                                                                                                                                return
                                                                                                                                                            }
                                                                                                                                                            val results = repo.getApps().filter { it.label.contains(query, true) }
                                                                                                                                                            searchAppsAdapter.setData(results.reversed())
                                                                                                                                                            noAppsView.visibility = if (results.isEmpty()) View.VISIBLE else View.GONE
                                                                                                                                                            if (results.isNotEmpty()) scrollListToBottom(searchAppsList, searchAppsAdapter)
                                                                                                                                                    }

                                                                                                                                                    private fun scheduleSuggestions(query: String) {
                                                                                                                                                        suggestGeneration++
                                                                                                                                                        val generation = suggestGeneration
                                                                                                                                                        suggestConnection?.disconnect()
                                                                                                                                                        handler.removeCallbacksAndMessages(SUGGEST_TOKEN)
                                                                                                                                                        val trimmed = query.trim()
                                                                                                                                                        if (trimmed.isEmpty()) {
                                                                                                                                                            suggestions.clear()
                                                                                                                                                            suggestionsAdapter.notifyDataSetChanged()
                                                                                                                                                            suggestionsList.visibility = View.INVISIBLE
                                                                                                                                                            return
                                                                                                                                                        }
                                                                                                                                                        handler.postAtTime(
                                                                                                                                                            { fetchSuggestions(trimmed, generation) },
                                                                                                                                                                           SUGGEST_TOKEN,
                                                                                                                                                                           android.os.SystemClock.uptimeMillis() + 180L
                                                                                                                                                        )
                                                                                                                                                    }

                                                                                                                                                    private fun fetchSuggestions(query: String, generation: Int) {
                                                                                                                                                        suggestWorker.execute {
                                                                                                                                                            val result = ArrayList<String>()
                                                                                                                                                            var connection: HttpURLConnection? = null
                                                                                                                                                            try {
                                                                                                                                                                val encoded = URLEncoder.encode(query, "UTF-8")
                                                                                                                                                                val url = URL("https://suggestqueries.google.com/complete/search?client=firefox&hl=en&q=$encoded")
                                                                                                                                                                connection = url.openConnection() as HttpURLConnection
                                                                                                                                                                connection.connectTimeout = 2500
                                                                                                                                                                connection.readTimeout = 2500
                                                                                                                                                                connection.requestMethod = "GET"
                                                                                                                                                                suggestConnection = connection
                                                                                                                                                                val body = connection.inputStream.bufferedReader().use { it.readText() }
                                                                                                                                                                val root = JSONArray(body)
                                                                                                                                                                val items = root.optJSONArray(1)
                                                                                                                                                                if (items != null) {
                                                                                                                                                                    for (i in 0 until items.length()) {
                                                                                                                                                                        val value = items.optString(i)
                                                                                                                                                                        if (value.isNotBlank()) result.add(value)
                                                                                                                                                                    }
                                                                                                                                                                }
                                                                                                                                                            } catch (_: Exception) {
                                                                                                                                                                // Suggestions are a nice-to-have; failures are silent.
                                                                                                                                                            } finally {
                                                                                                                                                                connection?.disconnect()
                                                                                                                                                            }
                                                                                                                                                            handler.post {
                                                                                                                                                                if (generation == suggestGeneration && searchOverlay.visibility == View.VISIBLE) {
                                                                                                                                                                    suggestions.clear()
                                                                                                                                                                    suggestions.addAll(result)
                                                                                                                                                                    suggestionsAdapter.notifyDataSetChanged()
                                                                                                                                                                    suggestionsList.visibility = if (result.isEmpty()) View.INVISIBLE else View.VISIBLE
                                                                                                                                                                    if (result.isNotEmpty()) scrollListToBottom(suggestionsList, suggestionsAdapter)
                                                                                                                                                                }
                                                                                                                                                            }
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    private fun performWebSearch(rawQuery: String) {
                                                                                                                                                        val query = rawQuery.trim()
                                                                                                                                                        if (query.isEmpty()) return
                                                                                                                                                            val engine = Providers.searchEngine(Prefs.searchEngineId(this))
                                                                                                                                                            val url = engine.url.replace("{q}", URLEncoder.encode(query, "UTF-8"))
                                                                                                                                                            closeSearch()
                                                                                                                                                            openUrl(url)
                                                                                                                                                    }

                                                                                                                                                    private fun openAi(provider: AiProvider, rawQuery: String) {
                                                                                                                                                        val query = rawQuery.trim()
                                                                                                                                                        val url = if (query.isEmpty()) {
                                                                                                                                                            provider.home
                                                                                                                                                        } else {
                                                                                                                                                            provider.url.replace("{q}", URLEncoder.encode(query, "UTF-8"))
                                                                                                                                                        }
                                                                                                                                                        closeSearch()
                                                                                                                                                        openUrl(url)
                                                                                                                                                    }

                                                                                                                                                    private fun openUrl(url: String) {
                                                                                                                                                        try {
                                                                                                                                                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                                                                                                                        } catch (_: ActivityNotFoundException) {
                                                                                                                                                            Toast.makeText(this, R.string.no_browser, Toast.LENGTH_SHORT).show()
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    private fun hideKeyboard() {
                                                                                                                                                        val imm = getSystemService(InputMethodManager::class.java)
                                                                                                                                                        imm.hideSoftInputFromWindow(searchInput.windowToken, 0)
                                                                                                                                                        imm.hideSoftInputFromWindow(appsSearchInput.windowToken, 0)
                                                                                                                                                    }

                                                                                                                                                    // ----------------------------------------------------------- app menu

                                                                                                                                                    private fun showAppMenu(entry: AppEntry) {
                                                                                                                                                        if (entry.isSettings) return
                                                                                                                                                            val shortcuts = repo.shortcuts(entry)
                                                                                                                                                            val dialog = Dialog(this)
                                                                                                                                                            val view = layoutInflater.inflate(R.layout.dialog_app_menu, null, false)
                                                                                                                                                            view.findViewById<ImageView>(R.id.menuAppIcon).setImageBitmap(
                                                                                                                                                                UiUtil.circularIcon(entry.icon, UiUtil.dp(this, 42))
                                                                                                                                                            )
                                                                                                                                                            view.findViewById<TextView>(R.id.menuAppTitle).text = entry.label

                                                                                                                                                            val shortcutsContainer = view.findViewById<LinearLayout>(R.id.menuShortcuts)
                                                                                                                                                            for (shortcut in shortcuts) {
                                                                                                                                                                val row = layoutInflater.inflate(R.layout.item_app_menu_shortcut, shortcutsContainer, false)
                                                                                                                                                                val label = shortcut.shortLabel?.toString()?.takeIf { it.isNotBlank() } ?: shortcut.id
                                                                                                                                                                row.findViewById<TextView>(R.id.shortcutLabel).text = label
                                                                                                                                                                val iconView = row.findViewById<ImageView>(R.id.shortcutIcon)
                                                                                                                                                                val icon = repo.shortcutIcon(shortcut)
                                                                                                                                                                if (icon != null) {
                                                                                                                                                                    iconView.setImageDrawable(icon)
                                                                                                                                                                } else {
                                                                                                                                                                    iconView.visibility = View.GONE
                                                                                                                                                                }
                                                                                                                                                                row.setOnClickListener {
                                                                                                                                                                    dialog.dismiss()
                                                                                                                                                                    if (flipper.displayedChild == 1) showHome()
                                                                                                                                                                        repo.startShortcut(entry, shortcut)
                                                                                                                                                                }
                                                                                                                                                                shortcutsContainer.addView(row)
                                                                                                                                                            }

                                                                                                                                                            val actions = view.findViewById<LinearLayout>(R.id.menuActions)
                                                                                                                                                            addMenuAction(actions, R.drawable.ic_menu_close, getString(R.string.close), dialog) { }
                                                                                                                                                            addMenuAction(actions, R.drawable.ic_menu_uninstall, getString(R.string.uninstall), dialog) {
                                                                                                                                                                repo.uninstall(this, entry)
                                                                                                                                                            }
                                                                                                                                                            addMenuAction(actions, R.drawable.ic_menu_info, getString(R.string.app_info), dialog) {
                                                                                                                                                                repo.appInfo(this, entry)
                                                                                                                                                            }

                                                                                                                                                            UiUtil.applyTypeface(view, uiTypeface)
                                                                                                                                                            dialog.setContentView(view)
                                                                                                                                                            dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                                                                                                                                                            dialog.window?.setDimAmount(0.65f)
                                                                                                                                                            dialog.setCanceledOnTouchOutside(true)
                                                                                                                                                            dialog.setOnDismissListener { appMenuDialog = null }
                                                                                                                                                            dialog.show()
                                                                                                                                                            val metrics = resources.displayMetrics
                                                                                                                                                            val width = minOf((metrics.widthPixels * 0.9f).toInt(), UiUtil.dp(this, 380))
                                                                                                                                                            dialog.window?.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT)
                                                                                                                                                            appMenuDialog = dialog
                                                                                                                                                    }

                                                                                                                                                    private fun addMenuAction(
                                                                                                                                                        container: LinearLayout,
                                                                                                                                                        iconRes: Int,
                                                                                                                                                        label: String,
                                                                                                                                                        dialog: Dialog,
                                                                                                                                                        onClick: () -> Unit
                                                                                                                                                    ) {
                                                                                                                                                        val row = layoutInflater.inflate(R.layout.item_app_menu_action, container, false)
                                                                                                                                                        row.findViewById<ImageView>(R.id.actionIcon).setImageResource(iconRes)
                                                                                                                                                        row.findViewById<TextView>(R.id.actionLabel).text = label
                                                                                                                                                        row.setOnClickListener {
                                                                                                                                                            dialog.dismiss()
                                                                                                                                                            onClick()
                                                                                                                                                        }
                                                                                                                                                        container.addView(row, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                                                                                                                                                    }

                                                                                                                                                    // --------------------------------------------------------- first launch

                                                                                                                                                    private fun maybeAskForDefaultLauncher() {
                                                                                                                                                        if (isDefaultLauncher()) {
                                                                                                                                                            Prefs.setRoleCompleted(this, true)
                                                                                                                                                            return
                                                                                                                                                        }
                                                                                                                                                        if (Prefs.roleCompleted(this) || Prefs.roleAsked(this)) return
                                                                                                                                                            Prefs.setRoleAsked(this, true)
                                                                                                                                                            if (roleDialog?.isShowing == true) return
                                                                                                                                                                roleDialog = ThemedDialogs.showMessage(
                                                                                                                                                                    this,
                                                                                                                                                                    getString(R.string.set_default_launcher),
                                                                                                                                                                                                       getString(R.string.set_default_message),
                                                                                                                                                                                                       getString(R.string.set),
                                                                                                                                                                                                       getString(R.string.not_now),
                                                                                                                                                                                                       onPositive = { requestDefaultLauncher() },
                                                                                                                                                                                                       onDismiss = { roleDialog = null }
                                                                                                                                                                )
                                                                                                                                                    }

                                                                                                                                                    private fun requestDefaultLauncher() {
                                                                                                                                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                                                                                                                                            try {
                                                                                                                                                                val roleManager = getSystemService(RoleManager::class.java)
                                                                                                                                                                if (roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                                                                                                                                                                    startActivityForResult(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME), REQ_ROLE)
                                                                                                                                                                    return
                                                                                                                                                                }
                                                                                                                                                            } catch (_: Exception) {
                                                                                                                                                                // Fall through to the home settings screen.
                                                                                                                                                            }
                                                                                                                                                        }
                                                                                                                                                        try {
                                                                                                                                                            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                                                                                                                                                        } catch (_: Exception) {
                                                                                                                                                            // Nothing else we can do.
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    private fun isDefaultLauncher(): Boolean {
                                                                                                                                                        return try {
                                                                                                                                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                                                                                                                                                val roleManager = getSystemService(RoleManager::class.java)
                                                                                                                                                                roleManager.isRoleHeld(RoleManager.ROLE_HOME)
                                                                                                                                                            } else {
                                                                                                                                                                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                                                                                                                                                                val resolved = packageManager.resolveActivity(intent, 0)
                                                                                                                                                                resolved?.activityInfo?.packageName == packageName
                                                                                                                                                            }
                                                                                                                                                        } catch (_: Exception) {
                                                                                                                                                            false
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    private fun maybeAskForUsageAccess() {
                                                                                                                                                        if (hasUsageAccess()) {
                                                                                                                                                            usageDialog?.dismiss()
                                                                                                                                                            usageDialog = null
                                                                                                                                                            return
                                                                                                                                                        }
                                                                                                                                                        if (Prefs.usageAsked(this)) return
                                                                                                                                                            Prefs.setUsageAsked(this, true)
                                                                                                                                                            if (usageDialog?.isShowing == true) return
                                                                                                                                                                usageDialog = ThemedDialogs.showMessage(
                                                                                                                                                                    this,
                                                                                                                                                                    getString(R.string.usage_access_title),
                                                                                                                                                                                                        getString(R.string.usage_access_message),
                                                                                                                                                                                                        getString(R.string.grant),
                                                                                                                                                                                                        getString(R.string.not_now),
                                                                                                                                                                                                        onPositive = { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                                                                                                                                                                                                        onDismiss = { usageDialog = null }
                                                                                                                                                                )
                                                                                                                                                    }

                                                                                                                                                    // ------------------------------------------------------------ wallpaper

                                                                                                                                                    private fun applyWallpaper() {
                                                                                                                                                        val intensity = Prefs.wallpaperIntensity(this)
                                                                                                                                                        val uriString = Prefs.wallpaperUri(this)
                                                                                                                                                        if (uriString == null) {
                                                                                                                                                            loadedWallpaperUri = null
                                                                                                                                                            wallpaper.visibility = View.GONE
                                                                                                                                                            wallpaper.setImageDrawable(null)
                                                                                                                                                            wallpaperDim.alpha = 1f
                                                                                                                                                            return
                                                                                                                                                        }
                                                                                                                                                        wallpaperDim.alpha = intensity / 100f
                                                                                                                                                        if (uriString == loadedWallpaperUri && wallpaper.visibility == View.VISIBLE) return
                                                                                                                                                            loadedWallpaperUri = uriString
                                                                                                                                                            wallpaper.visibility = View.INVISIBLE
                                                                                                                                                            worker.execute {
                                                                                                                                                                val bitmap = loadWallpaperBitmap(Uri.parse(uriString))
                                                                                                                                                                handler.post {
                                                                                                                                                                    if (loadedWallpaperUri == uriString && bitmap != null) {
                                                                                                                                                                        wallpaper.setImageBitmap(bitmap)
                                                                                                                                                                        wallpaper.visibility = View.VISIBLE
                                                                                                                                                                    }
                                                                                                                                                                }
                                                                                                                                                            }
                                                                                                                                                    }

                                                                                                                                                    private fun loadWallpaperBitmap(uri: Uri): Bitmap? {
                                                                                                                                                        return try {
                                                                                                                                                            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                                                                                                                                            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                                                                                                                                                            val metrics = resources.displayMetrics
                                                                                                                                                            var sample = 1
                                                                                                                                                            while (bounds.outWidth / sample > metrics.widthPixels * 2 ||
                                                                                                                                                                bounds.outHeight / sample > metrics.heightPixels * 2
                                                                                                                                                            ) {
                                                                                                                                                                sample *= 2
                                                                                                                                                            }
                                                                                                                                                            val options = BitmapFactory.Options().apply { inSampleSize = sample }
                                                                                                                                                            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                                                                                                                                                        } catch (_: Exception) {
                                                                                                                                                            null
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    // -------------------------------------------------------------- adapters

                                                                                                                                                    private inner class AppAdapter(private val searchStyle: Boolean) : BaseAdapter() {

                                                                                                                                                        private var data: List<AppEntry> = emptyList()

                                                                                                                                                            fun setData(list: List<AppEntry>) {
                                                                                                                                                                data = list
                                                                                                                                                                notifyDataSetChanged()
                                                                                                                                                            }

                                                                                                                                                            override fun getCount(): Int = data.size
                                                                                                                                                            override fun getItem(position: Int): Any = data[position]
                                                                                                                                                            override fun getItemId(position: Int): Long = data[position].key.hashCode().toLong()

                                                                                                                                                            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                                                                                                                                                                val view = convertView ?: LayoutInflater.from(this@MainActivity)
                                                                                                                                                                .inflate(if (searchStyle) R.layout.row_search_app else R.layout.row_app, parent, false)
                                                                                                                                                                val entry = data[position]
                                                                                                                                                                val name = view.findViewById<TextView>(R.id.appName)
                                                                                                                                                                name.text = entry.label
                                                                                                                                                                name.typeface = uiTypeface
                                                                                                                                                                if (!searchStyle) {
                                                                                                                                                                    val iconView = view.findViewById<ImageView>(R.id.appIcon)
                                                                                                                                                                    val px = UiUtil.dp(this@MainActivity, 30)
                                                                                                                                                                    iconView.setImageBitmap(UiUtil.circularIcon(entry.icon, px))
                                                                                                                                                                }
                                                                                                                                                                return view
                                                                                                                                                            }
                                                                                                                                                    }

                                                                                                                                                    private inner class SuggestionAdapter : BaseAdapter() {
                                                                                                                                                        override fun getCount(): Int = suggestions.size
                                                                                                                                                        override fun getItem(position: Int): Any = suggestions[suggestions.size - 1 - position]
                                                                                                                                                        override fun getItemId(position: Int): Long = position.toLong()

                                                                                                                                                        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                                                                                                                                                            val view = convertView ?: LayoutInflater.from(this@MainActivity)
                                                                                                                                                            .inflate(R.layout.row_suggestion, parent, false)
                                                                                                                                                            val value = getItem(position) as String
                                                                                                                                                            val text = view.findViewById<TextView>(R.id.suggestionText)
                                                                                                                                                            text.text = value
                                                                                                                                                            text.typeface = uiTypeface
                                                                                                                                                            view.findViewById<View>(R.id.suggestionArrow).setOnClickListener {
                                                                                                                                                                searchInput.setText(value)
                                                                                                                                                                searchInput.setSelection(value.length)
                                                                                                                                                                searchInput.requestFocus()
                                                                                                                                                            }
                                                                                                                                                            return view
                                                                                                                                                        }
                                                                                                                                                    }

                                                                                                                                                    companion object {
                                                                                                                                                        private const val REQ_ROLE = 1001
                                                                                                                                                        private val SUGGEST_TOKEN = Any()
                                                                                                                                                    }
}
