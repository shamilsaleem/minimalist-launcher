package com.minimalist.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import android.widget.Toast
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Loads every launchable activity from every profile (including work profiles
 * and clone profiles) and keeps the metadata list cached in memory. Package
 * changes trigger a debounced reload so the UI follows installs and uninstalls.
 */
class AppRepository private constructor(context: Context) : android.content.pm.LauncherApps.Callback() {

    private val appContext = context.applicationContext
    private val launcherApps = appContext.getSystemService(android.content.pm.LauncherApps::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = UiUtil.newSingleThreadPool()
    private val listeners = CopyOnWriteArrayList<(List<AppEntry>) -> Unit>()
    private val reloadRunning = AtomicBoolean(false)
    private val reloadPending = AtomicBoolean(false)

    @Volatile
    private var apps: List<AppEntry> = emptyList()

    private val reloadRunnable = Runnable { reload() }

    init {
        launcherApps.registerCallback(this, mainHandler)
        reload()
    }

    fun getApps(): List<AppEntry> = apps

    fun addListener(listener: (List<AppEntry>) -> Unit) {
        listeners.addIfAbsent(listener)
    }

    fun removeListener(listener: (List<AppEntry>) -> Unit) {
        listeners.remove(listener)
    }

    fun reload() {
        if (!reloadRunning.compareAndSet(false, true)) {
            reloadPending.set(true)
            return
        }
        executor.execute {
            try {
                do {
                    reloadPending.set(false)
                    val loaded = loadAll()
                    mainHandler.post {
                        apps = loaded
                        for (listener in listeners) listener(loaded)
                    }
                } while (reloadPending.get())
            } finally {
                reloadRunning.set(false)
                if (reloadPending.get()) reload()
            }
        }
    }

    private fun scheduleReload() {
        mainHandler.removeCallbacks(reloadRunnable)
        mainHandler.postDelayed(reloadRunnable, 400L)
    }

    private fun loadAll(): List<AppEntry> {
        val result = ArrayList<AppEntry>()
        val seen = HashSet<String>()
        val ownPackage = appContext.packageName
        val currentUser = Process.myUserHandle()
        val userManager = appContext.getSystemService(UserManager::class.java)
        val profileTags = HashMap<UserHandle, String?>()

        fun profileTagFor(user: UserHandle): String? {
            if (user == currentUser) return null
            return profileTags.getOrPut(user) {
                val managed: Boolean? = try {
                    val method = UserManager::class.java.getMethod(
                        "isManagedProfile",
                        Int::class.javaPrimitiveType
                    )
                    method.invoke(userManager, user.hashCode()) as? Boolean
                } catch (_: Throwable) {
                    null
                }
                appContext.getString(
                    when (managed) {
                        true -> R.string.profile_work
                        false -> R.string.profile_clone
                        null -> R.string.profile_work_clone
                    }
                )
            }
        }

        val profiles: List<UserHandle> = try {
            launcherApps.profiles
        } catch (_: Exception) {
            listOf(currentUser)
        }
        for (user in profiles) {
            val tag = profileTagFor(user)
            val activities = try {
                launcherApps.getActivityList(null, user)
            } catch (_: Exception) {
                emptyList()
            }
            for (info in activities) {
                val pkg = info.componentName.packageName
                if (pkg == ownPackage) continue
                val key = "$pkg/${info.componentName.className}@${info.user.hashCode()}"
                if (!seen.add(key)) continue
                result.add(
                    AppEntry(
                        label = info.label?.toString()?.takeIf { it.isNotBlank() } ?: pkg,
                        packageName = pkg,
                        activityName = info.componentName.className,
                        user = info.user,
                        profileTag = if (info.user == user) tag else profileTagFor(info.user)
                    )
                )
            }
        }

        // PackageManager fallback for the current profile. Normally LauncherApps
        // already returned everything; this guarantees odd OEM builds cannot
        // hide launchable apps from the launcher or its search.
        try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            for (resolveInfo in appContext.packageManager.queryIntentActivities(intent, 0)) {
                val activityInfo = resolveInfo.activityInfo ?: continue
                val pkg = activityInfo.packageName
                if (pkg == ownPackage) continue
                val key = "$pkg/${activityInfo.name}@${currentUser.hashCode()}"
                if (!seen.add(key)) continue
                result.add(
                    AppEntry(
                        label = resolveInfo.loadLabel(appContext.packageManager)?.toString()
                            ?.takeIf { it.isNotBlank() } ?: pkg,
                        packageName = pkg,
                        activityName = activityInfo.name,
                        user = currentUser
                    )
                )
            }
        } catch (_: Exception) {
            // Keep the LauncherApps result if the fallback is unavailable.
        }

        // Launcher Settings and Expenses behave like apps in the app list and search.
        result.add(
            AppEntry(
                label = appContext.getString(R.string.launcher_settings),
                packageName = ownPackage,
                activityName = SettingsActivity::class.java.name,
                user = currentUser,
                isSettings = true,
                iconRes = R.drawable.ic_settings_logo
            )
        )
        result.add(
            AppEntry(
                label = appContext.getString(R.string.expenses),
                packageName = ownPackage,
                activityName = ExpensesActivity::class.java.name,
                user = currentUser,
                isExpenses = true,
                iconRes = R.drawable.ic_expense_logo
            )
        )
        result.sortWith(APP_ORDER)
        return result
    }

    /** Loads the app's badged icon on demand so all drawables are not kept in memory. */
    fun loadIcon(entry: AppEntry): Drawable? {
        entry.iconRes?.let { return appContext.getDrawable(it) }
        val density = appContext.resources.displayMetrics.densityDpi
        try {
            for (info in launcherApps.getActivityList(entry.packageName, entry.user)) {
                if (info.componentName == entry.component) {
                    return info.getBadgedIcon(density)
                }
            }
        } catch (_: Exception) {
            // Fall through to PackageManager for the current user.
        }
        if (entry.user == Process.myUserHandle()) {
            try {
                return appContext.packageManager.getActivityIcon(entry.component)
            } catch (_: Exception) {
                // Ignore missing icon.
            }
        }
        return null
    }

    fun launch(context: Context, entry: AppEntry) {
        if (entry.isSettings) {
            context.startActivity(Intent(context, SettingsActivity::class.java))
            return
        }
        if (entry.isExpenses) {
            context.startActivity(Intent(context, ExpensesActivity::class.java))
            return
        }
        try {
            launcherApps.startMainActivity(entry.component, entry.user, null, null)
        } catch (_: Exception) {
            try {
                val intent = Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(entry.component)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                context.startActivity(intent)
            } catch (_: Exception) {
                Toast.makeText(context, entry.label, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun uninstall(context: Context, entry: AppEntry) {
        if (entry.isSpecial) return
        val uri = Uri.fromParts("package", entry.packageName, null)
        val intents = listOf(
            Intent(Intent.ACTION_DELETE, uri),
            @Suppress("DEPRECATION")
            Intent(Intent.ACTION_UNINSTALL_PACKAGE, uri)
        )
        for (intent in intents) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                intent.putExtra(Intent.EXTRA_USER, entry.user)
                context.startActivity(intent)
                return
            } catch (_: Exception) {
                // Try the next uninstall entry point.
            }
        }
        appInfo(context, entry)
    }

    fun appInfo(context: Context, entry: AppEntry) {
        try {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${entry.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(Intent.EXTRA_USER, entry.user)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, entry.label, Toast.LENGTH_SHORT).show()
        }
    }

    fun shortcuts(entry: AppEntry): List<ShortcutInfo> {
        if (entry.isSpecial) return emptyList()
        return try {
            val query = android.content.pm.LauncherApps.ShortcutQuery()
                .setPackage(entry.packageName)
                .setQueryFlags(
                    android.content.pm.LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        android.content.pm.LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        android.content.pm.LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                )
            launcherApps.getShortcuts(query, entry.user) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun startShortcut(entry: AppEntry, shortcut: ShortcutInfo) {
        try {
            launcherApps.startShortcut(entry.packageName, shortcut.id, null as Rect?, null, entry.user)
        } catch (_: Exception) {
            Toast.makeText(appContext, entry.label, Toast.LENGTH_SHORT).show()
        }
    }

    fun shortcutIcon(shortcut: ShortcutInfo): Drawable? {
        return try {
            launcherApps.getShortcutIconDrawable(
                shortcut,
                appContext.resources.displayMetrics.densityDpi
            )
        } catch (_: Exception) {
            null
        }
    }

    override fun onPackageRemoved(packageName: String, user: UserHandle) = scheduleReload()
    override fun onPackageAdded(packageName: String, user: UserHandle) = scheduleReload()
    override fun onPackageChanged(packageName: String, user: UserHandle) = scheduleReload()
    override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) =
        scheduleReload()

    override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) =
        scheduleReload()

    companion object {
        @Volatile
        private var instance: AppRepository? = null

        fun get(context: Context): AppRepository =
            instance ?: synchronized(this) {
                instance ?: AppRepository(context).also { instance = it }
            }

        /** Special characters and digits first, then A to Z, ignoring case. */
        private val APP_ORDER = Comparator<AppEntry> { a, b ->
            val aLetter = a.label.firstOrNull()?.isLetter() == true
            val bLetter = b.label.firstOrNull()?.isLetter() == true
            when {
                aLetter != bLetter -> if (aLetter) 1 else -1
                else -> a.label.lowercase(Locale.getDefault())
                    .compareTo(b.label.lowercase(Locale.getDefault()))
            }
        }
    }
}
