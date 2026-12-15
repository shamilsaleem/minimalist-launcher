package com.minimalist.launcher

import android.content.ComponentName
import android.graphics.drawable.Drawable
import android.os.UserHandle

/** One launchable activity, possibly in a work profile or a cloned profile. */
data class AppEntry(
    val label: String,
    val packageName: String,
    val activityName: String,
    val user: UserHandle,
    val icon: Drawable? = null,
    val isSettings: Boolean = false
) {
    val component: ComponentName get() = ComponentName(packageName, activityName)

    /** Stable identity including the profile the app runs in. */
    val key: String get() = "$packageName/$activityName@${user.hashCode()}"
}
