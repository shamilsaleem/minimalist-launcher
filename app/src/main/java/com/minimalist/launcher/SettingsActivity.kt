package com.minimalist.launcher

import android.app.Activity
import android.app.AlertDialog
import android.app.AppOpsManager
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

class SettingsActivity : Activity() {

    private lateinit var container: LinearLayout
    private lateinit var repo: AppRepository

    private val repoListener: (List<AppEntry>) -> Unit = { buildRows() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        container = findViewById(R.id.settingsContainer)
        repo = AppRepository.get(this)
        repo.addListener(repoListener)

        findViewById<View>(R.id.backButton).setOnClickListener { finish() }
        applyFont()
    }

    override fun onResume() {
        super.onResume()
        buildRows()
        applyFont()
    }

    override fun onDestroy() {
        super.onDestroy()
        repo.removeListener(repoListener)
    }

    private fun applyFont() {
        val typeface = UiUtil.loadTypeface(this, Prefs.uiFontId(this))
        UiUtil.applyTypeface(findViewById(android.R.id.content), typeface)
    }

    private fun buildRows() {
        container.removeAllViews()
        val apps = repo.getApps().filter { !it.isSettings }

        addRow(
            getString(R.string.clock_format),
            if (Prefs.clock24(this)) getString(R.string.clock_24) else getString(R.string.clock_12)
        ) { showClockFormatDialog() }

        addRow(getString(R.string.clock_font), fontName(Prefs.clockFontId(this))) {
            showFontDialog(clock = true)
        }
        addRow(getString(R.string.interface_font), fontName(Prefs.uiFontId(this))) {
            showFontDialog(clock = false)
        }

        for (slot in SHORTCUTS) {
            addRow(getString(slot.labelRes), shortcutLabel(slot.index, apps)) {
                showAppPicker(slot.index, apps)
            }
        }

        addRow(getString(R.string.search_engine), Providers.searchEngine(Prefs.searchEngineId(this)).name) {
            showSearchEngineDialog()
        }
        addRow(getString(R.string.ai_provider_one), Providers.aiProvider(Prefs.aiOneId(this)).name) {
            showAiDialog(first = true)
        }
        addRow(getString(R.string.ai_provider_two), Providers.aiProvider(Prefs.aiTwoId(this)).name) {
            showAiDialog(first = false)
        }

        addRow(
            getString(R.string.wallpaper),
            if (Prefs.wallpaperUri(this) == null) "Black" else "Image"
        ) { chooseWallpaper() }

        addRow(getString(R.string.wallpaper_reset), "") {
            Prefs.setWallpaperUri(this, null)
            buildRows()
        }

        addIntensityRow()

        addRow(
            getString(R.string.default_launcher_setting),
            if (isDefaultLauncher()) "Set" else "Not set"
        ) { requestDefaultLauncher() }

        addRow(
            "Usage access",
            if (hasUsageAccess()) "Granted" else "Not granted"
        ) {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }

        addRow(getString(R.string.about), "") {
            startActivity(Intent(this, AboutActivity::class.java))
        }
    }

    private fun addRow(title: String, value: String, onClick: () -> Unit) {
        val row = layoutInflater.inflate(R.layout.row_setting, container, false)
        row.findViewById<TextView>(R.id.settingTitle).text = title
        row.findViewById<TextView>(R.id.settingValue).text = value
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
                    if (fromUser) Prefs.setWallpaperIntensity(this@SettingsActivity, progress)
                }

                override fun onStartTrackingTouch(bar: SeekBar) = Unit
                override fun onStopTrackingTouch(bar: SeekBar) = Unit
            })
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

    private fun shortcutLabel(index: Int, apps: List<AppEntry>): String {
        val stored = Prefs.shortcut(this, index) ?: return getString(R.string.choose_app)
        return apps.firstOrNull { "${it.packageName}/${it.activityName}" == stored }?.label
            ?: getString(R.string.choose_app)
    }

    private fun showClockFormatDialog() {
        val options = arrayOf(getString(R.string.clock_24), getString(R.string.clock_12))
        val checked = if (Prefs.clock24(this)) 0 else 1
        AlertDialog.Builder(this)
            .setTitle(R.string.clock_format)
            .setSingleChoiceItems(options, checked) { dialog, which ->
                Prefs.setClock24(this, which == 0)
                dialog.dismiss()
                buildRows()
            }
            .show()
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
        AlertDialog.Builder(this)
            .setTitle(if (clock) R.string.clock_font else R.string.interface_font)
            .setSingleChoiceItems(names, checked) { dialog, which ->
                if (clock) Prefs.setClockFontId(this, ids[which]) else Prefs.setUiFontId(this, ids[which])
                dialog.dismiss()
                buildRows()
                applyFont()
            }
            .show()
    }

    private fun showSearchEngineDialog() {
        val engines = Providers.searchEngines
        val names = engines.map { it.name }.toTypedArray()
        val checked = engines.indexOfFirst { it.id == Prefs.searchEngineId(this) }.coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(R.string.search_engine)
            .setSingleChoiceItems(names, checked) { dialog, which ->
                Prefs.setSearchEngineId(this, engines[which].id)
                dialog.dismiss()
                buildRows()
            }
            .show()
    }

    private fun showAiDialog(first: Boolean) {
        val providers = Providers.aiProviders
        val currentId = if (first) Prefs.aiOneId(this) else Prefs.aiTwoId(this)
        val adapter = AiProviderAdapter(providers, currentId)
        AlertDialog.Builder(this)
            .setTitle(if (first) R.string.ai_provider_one else R.string.ai_provider_two)
            .setAdapter(adapter) { dialog, which ->
                if (first) Prefs.setAiOneId(this, providers[which].id)
                else Prefs.setAiTwoId(this, providers[which].id)
                dialog.dismiss()
                buildRows()
            }
            .show()
    }

    private inner class AiProviderAdapter(
        private val items: List<AiProvider>,
        private val selectedId: String
    ) : android.widget.BaseAdapter() {

        override fun getCount(): Int = items.size
        override fun getItem(position: Int): Any = items[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup): View {
            val row = android.widget.LinearLayout(this@SettingsActivity).apply {
                orientation = android.widget.LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(UiUtil.dp(context, 20), UiUtil.dp(context, 12), UiUtil.dp(context, 20), UiUtil.dp(context, 12))
            }
            val provider = items[position]
            val icon = android.widget.ImageView(this@SettingsActivity).apply {
                setImageResource(provider.iconRes)
                layoutParams = android.widget.LinearLayout.LayoutParams(
                    UiUtil.dp(this@SettingsActivity, 22),
                    UiUtil.dp(this@SettingsActivity, 22)
                )
            }
            val name = TextView(this@SettingsActivity).apply {
                text = provider.name
                textSize = 16f
                setTextColor(if (provider.id == selectedId) 0xFFFFFFFF.toInt() else 0xCCFFFFFF.toInt())
                setPadding(UiUtil.dp(this@SettingsActivity, 14), 0, 0, 0)
            }
            row.addView(icon)
            row.addView(name)
            return row
        }
    }

    private fun showAppPicker(index: Int, apps: List<AppEntry>) {
        val labels = ArrayList<String>()
        labels.add("Default (auto)")
        labels.addAll(apps.map { it.label })
        AlertDialog.Builder(this)
            .setTitle(R.string.choose_app)
            .setItems(labels.toTypedArray()) { dialog, which ->
                if (which == 0) {
                    Prefs.setShortcut(this, index, null)
                } else {
                    val entry = apps[which - 1]
                    Prefs.setShortcut(this, index, "${entry.packageName}/${entry.activityName}")
                }
                dialog.dismiss()
                buildRows()
            }
            .show()
    }

    private fun chooseWallpaper() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        try {
            startActivityForResult(intent, REQ_IMAGE)
        } catch (_: Exception) {
            // No document picker available.
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_IMAGE && resultCode == RESULT_OK) {
            val uri: Uri = data?.data ?: return
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                // Some providers do not offer a persistable grant.
            }
            Prefs.setWallpaperUri(this, uri.toString())
            buildRows()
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
