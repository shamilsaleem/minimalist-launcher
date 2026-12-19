package com.minimalist.launcher

import android.content.ComponentName
import android.os.UserHandle

/** One launchable activity, possibly in a work profile or a cloned profile. */
data class AppEntry(
    val label: String,
    val packageName: String,
    val activityName: String,
    val user: UserHandle,
    val isSettings: Boolean = false,
    val isExpenses: Boolean = false,
    val iconRes: Int? = null,
    val profileTag: String? = null
) {
    val component: ComponentName get() = ComponentName(packageName, activityName)

    val isSpecial: Boolean get() = isSettings || isExpenses

    /** Stable identity including the profile the app runs in. */
    val key: String get() = "$packageName/$activityName@${user.hashCode()}"

    fun displayLabel(): String =
        if (profileTag.isNullOrEmpty()) label else "$label ($profileTag)"
}
