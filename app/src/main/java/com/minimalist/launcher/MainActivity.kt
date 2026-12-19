package com.minimalist.launcher

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlarmManager
import android.app.Dialog
import android.app.AppOpsManager
import android.app.role.RoleManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.util.LruCache
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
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
import org.json.JSONArray
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

class MainActivity : Activity() {

    private lateinit var root: FrameLayout
    private lateinit var wallpaper: ImageView
    private lateinit var wallpaperDim: View
    private lateinit var pager: SwipePager
    private lateinit var homePage: View

    private lateinit var clockView: TextView
    private lateinit var dateView: TextView
    private lateinit var adanContainer: View
    private lateinit var adanRow: LinearLayout
    private lateinit var adanStatus: TextView
    private lateinit var alarmRow: View
    private lateinit var alarmText: TextView
    private lateinit var screenTimeView: TextView
    private lateinit var shortcutsContainer: LinearLayout

    private lateinit var appsList: ListView
    private lateinit var appsSearchInput: EditText
    private lateinit var allAppsAdapter: AppAdapter

    private lateinit var searchOverlay: View
    private lateinit var searchContent: View
    private lateinit var searchLogo: ImageView
    private lateinit var searchInput: SearchEditText
    private lateinit var suggestionsList: ListView
    private lateinit var suggestionsAdapter: SuggestionAdapter
    private lateinit var searchAppsList: ListView
    private lateinit var searchAppsAdapter: AppAdapter
    private lateinit var contactsAdapter: ContactAdapter
    private lateinit var shortcutAdapter: ShortcutAdapter
    private lateinit var noAppsView: TextView
    private lateinit var aiButtonsRow: View

    private lateinit var aiButton1: View
    private lateinit var aiIcon1: ImageView
    private lateinit var aiLabel1: TextView
    private lateinit var aiButton2: View
    private lateinit var aiIcon2: ImageView
    private lateinit var aiLabel2: TextView

    private lateinit var repo: AppRepository

    private var roleDialog: Dialog? = null
    private var usageDialog: Dialog? = null
    private var appMenuDialog: Dialog? = null
    private var appsFooter: View? = null
    private var appsFooterAttached = false
    private var allAppsBottomUp = false

    private val handler = Handler(Looper.getMainLooper())
    private val worker = UiUtil.newSingleThreadPool()
    private val suggestWorker = UiUtil.newSingleThreadPool()
    private val iconWorker = UiUtil.newSingleThreadPool()
    private val adanWorker = UiUtil.newSingleThreadPool()
    private val contentWorker = UiUtil.newSingleThreadPool()

    private var uiTypeface: Typeface = Typeface.DEFAULT
    private var appliedUiFontId: String? = null
    private var appliedClockFontId: String? = null
    private var loadedWallpaperUri: String? = null
    private var screenTimeGeneration = 0
    private var lastScreenTimeRefreshMs = 0L
    private var hadUsageAccess = false

    // Incremental screen-time cache; accessed only from `worker`.
    private var cachedDayStart = 0L
    private var lastUsageEventTime = 0L
    private var accumulatedScreenTime = 0L
    private var cachedHomePkg: String? = null
    private val openResumedAt = HashMap<String, Long>()

    private val circularIconCache = object : LruCache<String, Bitmap>(4 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }
    private val dateFormats = HashMap<String, SimpleDateFormat>()

    @Volatile
    private var destroyed = false

    private var suggestions: MutableList<String> = ArrayList()
    private var suggestGeneration = 0
    private val suggestConnection = AtomicReference<HttpURLConnection?>(null)
    private var timeReceiverRegistered = false
    private var hasHomeDoubleTap = false

    private var activeSearch: CustomSearch? = null
    private var suppressSearchWatcher = false
    private var contactsGeneration = 0
    private var pendingCallNumber: String? = null

    private class AdanSlotViews(val root: View, val name: TextView, val time: TextView)

    private val adanSlotViews = ArrayList<AdanSlotViews>(5)
    private var adanGeneration = 0
    private var adanTimetable: AdanTimetable? = null
    private var adanFetching = false
    private var adanFetchKey: String? = null
    private var adanHasError = false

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
        circularIconCache.evictAll()
        updateAppsList()
        updateSearchResults()
    }

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            when (intent?.action) {
                AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED -> updateAlarm()
                Intent.ACTION_SCREEN_OFF -> {
                    if (searchOverlay.visibility == View.VISIBLE) {
                        closeSearch()
                        showHome()
                    }
                }
                else -> {
                    updateClockAndDate()
                    updateAdanTimes()
                    updateAlarm()
                    refreshScreenTime(force = false)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyEdgeToEdge()
        setContentView(R.layout.activity_main)

        root = findViewById(R.id.root)
        wallpaper = findViewById(R.id.wallpaper)
        wallpaperDim = findViewById(R.id.wallpaperDim)
        pager = findViewById(R.id.pager)
        pager.onPageSettled = { page -> onPageSettled(page) }
        pager.onSwipeDownOnHome = { expandQuickSettings() }
        homePage = findViewById(R.id.homePage)

        clockView = findViewById(R.id.clock)
        dateView = findViewById(R.id.date)
        adanContainer = findViewById(R.id.adanContainer)
        adanRow = findViewById(R.id.adanRow)
        adanStatus = findViewById(R.id.adanStatus)
        alarmRow = findViewById(R.id.alarmRow)
        alarmText = findViewById(R.id.alarmText)
        screenTimeView = findViewById(R.id.screenTime)
        shortcutsContainer = findViewById(R.id.shortcuts)

        appsList = findViewById(R.id.appsList)
        appsSearchInput = findViewById(R.id.appsSearchInput)
        allAppsAdapter = AppAdapter(searchStyle = false)

        searchOverlay = findViewById(R.id.searchOverlay)
        searchContent = findViewById(R.id.searchContent)
        searchLogo = findViewById(R.id.searchLogo)
        searchInput = findViewById(R.id.searchInput)
        suggestionsList = findViewById(R.id.suggestionsList)
        searchAppsList = findViewById(R.id.searchAppsList)
        searchAppsAdapter = AppAdapter(searchStyle = true)
        contactsAdapter = ContactAdapter()
        shortcutAdapter = ShortcutAdapter()
        suggestionsAdapter = SuggestionAdapter()
        aiButtonsRow = findViewById(R.id.aiButtonsRow)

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
        applyWindowInsets()

        maybeAskForDefaultLauncher()
    }

    private fun applyEdgeToEdge() {
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = window.decorView.systemUiVisibility or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }
    }

    @SuppressLint("NewApi")
    private fun applyWindowInsets() {
        val basePager = intArrayOf(pager.paddingLeft, pager.paddingTop, pager.paddingRight, pager.paddingBottom)
        val baseSearch = intArrayOf(
            searchContent.paddingLeft, searchContent.paddingTop,
            searchContent.paddingRight, searchContent.paddingBottom
        )
        root.setOnApplyWindowInsetsListener { _, insets ->
            val left: Int
            val top: Int
            val right: Int
            val bottom: Int
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bars = insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                )
                val ime = insets.getInsets(WindowInsets.Type.ime())
                left = bars.left
                top = bars.top
                right = bars.right
                bottom = maxOf(bars.bottom, ime.bottom)
            } else {
                val cutout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) insets.displayCutout else null
                left = maxOf(insets.systemWindowInsetLeft, cutout?.safeInsetLeft ?: 0)
                top = maxOf(insets.systemWindowInsetTop, cutout?.safeInsetTop ?: 0)
                right = maxOf(insets.systemWindowInsetRight, cutout?.safeInsetRight ?: 0)
                bottom = maxOf(insets.systemWindowInsetBottom, cutout?.safeInsetBottom ?: 0)
            }
            pager.setPadding(
                basePager[0] + left, basePager[1] + top,
                basePager[2] + right, basePager[3] + bottom
            )
            searchContent.setPadding(
                baseSearch[0] + left, baseSearch[1] + top,
                baseSearch[2] + right, baseSearch[3] + bottom
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowInsets.CONSUMED
            } else {
                @Suppress("DEPRECATION")
                insets.consumeSystemWindowInsets()
            }
        }
        root.requestApplyInsets()
    }

    private fun onPageSettled(page: Int) {
        hideKeyboard()
        if (page == 0) {
            clearInputFocus()
            if (appsSearchInput.text.isNotEmpty()) appsSearchInput.setText("")
            resetAppsListScroll()
        }
    }

    override fun onResume() {
        super.onResume()
        applyPreferences()
        updateClockAndDate()
        updateAdanTimes()
        updateAlarm()
        updateAppsList()
        refreshScreenTime(force = false)
        applyWallpaper()
        if (searchOverlay.visibility != View.VISIBLE && pager.currentPage == 0) {
            clearInputFocus()
            hideKeyboard()
        }
        if (isDefaultLauncher()) {
            Prefs.setRoleCompleted(this, true)
            roleDialog?.dismiss()
            roleDialog = null
            maybeAskForUsageAccess()
        }
        registerTimeReceiver()
    }

    override fun onPause() {
        super.onPause()
        unregisterTimeReceiver()
        if (!isChangingConfigurations && searchOverlay.visibility == View.VISIBLE) {
            val powerManager = getSystemService(PowerManager::class.java)
            if (!powerManager.isInteractive) {
                closeSearch()
                showHome()
            }
        }
        clearInputFocus()
        hideKeyboard()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_MODERATE) {
            circularIconCache.evictAll()
            releaseWallpaperBitmap()
        } else if (level >= TRIM_MEMORY_UI_HIDDEN) {
            circularIconCache.trimToSize(circularIconCache.maxSize() / 2)
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        circularIconCache.evictAll()
        releaseWallpaperBitmap()
    }

    override fun onDestroy() {
        destroyed = true
        suggestGeneration++
        screenTimeGeneration++
        adanGeneration++
        unregisterTimeReceiver()
        handler.removeCallbacksAndMessages(null)
        pager.onPageSettled = null
        pager.onSwipeDownOnHome = null
        repo.removeListener(repoListener)
        roleDialog?.dismiss()
        roleDialog = null
        usageDialog?.dismiss()
        usageDialog = null
        appMenuDialog?.dismiss()
        appMenuDialog = null
        cancelPendingSuggestionConnection(forDestroy = true)
        worker.shutdownNow()
        suggestWorker.shutdownNow()
        iconWorker.shutdownNow()
        adanWorker.shutdownNow()
        contentWorker.shutdownNow()
        circularIconCache.evictAll()
        dateFormats.clear()
        super.onDestroy()
    }

    private fun registerTimeReceiver() {
        if (timeReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(timeReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(timeReceiver, filter)
        }
        timeReceiverRegistered = true
    }

    private fun unregisterTimeReceiver() {
        if (!timeReceiverRegistered) return
        timeReceiverRegistered = false
        try {
            unregisterReceiver(timeReceiver)
        } catch (_: IllegalArgumentException) {
            // Already unregistered.
        }
    }

    override fun onBackPressed() {
        when {
            searchOverlay.visibility == View.VISIBLE -> closeSearch()
            pager.currentPage == 1 -> showHome()
            else -> Unit // A launcher should never exit on Back.
        }
    }

    // Swipe up on the home page opens search (same as tapping the bottom search bar).
    // Observed here, without consuming events, so the pager and home page keep working as before.
    private var swipeUpDownX = 0f
    private var swipeUpDownY = 0f
    private var swipeUpTracking = false

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                swipeUpDownX = ev.x
                swipeUpDownY = ev.y
                swipeUpTracking = pager.currentPage == 0 &&
                    searchOverlay.visibility != View.VISIBLE
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> swipeUpTracking = false
        }
        val handled = super.dispatchTouchEvent(ev)
        if (ev.actionMasked == MotionEvent.ACTION_UP && swipeUpTracking) {
            swipeUpTracking = false
            val density = resources.displayMetrics.density
            val dx = ev.x - swipeUpDownX
            val dy = ev.y - swipeUpDownY
            if (dy <= -80f * density && abs(dy) > abs(dx) * 1.5f &&
                pager.currentPage == 0 && searchOverlay.visibility != View.VISIBLE
            ) {
                openSearch()
            }
        }
        return handled
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_ROLE && isDefaultLauncher()) {
            Prefs.setRoleCompleted(this, true)
            maybeAskForUsageAccess()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
        when (requestCode) {
            REQ_CONTACTS -> {
                val active = activeSearch
                if (active != null && (active.kind == CustomSearchKind.CONTACTS_CALL ||
                        active.kind == CustomSearchKind.CONTACTS_WA)
                ) {
                    updateContactResults(searchInput.text.toString())
                }
            }
            REQ_CALL -> {
                val number = pendingCallNumber
                pendingCallNumber = null
                if (!number.isNullOrEmpty()) {
                    if (granted) performCall(number) else performDial(number)
                }
            }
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

    @SuppressLint("ClickableViewAccessibility")
    private fun setupHome() {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var tapDownX = 0f
        var tapDownY = 0f
        val homeDoubleTapDetector = GestureDetector(
            this,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent): Boolean = true

                override fun onDoubleTapEvent(e: MotionEvent): Boolean {
                    if (e.actionMasked == MotionEvent.ACTION_UP &&
                        pager.currentPage == 0 &&
                        searchOverlay.visibility != View.VISIBLE &&
                        abs(e.x - tapDownX) <= touchSlop &&
                        abs(e.y - tapDownY) <= touchSlop
                    ) {
                        return launchHomeDoubleTap()
                    }
                    return false
                }
            }
        )
        homePage.setOnTouchListener { _, event ->
            if (!hasHomeDoubleTap) return@setOnTouchListener false
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                tapDownX = event.x
                tapDownY = event.y
            }
            homeDoubleTapDetector.onTouchEvent(event)
            true
        }
        hasHomeDoubleTap = Prefs.homeDoubleTapApp(this) != null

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

        for (i in 0 until 5) {
            val cell = layoutInflater.inflate(R.layout.item_adan_prayer, adanRow, false)
            adanSlotViews.add(
                AdanSlotViews(
                    root = cell,
                    name = cell.findViewById(R.id.prayerName),
                    time = cell.findViewById(R.id.prayerTime)
                )
            )
            adanRow.addView(cell)
        }
    }

    private fun applyPreferences() {
        val uiFontId = Prefs.uiFontId(this)
        val clockFontId = Prefs.clockFontId(this)
        val uiFontChanged = uiFontId != appliedUiFontId
        val clockFontChanged = clockFontId != appliedClockFontId
        if (uiFontChanged) {
            appliedUiFontId = uiFontId
            uiTypeface = UiUtil.loadTypeface(this, uiFontId)
            UiUtil.applyTypeface(root, uiTypeface)
        }
        if (uiFontChanged || clockFontChanged) {
            appliedClockFontId = clockFontId
            clockView.typeface = UiUtil.loadTypeface(this, clockFontId)
            clockView.letterSpacing = -0.02f
        }
        updateAiButtons()
        hasHomeDoubleTap = Prefs.homeDoubleTapApp(this) != null
        if (uiFontChanged) {
            allAppsAdapter.notifyDataSetChanged()
            searchAppsAdapter.notifyDataSetChanged()
        }
    }

    private fun formatDate(pattern: String, date: Date): String {
        val locale = Locale.getDefault()
        val key = "$pattern|${locale.toLanguageTag()}|${TimeZone.getDefault().id}"
        val formatter = dateFormats.getOrPut(key) { SimpleDateFormat(pattern, locale) }
        return formatter.format(date)
    }

    private fun updateClockAndDate() {
        val now = Calendar.getInstance()
        val timePattern = if (Prefs.clock24(this)) "HH:mm" else "h:mm a"
        val time = formatDate(timePattern, now.time)
        if (clockView.text.toString() != time) clockView.text = time

        val day = formatDate("EEE", now.time).uppercase(Locale.getDefault())
        val dayOfMonth = now.get(Calendar.DAY_OF_MONTH)
        val month = formatDate("MMMM", now.time)
        val dateText = getString(R.string.date_format, day, dayOfMonth, ordinal(dayOfMonth), month)
        if (dateView.text.toString() != dateText) dateView.text = dateText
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
            alarmText.text = formatDate(pattern, Date(nextAlarm.triggerTime))
            alarmRow.visibility = View.VISIBLE
        }
    }

    private fun updateAdanTimes() {
        val location = Prefs.adanLocation(this)
        if (location == null) {
            adanGeneration++
            adanTimetable = null
            adanFetching = false
            adanFetchKey = null
            adanHasError = false
            adanContainer.visibility = View.GONE
            return
        }

        val now = Calendar.getInstance()
        val year = AdanRepository.currentYear(now)
        val key = "$location|$year"
        val loaded = adanTimetable
        if (loaded != null && loaded.locationId == location && loaded.year == year) {
            renderAdanDay(loaded, now)
            return
        }

        adanTimetable = null
        if (adanFetching && adanFetchKey == key) return
        if (adanFetchKey != key) {
            adanHasError = false
        }
        adanFetchKey = key
        adanFetching = true
        val generation = ++adanGeneration
        if (destroyed || adanWorker.isShutdown) return
        val appContext = applicationContext
        adanWorker.execute {
            if (destroyed || generation != adanGeneration) return@execute
            val cached = AdanRepository.loadCached(appContext, location, year)
            if (cached != null) {
                handler.post {
                    if (!destroyed && generation == adanGeneration) {
                        onAdanResult(key, AdanRepository.Result.Success(cached))
                    }
                }
                return@execute
            }
            handler.post {
                if (!destroyed && generation == adanGeneration && !adanHasError) {
                    showAdanStatus(R.string.adan_loading)
                }
            }
            val result = AdanRepository.fetchAndCache(appContext, location, year)
            handler.post {
                if (!destroyed && generation == adanGeneration) {
                    onAdanResult(key, result)
                }
            }
        }
    }

    private fun onAdanResult(key: String, result: AdanRepository.Result) {
        if (adanFetchKey != key) return
        adanFetching = false
        when (result) {
            is AdanRepository.Result.Success -> {
                adanHasError = false
                adanTimetable = result.timetable
                renderAdanDay(result.timetable, Calendar.getInstance())
            }
            is AdanRepository.Result.Error -> {
                adanHasError = true
                adanTimetable = null
                showAdanStatus(R.string.adan_api_error)
            }
        }
    }

    private fun showAdanStatus(messageRes: Int) {
        adanContainer.visibility = View.VISIBLE
        adanRow.visibility = View.GONE
        adanStatus.visibility = View.VISIBLE
        adanStatus.setText(messageRes)
        adanStatus.typeface = uiTypeface
    }

    private fun renderAdanDay(timetable: AdanTimetable, now: Calendar) {
        val isoDate = AdanRepository.formatIsoDate(now)
        val dayTimes = timetable.daysByDate[isoDate]
        if (dayTimes == null || dayTimes.prayers.size != 5 || adanSlotViews.size != 5) {
            adanHasError = true
            showAdanStatus(R.string.adan_api_error)
            return
        }

        val nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val nextIndex = dayTimes.prayers.indexOfFirst { it.minutesOfDay > nowMinutes }
            .let { if (it >= 0) it else 0 }

        val pattern = if (Prefs.clock24(this)) "HH:mm" else "h:mm a"
        val prayerCal = Calendar.getInstance()
        for (i in 0 until 5) {
            val prayer = dayTimes.prayers[i]
            prayerCal.set(Calendar.HOUR_OF_DAY, prayer.hour)
            prayerCal.set(Calendar.MINUTE, prayer.minute)
            prayerCal.set(Calendar.SECOND, 0)
            prayerCal.set(Calendar.MILLISECOND, 0)
            val formattedTime = formatDate(pattern, prayerCal.time)
            val slot = adanSlotViews[i]
            val isNext = i == nextIndex

            slot.name.setText(prayer.nameRes)
            slot.time.text = formattedTime
            if (isNext) {
                slot.root.setBackgroundResource(R.drawable.bg_adan_next)
                slot.name.setTextColor(0xFFFFFFFF.toInt())
                slot.time.setTextColor(0xFFFFFFFF.toInt())
                slot.name.setTypeface(uiTypeface, Typeface.BOLD)
                slot.time.setTypeface(uiTypeface, Typeface.BOLD)
            } else {
                slot.root.background = null
                slot.name.setTextColor(0x80FFFFFF.toInt())
                slot.time.setTextColor(0xB3FFFFFF.toInt())
                slot.name.setTypeface(uiTypeface, Typeface.NORMAL)
                slot.time.setTypeface(uiTypeface, Typeface.NORMAL)
            }
        }

        adanContainer.visibility = View.VISIBLE
        adanStatus.visibility = View.GONE
        adanRow.visibility = View.VISIBLE
    }

    private fun refreshScreenTime(force: Boolean) {
        if (!hasUsageAccess()) {
            hadUsageAccess = false
            lastScreenTimeRefreshMs = 0L
            screenTimeGeneration++
            screenTimeView.text = getString(R.string.screen_time_unavailable)
            return
        }
        val nowElapsed = SystemClock.elapsedRealtime()
        if (!force && hadUsageAccess && lastScreenTimeRefreshMs != 0L &&
            nowElapsed - lastScreenTimeRefreshMs < 15_000L
        ) {
            return
        }
        hadUsageAccess = true
        lastScreenTimeRefreshMs = nowElapsed
        val generation = ++screenTimeGeneration
        if (destroyed || worker.isShutdown) return
        worker.execute {
            val total = screenTimeToday()
            if (destroyed) return@execute
            handler.post {
                if (!destroyed && generation == screenTimeGeneration) {
                    screenTimeView.text = getString(R.string.screen_time_value, formatDuration(total))
                }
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
            if (start != cachedDayStart || now < lastUsageEventTime) {
                cachedDayStart = start
                lastUsageEventTime = start
                accumulatedScreenTime = 0L
                openResumedAt.clear()
                cachedHomePkg = null
            }
            if (cachedHomePkg == null) {
                cachedHomePkg = packageManager
                    .resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
                    ?.activityInfo?.packageName
            }
            val queryStart = if (lastUsageEventTime > start) lastUsageEventTime + 1L else start
            if (queryStart <= now) {
                val usageManager = getSystemService(UsageStatsManager::class.java)
                val events = usageManager.queryEvents(queryStart, now)
                val event = UsageEvents.Event()
                val ignored = setOfNotNull(packageName, cachedHomePkg, "com.android.systemui")

                while (events.hasNextEvent()) {
                    events.getNextEvent(event)
                    if (event.timeStamp > lastUsageEventTime) {
                        lastUsageEventTime = event.timeStamp
                    }
                    val type = event.eventType
                    if (type == 16) { // SCREEN_NON_INTERACTIVE: screen off ends every open session
                        for (began in openResumedAt.values) {
                            if (event.timeStamp > began) accumulatedScreenTime += event.timeStamp - began
                        }
                        openResumedAt.clear()
                        continue
                    }
                    if (type != UsageEvents.Event.MOVE_TO_FOREGROUND &&
                        type != UsageEvents.Event.MOVE_TO_BACKGROUND
                    ) {
                        continue
                    }
                    val pkg = event.packageName ?: continue
                    if (pkg in ignored) continue
                    val cls = event.className
                    val key = if (cls.isNullOrEmpty()) pkg else "$pkg/$cls"
                    when (type) {
                        UsageEvents.Event.MOVE_TO_FOREGROUND -> { // == ACTIVITY_RESUMED
                            openResumedAt[key] = event.timeStamp
                        }
                        UsageEvents.Event.MOVE_TO_BACKGROUND -> { // == ACTIVITY_PAUSED
                            val began = openResumedAt.remove(key)
                            if (began != null && event.timeStamp > began) {
                                accumulatedScreenTime += event.timeStamp - began
                            }
                        }
                    }
                }
            }
            var total = accumulatedScreenTime
            for (began in openResumedAt.values) {
                if (now > began) total += now - began
            }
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

    private fun launchShortcut(slot: ShortcutSlot) {
        val entry = resolveShortcutEntry(slot)
        if (entry == null) {
            Toast.makeText(this, R.string.app_not_found, Toast.LENGTH_SHORT).show()
        } else {
            repo.launch(this, entry)
        }
    }

    private fun findAppByKey(apps: List<AppEntry>, stored: String): AppEntry? =
        apps.firstOrNull { it.key == stored }
            ?: apps.firstOrNull { "${it.packageName}/${it.activityName}" == stored }

    private fun launchHomeDoubleTap(): Boolean {
        val stored = Prefs.homeDoubleTapApp(this) ?: return false
        val entry = findAppByKey(repo.getApps().filter { !it.isSpecial }, stored)
        if (entry == null) {
            Toast.makeText(this, R.string.app_not_found, Toast.LENGTH_SHORT).show()
        } else {
            repo.launch(this, entry)
        }
        return true
    }

    private fun resolveShortcutEntry(slot: ShortcutSlot): AppEntry? {
        val apps = repo.getApps().filter { !it.isSpecial }
        val stored = Prefs.shortcut(this, slot.index)
        if (stored != null) {
            findAppByKey(apps, stored)?.let { return it }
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
        val aboutRow = footerRow(getString(R.string.about), 14f, 0xB3FFFFFF.toInt()) {
            startActivity(Intent(this, AboutActivity::class.java))
        }
        container.addView(divider)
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
        val all = repo.getApps()
        val searching = query.isNotEmpty()
        val filtered = if (searching) all.filter { it.displayLabel().contains(query, true) } else all
        if (searching != allAppsBottomUp) {
            allAppsBottomUp = searching
            appsList.setStackFromBottom(searching)
            if (searching) detachAppsFooter() else attachAppsFooter()
            if (!searching) resetAppsListScroll()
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

    @SuppressLint("WrongConstant", "PrivateApi")
    private fun expandQuickSettings() {
        try {
            val bar = getSystemService("statusbar")
            val cls = Class.forName("android.app.StatusBarManager")
            try {
                cls.getMethod("expandSettingsPanel").invoke(bar)
            } catch (_: Exception) {
                cls.getMethod("expandNotificationsPanel").invoke(bar)
            }
        } catch (_: Exception) {
            // Not supported on this device/ROM; ignore.
        }
    }

    private fun resetAppsListScroll() {
        if (!::appsList.isInitialized || !::allAppsAdapter.isInitialized) return
        if (allAppsAdapter.count > 0) appsList.setSelection(0)
        appsList.post {
            if (!destroyed && allAppsAdapter.count > 0) appsList.setSelection(0)
        }
    }

    private fun showHome() {
        clearInputFocus()
        hideKeyboard()
        if (appsSearchInput.text.isNotEmpty()) appsSearchInput.setText("")
        resetAppsListScroll()
        if (pager.currentPage == 0) return
        pager.showPage(0, animate = true)
    }

    // --------------------------------------------------------------- search

    private fun setupSearch() {
        searchContent.setOnClickListener { } // Keep taps inside from closing the overlay.

        suggestionsList.adapter = suggestionsAdapter
        suggestionsList.setOnItemClickListener { _, _, position, _ ->
            if (activeSearch == null) {
                performWebSearch(suggestionsAdapter.getItem(position) as String)
            }
        }

        searchAppsList.adapter = searchAppsAdapter
        searchAppsList.setOnItemClickListener { _, _, position, _ ->
            val active = activeSearch
            if (searchAppsList.adapter === shortcutAdapter) {
                Unit
            } else if (active == null) {
                val entry = searchAppsAdapter.getItem(position) as AppEntry
                closeSearch()
                repo.launch(this, entry)
            } else {
                when (active.kind) {
                    CustomSearchKind.CONTACTS_CALL, CustomSearchKind.CONTACTS_WA -> {
                        launchContact(contactsAdapter.getItem(position) as ContactEntry)
                    }
                    CustomSearchKind.YOUTUBE, CustomSearchKind.YOUTUBE_MUSIC -> {
                        val query = suggestionsAdapter.getItem(position) as String
                        performSearchUrl(active.searchUrl.orEmpty(), query)
                    }
                    CustomSearchKind.EXPENSE, CustomSearchKind.AI -> Unit
                }
            }
        }
        searchAppsList.setOnItemLongClickListener { _, _, position, _ ->
            if (activeSearch != null || searchAppsList.adapter === shortcutAdapter) {
                false
            } else {
                showAppMenu(searchAppsAdapter.getItem(position) as AppEntry)
                true
            }
        }

        noAppsView = findViewById(R.id.noApps)

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (suppressSearchWatcher) return@afterTextChanged
                handleSearchTextChanged(s?.toString().orEmpty())
            }
        })
        searchInput.onBackspaceAtStart = {
            if (activeSearch != null) {
                deactivateShortcut()
                true
            } else {
                false
            }
        }
        searchInput.onBackPressed = {
            if (searchOverlay.visibility == View.VISIBLE) {
                closeSearch()
                true
            } else {
                false
            }
        }
        searchInput.setOnEditorActionListener { _, actionId, event ->
            val isSearch = actionId == EditorInfo.IME_ACTION_SEARCH ||
                (event != null && event.keyCode == android.view.KeyEvent.KEYCODE_ENTER)
            if (!isSearch) return@setOnEditorActionListener false
            val active = activeSearch
            if (active == null) {
                performWebSearch(searchInput.text.toString())
            } else {
                when (active.kind) {
                    CustomSearchKind.YOUTUBE, CustomSearchKind.YOUTUBE_MUSIC -> {
                        performSearchUrl(active.searchUrl.orEmpty(), searchInput.text.toString())
                    }
                    CustomSearchKind.AI -> {
                        openAi(Providers.aiProvider(Prefs.aiOneId(this)), searchInput.text.toString())
                    }
                    CustomSearchKind.EXPENSE -> {
                        addExpenseFromSearch(searchInput.text.toString())
                    }
                    CustomSearchKind.CONTACTS_CALL, CustomSearchKind.CONTACTS_WA -> Unit
                }
            }
            true
        }

        aiButton1.setOnClickListener {
            openAi(Providers.aiProvider(Prefs.aiOneId(this)), searchInput.text.toString())
        }
        aiButton2.setOnClickListener {
            openAi(Providers.aiProvider(Prefs.aiTwoId(this)), searchInput.text.toString())
        }
    }

    private fun handleSearchTextChanged(raw: String) {
        val active = activeSearch
        if (active == null) {
            val shortcutMatches = SearchShortcuts.matching(raw)
            if (shortcutMatches.isNotEmpty()) {
                showShortcutList(shortcutMatches)
                return
            }
            val parsed = SearchShortcuts.parse(raw)
            if (parsed != null) {
                activateShortcut(parsed.first, parsed.second)
            } else {
                updateSearchResults()
                scheduleSuggestions(raw)
            }
            return
        }
        when (active.kind) {
            CustomSearchKind.CONTACTS_CALL, CustomSearchKind.CONTACTS_WA -> {
                updateContactResults(raw)
            }
            CustomSearchKind.EXPENSE -> {
                handleExpenseInput(raw)
            }
            CustomSearchKind.YOUTUBE, CustomSearchKind.YOUTUBE_MUSIC -> {
                scheduleSuggestions(raw, ds = "yt", custom = true)
            }
            CustomSearchKind.AI -> Unit
        }
    }

    private fun activateShortcut(shortcut: CustomSearch, initialQuery: String) {
        activeSearch = shortcut
        suppressSearchWatcher = true
        if (searchInput.text.toString() != initialQuery) {
            searchInput.setText(initialQuery)
            searchInput.setSelection(initialQuery.length)
        }
        suppressSearchWatcher = false

        clearSuggestionsAndCancel()
        contactsGeneration++
        handler.removeCallbacksAndMessages(CONTACT_TOKEN)
        contactsAdapter.setData(emptyList())
        searchAppsAdapter.setData(emptyList())
        noAppsView.visibility = View.GONE
        updateSearchLogo()
        aiButtonsRow.visibility = View.GONE
        suggestionsList.visibility = View.INVISIBLE

        when (shortcut.kind) {
            CustomSearchKind.CONTACTS_CALL, CustomSearchKind.CONTACTS_WA -> {
                searchAppsList.adapter = contactsAdapter
                if (!hasContactsPermission()) {
                    requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), REQ_CONTACTS)
                }
                updateContactResults(initialQuery)
            }
            CustomSearchKind.YOUTUBE, CustomSearchKind.YOUTUBE_MUSIC -> {
                searchAppsList.adapter = suggestionsAdapter
                suggestions.clear()
                suggestionsAdapter.notifyDataSetChanged()
                scheduleSuggestions(initialQuery, ds = "yt", custom = true)
            }
            CustomSearchKind.EXPENSE -> {
                searchAppsList.adapter = searchAppsAdapter
                searchAppsAdapter.setData(emptyList())
                handleExpenseInput(initialQuery)
            }
            CustomSearchKind.AI -> {
                searchAppsList.adapter = searchAppsAdapter
                searchAppsAdapter.setData(emptyList())
            }
        }
    }

    private fun deactivateShortcut() {
        if (activeSearch == null) return
        activeSearch = null
        contactsGeneration++
        handler.removeCallbacksAndMessages(CONTACT_TOKEN)
        contactsAdapter.setData(emptyList())
        searchAppsList.adapter = searchAppsAdapter
        noAppsView.visibility = View.GONE
        updateSearchLogo()
        aiButtonsRow.visibility = View.VISIBLE
        clearSuggestionsAndCancel()
        val text = searchInput.text.toString()
        updateSearchResults()
        scheduleSuggestions(text)
    }

    private fun updateSearchLogo() {
        val active = activeSearch
        if (active == null) {
            searchInput.setHint(R.string.search_home)
            searchLogo.setImageResource(R.drawable.ic_search)
            searchLogo.background = null
            searchLogo.backgroundTintList = null
            searchLogo.setPadding(0, 0, 0, 0)
            searchLogo.alpha = 0.8f
            return
        }
        searchInput.setHint(active.hintRes)
        val iconRes = if (active.kind == CustomSearchKind.AI) {
            Providers.aiProvider(Prefs.aiOneId(this)).iconRes
        } else {
            active.iconRes
        }
        searchLogo.setImageResource(iconRes)
        searchLogo.setBackgroundResource(R.drawable.bg_search_logo)
        searchLogo.backgroundTintList = ColorStateList.valueOf(active.logoColor)
        val pad = UiUtil.dp(this, 5)
        searchLogo.setPadding(pad, pad, pad, pad)
        searchLogo.alpha = 1f
    }

    private fun resetSearchUi() {
        activeSearch = null
        contactsGeneration++
        handler.removeCallbacksAndMessages(CONTACT_TOKEN)
        contactsAdapter.setData(emptyList())
        searchAppsAdapter.setData(emptyList())
        searchAppsList.adapter = searchAppsAdapter
        clearSuggestionsAndCancel()
        noAppsView.visibility = View.GONE
        updateSearchLogo()
        aiButtonsRow.visibility = View.VISIBLE
    }

    private fun openSearch() {
        suppressSearchWatcher = true
        searchOverlay.visibility = View.VISIBLE
        searchInput.setText("")
        suppressSearchWatcher = false
        resetSearchUi()
        updateAiButtons()
        searchInput.requestFocus()
        searchInput.post {
            if (destroyed) return@post
            val imm = getSystemService(InputMethodManager::class.java)
            imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                pager.setRenderEffect(
                    RenderEffect.createBlurEffect(24f, 24f, Shader.TileMode.CLAMP)
                )
            } catch (_: Exception) {
                // Blur is optional; the dim layer alone still works.
            }
        }
    }

    private fun closeSearch() {
        suppressSearchWatcher = true
        searchOverlay.visibility = View.GONE
        searchInput.setText("")
        suppressSearchWatcher = false
        resetSearchUi()
        searchInput.clearFocus()
        suggestionsList.visibility = View.GONE
        hideKeyboard()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            pager.setRenderEffect(null)
        }
    }

    private fun updateAiButtons() {
        val first = Providers.aiProvider(Prefs.aiOneId(this))
        aiIcon1.setImageResource(first.iconRes)
        aiLabel1.text = first.name
        val second = Providers.aiProvider(Prefs.aiTwoId(this))
        aiIcon2.setImageResource(second.iconRes)
        aiLabel2.text = second.name
        if (activeSearch?.kind == CustomSearchKind.AI) updateSearchLogo()
    }

    private fun showShortcutList(shortcuts: List<CustomSearch>) {
        clearSuggestionsAndCancel()
        contactsGeneration++
        handler.removeCallbacksAndMessages(CONTACT_TOKEN)
        contactsAdapter.setData(emptyList())
        searchAppsAdapter.setData(emptyList())
        noAppsView.visibility = View.GONE
        searchAppsList.adapter = shortcutAdapter
        shortcutAdapter.setData(shortcuts)
        updateSearchLogo()
        aiButtonsRow.visibility = View.VISIBLE
    }

    private fun handleExpenseInput(raw: String) {
        val query = raw.trim()
        if (query.isEmpty()) {
            noAppsView.visibility = View.GONE
            return
        }
        val cents = ExpenseRepository.parseAmountToCents(query)
        if (cents == null) {
            noAppsView.setText(R.string.expense_invalid)
            noAppsView.visibility = View.VISIBLE
            return
        }
        noAppsView.setText(
            getString(R.string.expense_add_hint, ExpenseRepository.formatCents(cents))
        )
        noAppsView.visibility = View.VISIBLE
        if (raw.last().isWhitespace()) addExpenseFromSearch(query)
    }

    private fun addExpenseFromSearch(raw: String) {
        val cents = ExpenseRepository.parseAmountToCents(raw)
        if (cents == null) {
            Toast.makeText(this, R.string.expense_invalid, Toast.LENGTH_SHORT).show()
            return
        }
        ExpenseRepository.addExpense(this, cents)
        Toast.makeText(this, R.string.expense_added, Toast.LENGTH_SHORT).show()
        closeSearch()
        showHome()
    }

    private fun updateSearchResults() {
        if (!::noAppsView.isInitialized) return
        if (activeSearch != null) return
        searchAppsList.adapter = searchAppsAdapter
        noAppsView.setText(R.string.no_apps)
        val query = searchInput.text.toString().trim()
        if (query.isEmpty()) {
            searchAppsAdapter.setData(emptyList())
            noAppsView.visibility = View.GONE
            return
        }
        val results = repo.getApps().filter { it.displayLabel().contains(query, true) }
        searchAppsAdapter.setData(results.reversed())
        noAppsView.visibility = if (results.isEmpty()) View.VISIBLE else View.GONE
        if (results.isNotEmpty()) scrollListToBottom(searchAppsList, searchAppsAdapter)
    }

    private fun hasContactsPermission(): Boolean =
        checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    private fun updateContactResults(raw: String) {
        val active = activeSearch ?: return
        if (active.kind != CustomSearchKind.CONTACTS_CALL &&
            active.kind != CustomSearchKind.CONTACTS_WA
        ) {
            return
        }
        contactsGeneration++
        val generation = contactsGeneration
        handler.removeCallbacksAndMessages(CONTACT_TOKEN)
        val query = raw.trim()
        if (query.isEmpty() || !hasContactsPermission()) {
            contactsAdapter.setData(emptyList())
            noAppsView.visibility = View.GONE
            return
        }
        handler.postAtTime(
            {
                if (destroyed || generation != contactsGeneration) return@postAtTime
                if (contentWorker.isShutdown) return@postAtTime
                val appContext = applicationContext
                contentWorker.execute {
                    val results = ContactsRepository.query(appContext, query)
                    handler.post {
                        if (destroyed || generation != contactsGeneration) return@post
                        val current = activeSearch
                        if (current != null && (current.kind == CustomSearchKind.CONTACTS_CALL ||
                                current.kind == CustomSearchKind.CONTACTS_WA)
                        ) {
                            contactsAdapter.setData(results)
                            noAppsView.setText(R.string.no_results)
                            noAppsView.visibility = if (results.isEmpty()) View.VISIBLE else View.GONE
                        }
                    }
                }
            },
            CONTACT_TOKEN,
            SystemClock.uptimeMillis() + 120L
        )
    }

    private fun launchContact(contact: ContactEntry) {
        val active = activeSearch ?: return
        when (active.kind) {
            CustomSearchKind.CONTACTS_CALL -> startCall(contact.number)
            CustomSearchKind.CONTACTS_WA -> openWhatsApp(contact.number)
            else -> Unit
        }
    }

    private fun startCall(number: String) {
        val trimmed = number.trim()
        if (trimmed.isEmpty()) return
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            pendingCallNumber = trimmed
            requestPermissions(arrayOf(Manifest.permission.CALL_PHONE), REQ_CALL)
            return
        }
        performCall(trimmed)
    }

    private fun performCall(number: String) {
        closeSearch()
        try {
            startActivity(Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null)))
        } catch (_: Exception) {
            performDial(number)
        }
    }

    private fun performDial(number: String) {
        if (searchOverlay.visibility == View.VISIBLE) closeSearch()
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)))
        } catch (_: Exception) {
        }
    }

    private fun openWhatsApp(number: String) {
        val digits = number.filter { it.isDigit() }
        if (digits.isEmpty()) return
        closeSearch()
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("whatsapp://send?phone=$digits")))
        } catch (_: Exception) {
            openUrl("https://wa.me/$digits")
        }
    }

    private fun clearSuggestionsAndCancel() {
        suggestGeneration++
        handler.removeCallbacksAndMessages(SUGGEST_TOKEN)
        cancelPendingSuggestionConnection(forDestroy = false)
        suggestions.clear()
        suggestionsAdapter.notifyDataSetChanged()
        suggestionsList.visibility = View.INVISIBLE
    }

    private fun scheduleSuggestions(query: String, ds: String? = null, custom: Boolean = false) {
        suggestGeneration++
        val generation = suggestGeneration
        cancelPendingSuggestionConnection(forDestroy = false)
        handler.removeCallbacksAndMessages(SUGGEST_TOKEN)
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            suggestions.clear()
            suggestionsAdapter.notifyDataSetChanged()
            suggestionsList.visibility = View.INVISIBLE
            return
        }
        handler.postAtTime(
            { fetchSuggestions(trimmed, generation, ds, custom) },
            SUGGEST_TOKEN,
            SystemClock.uptimeMillis() + 180L
        )
    }

    private fun cancelPendingSuggestionConnection(forDestroy: Boolean) {
        val stale = suggestConnection.getAndSet(null) ?: return
        if (!forDestroy && !worker.isShutdown) {
            worker.execute {
                try {
                    stale.disconnect()
                } catch (_: Exception) {
                }
            }
        } else {
            Thread {
                try {
                    stale.disconnect()
                } catch (_: Exception) {
                }
            }.start()
        }
    }

    private fun fetchSuggestions(query: String, generation: Int, ds: String?, custom: Boolean) {
        if (destroyed || suggestWorker.isShutdown) return
        suggestWorker.execute {
            if (destroyed || generation != suggestGeneration) return@execute
            val result = ArrayList<String>()
            var connection: HttpURLConnection? = null
            try {
                val encoded = URLEncoder.encode(query, "UTF-8")
                val dsPart = if (ds.isNullOrEmpty()) "" else "&ds=$ds"
                val url = URL("https://suggestqueries.google.com/complete/search?client=firefox&hl=en$dsPart&q=$encoded")
                val opened = url.openConnection() as HttpURLConnection
                connection = opened
                suggestConnection.set(opened)
                if (destroyed || generation != suggestGeneration) {
                    return@execute
                }
                opened.connectTimeout = 2500
                opened.readTimeout = 2500
                opened.requestMethod = "GET"
                val body = readBoundedText(opened)
                if (destroyed || generation != suggestGeneration) return@execute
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
                suggestConnection.compareAndSet(connection, null)
                try {
                    connection?.disconnect()
                } catch (_: Exception) {
                }
            }
            if (destroyed) return@execute
            handler.post {
                if (destroyed || generation != suggestGeneration ||
                    searchOverlay.visibility != View.VISIBLE
                ) {
                    return@post
                }
                val validTarget = if (custom) {
                    val kind = activeSearch?.kind
                    kind == CustomSearchKind.YOUTUBE || kind == CustomSearchKind.YOUTUBE_MUSIC
                } else {
                    activeSearch == null
                }
                if (!validTarget) return@post
                suggestions.clear()
                suggestions.addAll(result)
                suggestionsAdapter.notifyDataSetChanged()
                if (custom) {
                    if (result.isNotEmpty()) scrollListToBottom(searchAppsList, suggestionsAdapter)
                } else {
                    suggestionsList.visibility = if (result.isEmpty()) View.INVISIBLE else View.VISIBLE
                    if (result.isNotEmpty()) scrollListToBottom(suggestionsList, suggestionsAdapter)
                }
            }
        }
    }

    private fun readBoundedText(connection: HttpURLConnection, maxBytes: Int = 65536): String {
        connection.inputStream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var remaining = maxBytes
            while (remaining > 0) {
                val read = input.read(buf, 0, minOf(buf.size, remaining))
                if (read <= 0) break
                out.write(buf, 0, read)
                remaining -= read
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }

    private fun performWebSearch(rawQuery: String) {
        val engine = Providers.searchEngine(Prefs.searchEngineId(this))
        performSearchUrl(engine.url, rawQuery)
    }

    private fun performSearchUrl(template: String, rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isEmpty()) return
        val url = template.replace("{q}", URLEncoder.encode(query, "UTF-8"))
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

    private fun clearInputFocus() {
        if (searchInput.hasFocus()) searchInput.clearFocus()
        if (appsSearchInput.hasFocus()) appsSearchInput.clearFocus()
    }

    private fun hideKeyboard() {
        val imm = getSystemService(InputMethodManager::class.java)
        imm.hideSoftInputFromWindow(window.decorView.windowToken, 0)
    }

    // ----------------------------------------------------------- app menu

    private fun showAppMenu(entry: AppEntry) {
        if (entry.isSpecial) return
        appMenuDialog?.dismiss()
        appMenuDialog = null
        val shortcuts = repo.shortcuts(entry)
        val dialog = Dialog(this)
        val view = layoutInflater.inflate(R.layout.dialog_app_menu, null, false)
        bindAppIcon(view.findViewById(R.id.menuAppIcon), entry, 42)
        view.findViewById<TextView>(R.id.menuAppTitle).text = entry.displayLabel()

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
                if (searchOverlay.visibility == View.VISIBLE) closeSearch()
                if (pager.currentPage == 1) showHome()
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
        dialog.setOnDismissListener {
            if (appMenuDialog === dialog) appMenuDialog = null
        }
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
                if (roleManager.isRoleHeld(RoleManager.ROLE_HOME)) return true
            }
            // Some ROMs set the Home handler without reporting the role through
            // RoleManager. Fall back to the system's resolved default handler.
            @Suppress("DEPRECATION")
            val resolved = packageManager.resolveActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.MATCH_DEFAULT_ONLY
            )
            resolved?.activityInfo?.packageName == packageName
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

    private fun bindAppIcon(view: ImageView, entry: AppEntry, sizeDp: Int) {
        val px = UiUtil.dp(this, sizeDp)
        val cacheKey = "${entry.key}@$px"
        view.tag = cacheKey
        view.background = null
        view.backgroundTintList = null
        view.setPadding(0, 0, 0, 0)
        val cached = circularIconCache.get(cacheKey)
        if (cached != null) {
            view.setImageBitmap(cached)
            return
        }
        view.setImageDrawable(null)
        if (destroyed || iconWorker.isShutdown) return
        iconWorker.execute {
            if (destroyed) return@execute
            val bitmap = UiUtil.circularIcon(repo.loadIcon(entry), px)
            if (destroyed) return@execute
            handler.post {
                if (destroyed) return@post
                circularIconCache.put(cacheKey, bitmap)
                if (view.tag == cacheKey) {
                    view.setImageBitmap(bitmap)
                }
            }
        }
    }

    private fun bindContactIcon(view: ImageView, contact: ContactEntry, sizeDp: Int) {
        val px = UiUtil.dp(this, sizeDp)
        val color = ContactsRepository.avatarColor(contact.name)
        val photoUri = contact.photoUri
        val cacheKey = if (photoUri != null) {
            "contact:$photoUri@$px"
        } else {
            "letter:${contact.name}|$color@$px"
        }
        view.tag = cacheKey
        view.background = null
        view.backgroundTintList = null
        view.setPadding(0, 0, 0, 0)
        val cached = circularIconCache.get(cacheKey)
        if (cached != null) {
            view.setImageBitmap(cached)
            return
        }
        if (photoUri == null) {
            val avatar = UiUtil.letterAvatar(contact.name, color, px, uiTypeface)
            circularIconCache.put(cacheKey, avatar)
            view.setImageBitmap(avatar)
            return
        }
        view.setImageDrawable(null)
        if (destroyed || iconWorker.isShutdown) return
        val typeface = uiTypeface
        iconWorker.execute {
            if (destroyed) return@execute
            val bitmap = loadContactBitmap(photoUri, contact.name, color, px, typeface)
            if (destroyed) return@execute
            handler.post {
                if (destroyed) return@post
                circularIconCache.put(cacheKey, bitmap)
                if (view.tag == cacheKey) {
                    view.setImageBitmap(bitmap)
                }
            }
        }
    }

    private fun loadContactBitmap(
        photoUri: String,
        name: String,
        color: Int,
        px: Int,
        typeface: Typeface
    ): Bitmap {
        val photo = try {
            contentResolver.openInputStream(Uri.parse(photoUri))?.use { input ->
                val bitmap = BitmapFactory.decodeStream(input)
                if (bitmap != null) {
                    UiUtil.circularIcon(BitmapDrawable(resources, bitmap), px)
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
        return photo ?: UiUtil.letterAvatar(name, color, px, typeface)
    }

    private fun bindShortcutIcon(view: ImageView, shortcut: CustomSearch, sizeDp: Int) {
        val iconRes = if (shortcut.kind == CustomSearchKind.AI) {
            Providers.aiProvider(Prefs.aiOneId(this)).iconRes
        } else {
            shortcut.iconRes
        }
        val pad = UiUtil.dp(this, 4)
        view.setImageResource(iconRes)
        view.setBackgroundResource(R.drawable.bg_search_logo)
        view.backgroundTintList = ColorStateList.valueOf(shortcut.logoColor)
        view.setPadding(pad, pad, pad, pad)
        view.scaleType = ImageView.ScaleType.CENTER_INSIDE
    }

    private fun releaseWallpaperBitmap() {
        loadedWallpaperUri = null
        if (::wallpaper.isInitialized) {
            wallpaper.setImageDrawable(null)
            wallpaper.visibility = View.GONE
        }
    }

    private fun applyWallpaper() {
        val intensity = Prefs.wallpaperIntensity(this)
        val uriString = Prefs.wallpaperUri(this)
        if (uriString == null || intensity >= 100) {
            releaseWallpaperBitmap()
            wallpaperDim.alpha = 1f
            return
        }
        wallpaperDim.alpha = intensity / 100f
        if (uriString == loadedWallpaperUri) return
        loadedWallpaperUri = uriString
        wallpaper.visibility = View.INVISIBLE
        val maxWidth = resources.displayMetrics.widthPixels.coerceAtLeast(1)
        val maxHeight = resources.displayMetrics.heightPixels.coerceAtLeast(1)
        if (destroyed || worker.isShutdown) return
        worker.execute {
            val bitmap = loadWallpaperBitmap(Uri.parse(uriString), maxWidth, maxHeight)
            if (destroyed) return@execute
            handler.post {
                if (destroyed || loadedWallpaperUri != uriString) return@post
                if (bitmap != null) {
                    wallpaper.setImageBitmap(bitmap)
                    wallpaper.visibility = View.VISIBLE
                } else {
                    releaseWallpaperBitmap()
                }
            }
        }
    }

    private fun loadWallpaperBitmap(uri: Uri, maxWidth: Int, maxHeight: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > maxWidth || bounds.outHeight / sample > maxHeight) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    // -------------------------------------------------------------- adapters

    private class AppViewHolder(val name: TextView, val icon: ImageView)

    private inner class AppAdapter(private val searchStyle: Boolean) : BaseAdapter() {

        private var data: List<AppEntry> = emptyList()

        fun setData(list: List<AppEntry>) {
            if (data == list) return
            data = list
            notifyDataSetChanged()
        }

        override fun getCount(): Int = data.size
        override fun getItem(position: Int): Any = data[position]
        override fun getItemId(position: Int): Long = data[position].key.hashCode().toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view: View
            val holder: AppViewHolder
            if (convertView == null) {
                view = LayoutInflater.from(this@MainActivity)
                    .inflate(if (searchStyle) R.layout.row_search_app else R.layout.row_app, parent, false)
                holder = AppViewHolder(
                    view.findViewById(R.id.appName),
                    view.findViewById(R.id.appIcon)
                )
                view.tag = holder
            } else {
                view = convertView
                holder = view.tag as AppViewHolder
            }
            val entry = data[position]
            holder.name.text = entry.displayLabel()
            holder.name.typeface = uiTypeface
            bindAppIcon(holder.icon, entry, if (searchStyle) 24 else 30)
            return view
        }
    }

    private class ShortcutGridView(
        val left: View,
        val leftIcon: ImageView,
        val leftLabel: TextView,
        val right: View,
        val rightIcon: ImageView,
        val rightLabel: TextView
    )

    private inner class ShortcutAdapter : BaseAdapter() {

        private var data: List<CustomSearch> = emptyList()

        fun setData(list: List<CustomSearch>) {
            if (data == list) return
            data = list
            notifyDataSetChanged()
        }

        override fun getCount(): Int = (data.size + 1) / 2
        override fun getItem(position: Int): Any = data[position * 2]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view: View
            val holder: ShortcutGridView
            if (convertView == null) {
                view = LayoutInflater.from(this@MainActivity)
                    .inflate(R.layout.row_shortcut_grid, parent, false)
                holder = ShortcutGridView(
                    view.findViewById(R.id.shortcutLeft),
                    view.findViewById(R.id.shortcutLeftIcon),
                    view.findViewById(R.id.shortcutLeftLabel),
                    view.findViewById(R.id.shortcutRight),
                    view.findViewById(R.id.shortcutRightIcon),
                    view.findViewById(R.id.shortcutRightLabel)
                )
                view.tag = holder
            } else {
                view = convertView
                holder = view.tag as ShortcutGridView
            }
            bindShortcutCell(holder.left, holder.leftIcon, holder.leftLabel, data.getOrNull(position * 2))
            bindShortcutCell(holder.right, holder.rightIcon, holder.rightLabel, data.getOrNull(position * 2 + 1))
            return view
        }

        private fun bindShortcutCell(
            cell: View,
            icon: ImageView,
            label: TextView,
            shortcut: CustomSearch?
        ) {
            if (shortcut == null) {
                cell.visibility = View.INVISIBLE
                cell.setOnClickListener(null)
                return
            }
            cell.visibility = View.VISIBLE
            label.text = "${shortcut.prefix} - ${getString(shortcut.hintRes)}"
            label.typeface = uiTypeface
            bindShortcutIcon(icon, shortcut, 22)
            cell.setOnClickListener { activateShortcut(shortcut, "") }
        }
    }

    private inner class ContactAdapter : BaseAdapter() {

        private var data: List<ContactEntry> = emptyList()

        fun setData(list: List<ContactEntry>) {
            if (data == list) return
            data = list
            notifyDataSetChanged()
        }

        override fun getCount(): Int = data.size
        override fun getItem(position: Int): Any = data[position]
        override fun getItemId(position: Int): Long = data[position].number.hashCode().toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view: View
            val holder: AppViewHolder
            if (convertView == null) {
                view = LayoutInflater.from(this@MainActivity)
                    .inflate(R.layout.row_search_app, parent, false)
                holder = AppViewHolder(
                    view.findViewById(R.id.appName),
                    view.findViewById(R.id.appIcon)
                )
                view.tag = holder
            } else {
                view = convertView
                holder = view.tag as AppViewHolder
            }
            val contact = data[position]
            holder.name.text = contact.name
            holder.name.typeface = uiTypeface
            bindContactIcon(holder.icon, contact, 24)
            return view
        }
    }

    private class SuggestionViewHolder(val text: TextView, var currentValue: String = "")

    private inner class SuggestionAdapter : BaseAdapter() {
        override fun getCount(): Int = suggestions.size
        override fun getItem(position: Int): Any = suggestions[suggestions.size - 1 - position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view: View
            val holder: SuggestionViewHolder
            if (convertView == null) {
                view = LayoutInflater.from(this@MainActivity)
                    .inflate(R.layout.row_suggestion, parent, false)
                holder = SuggestionViewHolder(view.findViewById(R.id.suggestionText))
                view.findViewById<View>(R.id.suggestionArrow).setOnClickListener {
                    val value = holder.currentValue
                    searchInput.setText(value)
                    searchInput.setSelection(value.length)
                    searchInput.requestFocus()
                }
                view.tag = holder
            } else {
                view = convertView
                holder = view.tag as SuggestionViewHolder
            }
            val value = getItem(position) as String
            holder.currentValue = value
            holder.text.text = value
            holder.text.typeface = uiTypeface
            return view
        }
    }

    companion object {
        private const val REQ_ROLE = 1001
        private const val REQ_CONTACTS = 1002
        private const val REQ_CALL = 1003
        private val SUGGEST_TOKEN = Any()
        private val CONTACT_TOKEN = Any()
    }
}