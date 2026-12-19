package com.minimalist.launcher

import android.app.Activity
import android.app.AppOpsManager
import android.app.Dialog
import android.app.role.RoleManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {

    private lateinit var container: LinearLayout
    private lateinit var repo: AppRepository
    private val dialogs = ArrayList<Dialog>()
    private val rowUpdaters = ArrayList<() -> Unit>()
    private var currentApps: List<AppEntry> = emptyList()
    private var appliedUiFontId: String? = null
    private var resumed = false

    private val repoListener: (List<AppEntry>) -> Unit = {
        if (resumed) refreshRows()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        container = findViewById(R.id.settingsContainer)
        repo = AppRepository.get(this)
        repo.addListener(repoListener)

        findViewById<View>(R.id.backButton).setOnClickListener { finish() }
        buildRows()
        applyFont()
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        refreshRows()
    }

    override fun onPause() {
        resumed = false
        super.onPause()
    }

    override fun onDestroy() {
        for (dialog in dialogs.toList()) {
            dialog.setOnDismissListener(null)
            if (dialog.isShowing) dialog.dismiss()
        }
        dialogs.clear()
        rowUpdaters.clear()
        repo.removeListener(repoListener)
        super.onDestroy()
    }

    private fun applyFont() {
        val uiFontId = Prefs.uiFontId(this)
        if (uiFontId == appliedUiFontId) return
        appliedUiFontId = uiFontId
        val typeface = UiUtil.loadTypeface(this, uiFontId)
        UiUtil.applyTypeface(findViewById(android.R.id.content), typeface)
    }

    private fun refreshRows() {
        currentApps = repo.getApps().filter { !it.isSettings }
        for (updater in rowUpdaters) updater()
        applyFont()
    }

    private fun buildRows() {
        container.removeAllViews()
        rowUpdaters.clear()
        currentApps = repo.getApps().filter { !it.isSettings }

        addRow(
            getString(R.string.clock_format),
            { if (Prefs.clock24(this)) getString(R.string.clock_24) else getString(R.string.clock_12) }
        ) { showClockFormatDialog() }

        addRow(getString(R.string.clock_font), { fontName(Prefs.clockFontId(this)) }) {
            showFontDialog(clock = true)
        }
        addRow(getString(R.string.interface_font), { fontName(Prefs.uiFontId(this)) }) {
            showFontDialog(clock = false)
        }

        for (slot in SHORTCUTS) {
            addRow(getString(slot.labelRes), { shortcutLabel(slot.index) }) {
                showAppPicker(
                    title = getString(R.string.choose_shortcut_app, getString(slot.labelRes)),
                    noneLabel = getString(R.string.default_auto),
                    stored = Prefs.shortcut(this, slot.index)
                ) { selected ->
                    Prefs.setShortcut(this, slot.index, selected)
                }
            }
        }

        addRow(getString(R.string.home_double_tap), { homeDoubleTapLabel() }) {
            showAppPicker(
                title = getString(R.string.home_double_tap),
                noneLabel = getString(R.string.none),
                stored = Prefs.homeDoubleTapApp(this)
            ) { selected ->
                Prefs.setHomeDoubleTapApp(this, selected)
            }
        }

        addRow(
            getString(R.string.adan_location),
            { Prefs.adanLocation(this) ?: getString(R.string.none) }
        ) { showAdanLocationDialog() }

        addRow(getString(R.string.search_engine), { Providers.searchEngine(Prefs.searchEngineId(this)).name }) {
            showSearchEngineDialog()
        }
        addRow(getString(R.string.ai_provider_one), { Providers.aiProvider(Prefs.aiOneId(this)).name }) {
            showAiDialog(first = true)
        }
        addRow(getString(R.string.ai_provider_two), { Providers.aiProvider(Prefs.aiTwoId(this)).name }) {
            showAiDialog(first = false)
        }

        addRow(
            getString(R.string.wallpaper),
            {
                getString(
                    if (Prefs.wallpaperUri(this) == null) R.string.wallpaper_black
                    else R.string.wallpaper_image
                )
            }
        ) { chooseWallpaper() }

        addRow(getString(R.string.wallpaper_reset), { "" }) { resetWallpaper() }

        addIntensityRow()

        addRow(
            getString(R.string.default_launcher_setting),
            { getString(if (isDefaultLauncher()) R.string.set else R.string.not_set) }
        ) { requestDefaultLauncher() }

        addRow(
            getString(R.string.usage_access_setting),
            { getString(if (hasUsageAccess()) R.string.granted else R.string.not_granted) }
        ) {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }

        addRow(
            getString(R.string.expenses),
            { ExpenseRepository.formatCents(ExpenseRepository.totalCents(this)) }
        ) {
            startActivity(Intent(this, ExpensesActivity::class.java))
        }

        addRow(getString(R.string.about), { "" }) {
            startActivity(Intent(this, AboutActivity::class.java))
        }
    }

    private fun addRow(title: String, valueProvider: () -> String, onClick: () -> Unit) {
        val row = layoutInflater.inflate(R.layout.row_setting, container, false)
        row.findViewById<TextView>(R.id.settingTitle).text = title
        val valueView = row.findViewById<TextView>(R.id.settingValue)
        valueView.text = valueProvider()
        rowUpdaters.add { valueView.text = valueProvider() }
        row.setOnClickListener { onClick() }
        container.addView(row)
    }

    private fun addIntensityRow() {
        val block = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(UiUtil.dp(this@SettingsActivity, 24), UiUtil.dp(this@SettingsActivity, 14),
                UiUtil.dp(this@SettingsActivity, 24), UiUtil.dp(this@SettingsActivity, 6))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = getString(R.string.wallpaper_intensity)
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 16f
        }
        val value = TextView(this).apply {
            text = getString(R.string.percentage, Prefs.wallpaperIntensity(this@SettingsActivity))
            setTextColor(0xB3FFFFFF.toInt())
            textSize = 14f
        }
        header.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(value)

        val seekBar = SeekBar(this).apply {
            max = 100
            progress = Prefs.wallpaperIntensity(this@SettingsActivity)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                    value.text = getString(R.string.percentage, progress)
                }

                override fun onStartTrackingTouch(bar: SeekBar) = Unit
                override fun onStopTrackingTouch(bar: SeekBar) {
                    Prefs.setWallpaperIntensity(this@SettingsActivity, bar.progress)
                }
            })
        }
        rowUpdaters.add {
            val intensity = Prefs.wallpaperIntensity(this)
            if (seekBar.progress != intensity) seekBar.progress = intensity
            value.text = getString(R.string.percentage, intensity)
        }
        block.addView(header)
        block.addView(seekBar)
        container.addView(block)
    }

    private fun fontName(id: String): String = when (id) {
        "outfit" -> getString(R.string.font_outfit)
        "inter" -> getString(R.string.font_inter)
        else -> getString(R.string.font_system)
    }

    private fun entryMatchesStored(entry: AppEntry, stored: String): Boolean =
        entry.key == stored || "${entry.packageName}/${entry.activityName}" == stored

    private fun appLabel(stored: String?, fallbackRes: Int): String {
        if (stored == null) return getString(fallbackRes)
        return currentApps.firstOrNull { entryMatchesStored(it, stored) }?.displayLabel()
            ?: getString(fallbackRes)
    }

    private fun shortcutLabel(index: Int): String =
        appLabel(Prefs.shortcut(this, index), R.string.choose_app)

    private fun homeDoubleTapLabel(): String =
        appLabel(Prefs.homeDoubleTapApp(this), R.string.none)

    private fun showChooser(
        title: String,
        choices: List<ThemedDialogs.Choice>,
        selectedIndex: Int,
        onSelect: (Int) -> Unit
    ) {
        val dialog = ThemedDialogs.showChooser(this, title, choices, selectedIndex, onSelect)
        dialogs.add(dialog)
        dialog.setOnDismissListener { dialogs.remove(dialog) }
    }

    private fun showClockFormatDialog() {
        val choices = listOf(
            ThemedDialogs.Choice(getString(R.string.clock_24)),
            ThemedDialogs.Choice(getString(R.string.clock_12))
        )
        val checked = if (Prefs.clock24(this)) 0 else 1
        showChooser(getString(R.string.clock_format), choices, checked) { which ->
            Prefs.setClock24(this, which == 0)
            refreshRows()
        }
    }

    private fun showFontDialog(clock: Boolean) {
        val names = if (clock) {
            arrayOf(getString(R.string.font_outfit), getString(R.string.font_inter), getString(R.string.font_system))
        } else {
            arrayOf(getString(R.string.font_inter), getString(R.string.font_outfit), getString(R.string.font_system))
        }
        val ids = if (clock) arrayOf("outfit", "inter", "system") else arrayOf("inter", "outfit", "system")
        val currentId = if (clock) Prefs.clockFontId(this) else Prefs.uiFontId(this)
        val checked = ids.indexOf(currentId).coerceAtLeast(0)
        val choices = names.map { ThemedDialogs.Choice(it) }
        showChooser(
            getString(if (clock) R.string.clock_font else R.string.interface_font),
            choices,
            checked
        ) { which ->
            if (clock) Prefs.setClockFontId(this, ids[which]) else Prefs.setUiFontId(this, ids[which])
            refreshRows()
        }
    }

    private fun showSearchEngineDialog() {
        val engines = Providers.searchEngines
        val choices = engines.map { ThemedDialogs.Choice(it.name) }
        val checked = engines.indexOfFirst { it.id == Prefs.searchEngineId(this) }.coerceAtLeast(0)
        showChooser(getString(R.string.search_engine), choices, checked) { which ->
            Prefs.setSearchEngineId(this, engines[which].id)
            refreshRows()
        }
    }

    private fun showAiDialog(first: Boolean) {
        val providers = Providers.aiProviders
        val currentId = if (first) Prefs.aiOneId(this) else Prefs.aiTwoId(this)
        val checked = providers.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        val choices = providers.map { ThemedDialogs.Choice(it.name, it.iconRes) }
        showChooser(
            getString(if (first) R.string.ai_provider_one else R.string.ai_provider_two),
            choices,
            checked
        ) { which ->
            if (first) Prefs.setAiOneId(this, providers[which].id)
            else Prefs.setAiTwoId(this, providers[which].id)
            refreshRows()
        }
    }

    private fun showAppPicker(
        title: String,
        noneLabel: String,
        stored: String?,
        onSave: (String?) -> Unit
    ) {
        val apps = currentApps
        val selected = if (stored == null) {
            0
        } else {
            val found = apps.indexOfFirst { entryMatchesStored(it, stored) }
            if (found >= 0) found + 1 else 0
        }
        val choices = ArrayList<ThemedDialogs.Choice>(apps.size + 1)
        choices.add(ThemedDialogs.Choice(noneLabel))
        for (entry in apps) choices.add(ThemedDialogs.Choice(entry.displayLabel()))
        showChooser(title, choices, selected) { which ->
            onSave(if (which == 0) null else apps[which - 1].key)
            refreshRows()
        }
    }

    private fun showAdanLocationDialog() {
        val current = Prefs.adanLocation(this)
        val dialog = ThemedDialogs.showInput(
            activity = this,
            title = getString(R.string.adan_location),
            subtitle = getString(R.string.adan_location_description),
            hint = getString(R.string.adan_location_hint),
            initialValue = current,
            positiveLabel = getString(R.string.save),
            negativeLabel = getString(R.string.cancel),
            neutralLabel = if (current != null) getString(R.string.clear) else null,
            onSave = { value ->
                val normalized = value.trim().takeIf { it.isNotEmpty() }
                if (normalized != current) {
                    Prefs.setAdanLocation(this, normalized)
                    AdanRepository.clearCache(this)
                }
                refreshRows()
            },
            onNeutral = {
                Prefs.setAdanLocation(this, null)
                AdanRepository.clearCache(this)
                refreshRows()
            }
        )
        dialogs.add(dialog)
        dialog.setOnDismissListener { dialogs.remove(dialog) }
    }

    private fun chooseWallpaper() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        try {
            startActivityForResult(intent, REQ_IMAGE)
        } catch (_: Exception) {
            // No document picker available.
        }
    }

    private fun releaseWallpaperPermission(uriString: String?) {
        if (uriString == null) return
        try {
            contentResolver.releasePersistableUriPermission(
                Uri.parse(uriString),
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {
            // The grant may not be persistable or may already be gone.
        }
    }

    private fun resetWallpaper() {
        val old = Prefs.wallpaperUri(this)
        Prefs.setWallpaperUri(this, null)
        releaseWallpaperPermission(old)
        refreshRows()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_IMAGE && resultCode == RESULT_OK) {
            val uri: Uri = data?.data ?: return
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                Toast.makeText(this, R.string.wallpaper_permission_failed, Toast.LENGTH_SHORT).show()
                return
            } catch (_: Exception) {
                Toast.makeText(this, R.string.wallpaper_permission_failed, Toast.LENGTH_SHORT).show()
                return
            }
            val old = Prefs.wallpaperUri(this)
            Prefs.setWallpaperUri(this, uri.toString())
            if (old != uri.toString()) releaseWallpaperPermission(old)
            refreshRows()
        }
    }

    private fun requestDefaultLauncher() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val roleManager = getSystemService(RoleManager::class.java)
                if (roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    startActivity(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
                    return
                }
            } catch (_: Exception) {
                // Fall through.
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
                getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)
            } else {
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                packageManager.resolveActivity(intent, 0)?.activityInfo?.packageName == packageName
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun hasUsageAccess(): Boolean {
        return try {
            getSystemService(AppOpsManager::class.java).checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                packageName
            ) == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            false
        }
    }

    private data class Slot(val index: Int, val labelRes: Int)

    companion object {
        private const val REQ_IMAGE = 2001

        private val SHORTCUTS = listOf(
            Slot(0, R.string.shortcut_phone),
            Slot(1, R.string.shortcut_messages),
            Slot(2, R.string.shortcut_calculator),
            Slot(3, R.string.shortcut_pay)
        )
    }
}
